package com.azimulkabir.actua.ui.accounts

import com.azimulkabir.actua.data.home.MonthStartRule
import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.preferences.CategoryIcon
import com.azimulkabir.actua.model.Account
import com.azimulkabir.actua.ui.components.formatMoneyCents
import com.azimulkabir.actua.ui.theme.CategoryStatusColorState
import com.azimulkabir.actua.ui.theme.LocalCategoryStatusColors
import com.azimulkabir.actua.ui.theme.danger
import com.azimulkabir.actua.ui.theme.success
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AccountsScreenTest {
    @get:Rule val compose = createComposeRule()
    private val context get() = ApplicationProvider.getApplicationContext<Context>()

    @Before fun clear() {
        context.getSharedPreferences("budget_ui_preferences", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("active_budget", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test fun emptyLocalBudgetOffersManualAndBankEntryWithoutOpeningTheMenu() {
        var bankClicked = false
        compose.setContent {
            MaterialTheme {
                AccountsScreen(accounts = emptyList(), localBudget = true, onSetUpBankSync = { bankClicked = true })
            }
        }
        compose.onNodeWithText(context.getString(R.string.account_connect_pluggy)).performClick()
        compose.runOnIdle { assertTrue(bankClicked) }
        compose.onNodeWithText(context.getString(R.string.account_manual)).performClick()
        compose.onNodeWithText(context.getString(R.string.account_starting_balance)).assertExists()
    }

    @Test fun equalDisplayNamesAreSeparateGroupsAndCollapseIndependently() {
        val accounts = listOf(
            Account("Wallet A", 10, "Cash", groupId = "one", groupName = "Daily"),
            Account("Wallet B", 20, "Cash", groupId = "two", groupName = "Daily"),
        )
        compose.setContent { MaterialTheme { AccountsScreen(accounts = accounts, showMonthlySummary = false) } }
        compose.onAllNodesWithText("Daily").assertCountEquals(2)
        compose.onAllNodesWithText("Daily")[0].performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Wallet A").assertDoesNotExist()
        compose.onNodeWithText("Wallet B").assertExists()
    }

    @Test fun identicalAccountNamesPassTheSelectedStableId() {
        var selectedId: String? = null
        val accounts = listOf(
            Account("Same name", 10, "checking", id = "a"),
            Account("Same name", 20, "checking", id = "b"),
        )
        compose.setContent { MaterialTheme {
            AccountsScreen(accounts = accounts, showMonthlySummary = false, onAccountSelected = { selectedId = it.id })
        } }
        compose.onAllNodesWithText("Same name")[1].performClick()
        compose.runOnIdle { assertEquals("b", selectedId) }
    }

    @Test fun linkedAccountOffersSavingsPotsWithoutOpeningTheMenu() {
        var opens = 0
        val account = Account("Linked", 25, "checking", bankSyncSource = "pluggyai")
        compose.setContent { MaterialTheme {
            AccountsScreen(accounts = listOf(account), showMonthlySummary = false, onCofrinhosClick = { opens++ })
        } }
        compose.onNodeWithText(context.getString(R.string.cofrinhos_title)).performClick()
        compose.runOnIdle { assertEquals(1, opens) }
    }

    @Test fun accountBalanceUsesSemanticColorUnlessAccentIsEnabled() {
        val positive = Account("Checking", 12_345, "checking", id = "checking")
        val negative = Account("Credit card", -6_789, "credit", id = "credit")
        val empty = Account("Savings", 0, "savings", id = "savings")
        val accent = Color(0xFF633EB3)
        val scheme = lightColorScheme(primary = accent)
        val state = CategoryStatusColorState(context)
        val originalSetting = state.colorBudgetedAmounts
        var expectedPositive = Color.Unspecified
        var expectedRed = Color.Unspecified

        try {
            state.updateColorBudgetedAmounts(false)
            compose.setContent {
                MaterialTheme(colorScheme = scheme) {
                    CompositionLocalProvider(LocalCategoryStatusColors provides state) {
                        if (!state.colorBudgetedAmounts) {
                            expectedPositive = scheme.onSurface
                            expectedRed = scheme.danger
                        }
                        AccountsScreen(accounts = listOf(positive, negative, empty), showMonthlySummary = false)
                    }
                }
            }

            fun assertBalanceColor(account: Account, expected: Color) {
                val pixels = compose.onNodeWithText(
                    formatMoneyCents(account.balanceCents, hideDecimalPlaces = false),
                    useUnmergedTree = true,
                ).captureToImage().toPixelMap()
                val containsColor = (0 until pixels.height).any { y ->
                    (0 until pixels.width).any { x -> pixels[x, y] == expected }
                }
                assertTrue("${account.name} balance should render $expected", containsColor)
            }

            assertBalanceColor(positive, expectedPositive)
            assertBalanceColor(negative, expectedRed)
            assertBalanceColor(empty, scheme.onSurfaceVariant)

            compose.runOnIdle { state.updateColorBudgetedAmounts(true) }

            assertBalanceColor(positive, accent)
            assertBalanceColor(negative, expectedRed)
            assertBalanceColor(empty, scheme.onSurfaceVariant)
        } finally {
            compose.runOnIdle { state.updateColorBudgetedAmounts(originalSetting) }
        }
    }

    @Test fun favoritesSectionAppearsAndUpdatesWhenFavoriteIdsChange() {
        val checking = Account("Checking", 10_000, "checking", id = "checking")
        val savings = Account("Savings", 20_000, "savings", id = "savings")
        var favoriteIds by mutableStateOf(emptySet<String>())

        compose.setContent {
            MaterialTheme {
                AccountsScreen(
                    accounts = listOf(checking, savings),
                    favoriteAccountIds = favoriteIds,
                    showMonthlySummary = false,
                )
            }
        }

        compose.onNodeWithText("Favorites").assertDoesNotExist()

        compose.runOnIdle { favoriteIds = setOf(checking.id) }

        compose.onNodeWithText("Favorites").assertExists()
        // Favorite accounts remain in their normal group as well.
        compose.onAllNodesWithText("Checking").assertCountEquals(2)
        compose.onAllNodesWithText("Savings").assertCountEquals(1)
    }

    /** Regression coverage for issue #597: Reorder accounts is reachable from the account options menu. */
    @Test fun reorderMenuItemInvokesOnReorderAccounts() {
        var reorderClicked = false

        compose.setContent {
            MaterialTheme {
                AccountsScreen(
                    accounts = emptyList(),
                    showMonthlySummary = false,
                    onReorderAccounts = { reorderClicked = true },
                )
            }
        }

        compose.onNodeWithContentDescription("Account display options").performClick()
        // Reorder, Expand all and Collapse all fold under Accounts & groups, like the Budget menu's sections.
        compose.onNodeWithText("Reorder accounts").assertDoesNotExist()
        compose.onNodeWithText("Accounts & groups").performClick()
        compose.onNodeWithText("Expand all").assertExists()
        compose.onNodeWithText("Reorder accounts").performClick()
        assert(reorderClicked)
    }

    /** #1969: long-pressing the On budget header opens its sort menu; confirming saves and passes the previous order. */
    @Test fun longPressingOnBudgetHeaderSortsItsAccounts() {
        var saved: Triple<List<String>, List<String>, String>? = null
        compose.setContent {
            MaterialTheme {
                AccountsScreen(
                    accounts = listOf(
                        // Already highest balance first, but not by name.
                        Account("Wallet", 10_000, "checking", id = "wallet"),
                        Account("Checking", 2_000, "checking", id = "checking"),
                    ),
                    showMonthlySummary = false,
                    onSortAccounts = { ordered, previous, message -> saved = Triple(ordered, previous, message); true },
                )
            }
        }

        compose.onNodeWithText("On budget").performTouchInput { longClick() }
        compose.onNodeWithText("Sort by balance").assertIsNotEnabled()
        compose.onNodeWithText("Sort by name").performClick()
        compose.onNodeWithText("Sort On budget by name?").assertExists()
        compose.onNodeWithText("Sort").performClick()
        compose.runOnIdle {
            assertEquals(listOf("checking", "wallet"), saved?.first)
            assertEquals(listOf("wallet", "checking"), saved?.second)
            assertEquals("Sorted On budget by name", saved?.third)
        }
    }

    @Test fun chosenAndTypeIconsCanBothBeTurnedOffFromTheDisplayOptionsMenu() {
        val checking = Account("Daily account", 10_000, "checking", id = "checking")
        val savings = Account("Reserve", 20_000, "savings", id = "savings")
        var showIcons by mutableStateOf(true)
        var fontScale by mutableStateOf(1f)

        compose.setContent {
            MaterialTheme {
                CompositionLocalProvider(
                    LocalAccountEmojis provides mapOf(checking.id to "💳"),
                    LocalDensity provides Density(LocalDensity.current.density, fontScale),
                ) {
                    AccountsScreen(
                        accounts = listOf(checking, savings),
                        showMonthlySummary = false,
                        showAccountTypeIcons = showIcons,
                        onShowAccountTypeIconsChange = { showIcons = it },
                    )
                }
            }
        }

        compose.onAllNodesWithTag(ACCOUNT_TYPE_ICON_TAG, useUnmergedTree = true).assertCountEquals(1)
        compose.onAllNodesWithTag(ACCOUNT_EMOJI_ICON_TAG, useUnmergedTree = true).assertCountEquals(1)
        val checkingName = compose.onNodeWithText("Daily account", useUnmergedTree = true)
        val savingsName = compose.onNodeWithText("Reserve", useUnmergedTree = true)
        val shownNameStart = checkingName.getUnclippedBoundsInRoot().left
        assertEquals(shownNameStart, savingsName.getUnclippedBoundsInRoot().left)

        compose.runOnIdle { fontScale = 1.5f }
        val scaledNameStart = checkingName.getUnclippedBoundsInRoot().left
        assertTrue(scaledNameStart > shownNameStart)
        assertEquals(scaledNameStart, savingsName.getUnclippedBoundsInRoot().left)

        compose.onNodeWithContentDescription("Account display options").performClick()
        compose.onNodeWithText(context.getString(R.string.account_show_icons)).performClick()

        compose.onAllNodesWithTag(ACCOUNT_TYPE_ICON_TAG, useUnmergedTree = true).assertCountEquals(0)
        compose.onAllNodesWithTag(ACCOUNT_EMOJI_ICON_TAG, useUnmergedTree = true).assertCountEquals(0)
        val hiddenNameStart = checkingName.getUnclippedBoundsInRoot().left
        assertTrue(hiddenNameStart < shownNameStart)
        assertEquals(hiddenNameStart, savingsName.getUnclippedBoundsInRoot().left)
    }

    @Test fun accountTypeSubtitleCanBeHiddenIndependentlyOfTheIcon() {
        var showLabels by mutableStateOf(true)
        compose.setContent {
            MaterialTheme {
                AccountsScreen(
                    accounts = listOf(Account("Daily spending", 10_000, "checking", id = "checking")),
                    showMonthlySummary = false,
                    showAccountTypeLabels = showLabels,
                    onShowAccountTypeLabelsChange = { showLabels = it },
                )
            }
        }

        compose.onNodeWithText(context.getString(R.string.home_account_checking), useUnmergedTree = true).assertExists()
        compose.onNodeWithContentDescription("Account display options").performClick()
        compose.onNodeWithText(context.getString(R.string.account_show_type_labels)).performClick()

        compose.onNodeWithText(context.getString(R.string.home_account_checking), useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithText("Daily spending", useUnmergedTree = true).assertExists()
        compose.onAllNodesWithTag(ACCOUNT_TYPE_ICON_TAG, useUnmergedTree = true).assertCountEquals(1)
    }

    @Test fun longPressChangesTheIconAndDefaultRestoresTheAccountType() {
        val checking = Account("Checking", 10_000, "checking", id = "checking")
        var emojis by mutableStateOf(emptyMap<String, String>())
        val action = context.getString(R.string.account_icon)

        compose.setContent {
            MaterialTheme {
                CompositionLocalProvider(
                    LocalAccountEmojis provides emojis,
                    LocalAccountIconEditor provides AccountIconEditor(
                        budgetId = "test-budget",
                        emojis = emojis,
                        set = { id, key ->
                            emojis = if (key == null) emojis - id
                            else emojis + (id to requireNotNull(CategoryIcon.parse(key)).value)
                        },
                    ),
                ) {
                    AccountsScreen(accounts = listOf(checking), showMonthlySummary = false)
                }
            }
        }

        compose.onNodeWithText("Checking").performTouchInput { longClick() }
        compose.onNodeWithText(action).performClick()
        compose.onNodeWithText("🏦").performScrollTo().performClick()
        compose.onNodeWithTag(ACCOUNT_EMOJI_ICON_TAG, useUnmergedTree = true).assertExists()
        compose.onNodeWithTag(ACCOUNT_TYPE_ICON_TAG, useUnmergedTree = true).assertDoesNotExist()

        compose.onNodeWithText("Checking").performTouchInput { longClick() }
        compose.onNodeWithText(action).performClick()
        compose.onNodeWithText(context.getString(R.string.settings_app_icon_default)).performClick()
        compose.onNodeWithText(context.getString(R.string.reset_to_default)).performClick()
        compose.onNodeWithTag(ACCOUNT_TYPE_ICON_TAG, useUnmergedTree = true).assertExists()
        compose.onNodeWithTag(ACCOUNT_EMOJI_ICON_TAG, useUnmergedTree = true).assertDoesNotExist()
    }

    /** Regression coverage for issue #619: collapsing an account section survives leaving and returning to Accounts. */
    @Test fun collapsedSectionSurvivesLeavingAndReturningToAccountsScreen() {
        val checking = Account("Checking", 10_000, "checking", id = "checking")
        var showScreen by mutableStateOf(true)

        compose.setContent {
            MaterialTheme {
                if (showScreen) {
                    AccountsScreen(accounts = listOf(checking), showMonthlySummary = false)
                }
            }
        }

        compose.onNodeWithContentDescription("Collapse On budget").performClick()
        compose.onNodeWithContentDescription("Expand On budget").assertExists()

        // Simulate leaving the Accounts tab (screen torn down) and coming back to it.
        compose.runOnIdle { showScreen = false }
        compose.runOnIdle { showScreen = true }

        compose.onNodeWithContentDescription("Expand On budget").assertExists()
    }

    @Test fun monthlySummaryDisplaysCustomPeriodWhenStartDayIsNotOne() {
        val checking = Account("Checking", 10_000, "checking", id = "checking")

        compose.setContent {
            MaterialTheme {
                AccountsScreen(
                    accounts = listOf(checking),
                    showMonthlySummary = true,
                    monthStart = MonthStartRule(25),
                )
            }
        }

        compose.onNodeWithTag("accountSummaryPeriod").assertExists()
    }

    /** Regression coverage for #1190: In-place edit mode for account reordering, Done button, and Back button. */
    @Test fun reorderMenuItemEntersInPlaceEditModeAndExitsWithDoneOrBack() {
        val checking = Account("Checking", 10_000, "checking", id = "checking")

        compose.setContent {
            MaterialTheme {
                AccountsScreen(
                    accounts = listOf(checking),
                    showMonthlySummary = false,
                )
            }
        }

        compose.onNodeWithText("Accounts").assertExists()
        compose.onNodeWithText("Done").assertDoesNotExist()

        // Enter edit mode from menu
        compose.onNodeWithContentDescription("Account display options").performClick()
        compose.onNodeWithText("Accounts & groups").performClick()
        compose.onNodeWithText("Reorder accounts").performClick()

        // Verify edit mode top bar and drag hint
        compose.onNodeWithText("Reorder accounts").assertExists()
        compose.onNodeWithText("Done").assertExists()
        compose.onNodeWithText("Drag a handle or long-press an account to reorder, or use the up/down arrows.").assertExists()

        // Tap Done to exit edit mode
        compose.onNodeWithText("Done").performClick()
        compose.onNodeWithText("Accounts").assertExists()
        compose.onNodeWithText("Done").assertDoesNotExist()

        // Enter edit mode again and exit with Back button
        compose.onNodeWithContentDescription("Account display options").performClick()
        compose.onNodeWithText("Accounts & groups").performClick()
        compose.onNodeWithText("Reorder accounts").performClick()
        compose.onNodeWithText("Done").assertExists()

        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithText("Accounts").assertExists()
        compose.onNodeWithText("Done").assertDoesNotExist()
    }

    /** Regression coverage for #1190: In-place edit mode exposes Manage account groups button in top bar. */
    @Test fun editModeExposesManageAccountGroupsButtonAndOpensSheet() {
        val checking = Account("Checking", 10_000, "checking", id = "checking", groupId = "grp-1")
        val group = com.azimulkabir.actua.data.budget.model.ActualAccountGroup("grp-1", "Daily Spending", 1.0)

        compose.setContent {
            MaterialTheme {
                AccountsScreen(
                    accounts = listOf(checking),
                    accountGroups = listOf(group),
                    onCreateGroup = {},
                    onRenameGroup = { _, _ -> },
                    onDeleteGroup = {},
                    onMoveGroup = { true },
                    initialEditMode = true,
                    showMonthlySummary = false,
                )
            }
        }

        compose.onNodeWithContentDescription("Manage account groups").assertExists().performClick()
        compose.waitForIdle()

        compose.onNodeWithText("Manage account groups").assertExists()
        compose.onNodeWithContentDescription("New account group").assertExists()
    }

    /** Regression coverage for #1192: Favorites section renders as flat account list without group headers. */
    @Test fun favoritesSectionRendersAsFlatListWithoutGroupHeaders() {
        val acc1 = Account("Checking", 10_000, "checking", id = "checking", groupId = "grp-1", groupName = "Daily Spending")
        val acc2 = Account("Savings", 20_000, "savings", id = "savings", groupId = "grp-2", groupName = "Long Term")
        val group1 = com.azimulkabir.actua.data.budget.model.ActualAccountGroup("grp-1", "Daily Spending", 1.0)
        val group2 = com.azimulkabir.actua.data.budget.model.ActualAccountGroup("grp-2", "Long Term", 2.0)

        compose.setContent {
            MaterialTheme {
                AccountsScreen(
                    accounts = listOf(acc1, acc2),
                    accountGroups = listOf(group1, group2),
                    favoriteAccountIds = setOf("checking", "savings"),
                    showMonthlySummary = false,
                )
            }
        }

        compose.onNodeWithText("Favorites").assertExists()
        // Daily Spending and Long Term group headers only exist in On budget section, NOT in Favorites
        compose.onAllNodesWithText("Daily Spending").assertCountEquals(1)
        compose.onAllNodesWithText("Long Term").assertCountEquals(1)
    }

    /** Regression coverage for #1192: Account groups can be collapsed and remember state in preferences. */
    @Test fun accountGroupCanBeCollapsedAndRemembersStateInPreferences() {
        val acc1 = Account("Checking", 10_000, "checking", id = "checking", groupId = "grp-1", groupName = "Daily Spending")
        val acc2 = Account("Cash", 5_000, "cash", id = "cash", groupId = "grp-1", groupName = "Daily Spending")
        val group1 = com.azimulkabir.actua.data.budget.model.ActualAccountGroup("grp-1", "Daily Spending", 1.0)

        compose.setContent {
            MaterialTheme {
                AccountsScreen(
                    accounts = listOf(acc1, acc2),
                    accountGroups = listOf(group1),
                    showMonthlySummary = false,
                )
            }
        }

        // Initially both accounts in group are visible
        compose.onNodeWithText("Checking").assertExists()
        compose.onNodeWithText("Cash").assertExists()
        compose.onNodeWithContentDescription("Collapse Daily Spending").assertExists()

        // Tap the group header to collapse it
        compose.onNodeWithText("Daily Spending").performClick()
        compose.waitForIdle()

        // Accounts in that group are now collapsed/hidden
        compose.onNodeWithText("Checking").assertDoesNotExist()
        compose.onNodeWithText("Cash").assertDoesNotExist()
        compose.onNodeWithContentDescription("Expand Daily Spending").assertExists()

        // Verify state is stored in SharedPreferences
        val prefs = context.getSharedPreferences("budget_ui_preferences", Context.MODE_PRIVATE)
        val activeBudgetId = com.azimulkabir.actua.data.budget.ActiveBudgetStore(context).budgetId ?: "no-budget"
        val saved = prefs.getStringSet("collapsed_account_groups_$activeBudgetId", emptySet())
        org.junit.Assert.assertTrue(saved?.contains("On budget-grp-1") == true)
    }
}
