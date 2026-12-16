package com.azimulkabir.actua.ui.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.MaterialTheme
import org.junit.Assert.assertEquals
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.material3.Scaffold
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.home.HomeSection
import com.azimulkabir.actua.data.home.HomeSummaryPeriod
import com.azimulkabir.actua.data.schedules.ActualScheduleSummary
import com.azimulkabir.actua.data.schedules.ScheduleAmountOp
import com.azimulkabir.actua.data.schedules.ScheduleListItem
import com.azimulkabir.actua.data.schedules.ScheduleStatus
import com.azimulkabir.actua.data.preferences.BudgetDisplayOptions
import com.azimulkabir.actua.model.Account
import com.azimulkabir.actua.model.BudgetCategory
import com.azimulkabir.actua.model.BudgetOverview
import com.azimulkabir.actua.model.ReportDashboardPage
import com.azimulkabir.actua.model.Transaction
import com.azimulkabir.actua.ui.components.BalanceVisibility
import com.azimulkabir.actua.ui.components.LocalCategoryEmojis
import com.azimulkabir.actua.ui.components.formatMoneyCents
import com.azimulkabir.actua.ui.components.formatDate
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HomeScreenTest {
    @get:Rule val compose = createComposeRule()

    /** Labels come from the app's resources, so assertions follow the app language. */
    private fun label(resId: Int) = InstrumentationRegistry.getInstrumentation().targetContext.getString(resId)

    @After fun resetBalanceVisibility() {
        BalanceVisibility.hidden = false
    }

    @Test fun budgetMonthAndOverviewUpdateTogetherWhileThePayPeriodKeepsItsOwnLabel() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val locale = context.resources.configuration.locales[0]
        val formatter = DateTimeFormatter.ofPattern(
            android.text.format.DateFormat.getBestDateTimePattern(locale, "yMMMM"), locale,
        )
        val november = YearMonth.of(2026, 11)
        val october = november.minusMonths(1)
        var projection by mutableStateOf(
            HomeDashboardProjection.empty().copy(
                budgetMonth = november,
                budgetOverview = BudgetOverview(12_300, 0, 0, 0),
            ),
        )
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 1.5f)) {
                MaterialTheme {
                    Box(Modifier.width(320.dp)) {
                        HomeScreen(
                            projection = projection,
                            sections = listOf(HomeSection.READY_TO_BUDGET, HomeSection.THIS_MONTH),
                        )
                    }
                }
            }
        }

        val month = compose.onNodeWithTag("homeBudgetMonth")
        month.assertTextEquals(context.getString(R.string.home_budget_month, november.format(formatter)))
        compose.onNodeWithText(formatMoneyCents(12_300, false)).assertIsDisplayed()

        compose.runOnIdle {
            projection = projection.copy(
                budgetMonth = october,
                isOffCurrentMonth = true,
                budgetOverview = BudgetOverview(45_600, 0, 0, 0),
            )
        }
        month.assertTextEquals(context.getString(R.string.home_viewing_budget_month, october.format(formatter)))
        compose.onNodeWithText(formatMoneyCents(45_600, false)).assertIsDisplayed()
        val list = compose.onNodeWithTag("homeList")
        list.performScrollToNode(hasText(october.format(formatter)))
        compose.onNodeWithText(october.format(formatter)).assertIsDisplayed()

        val period = HomeSummaryPeriod(LocalDate.of(2026, 10, 27), LocalDate.of(2026, 11, 26))
        compose.runOnIdle { projection = projection.copy(summaryPeriod = period) }
        list.performScrollToNode(hasText(label(R.string.home_current_pay_period)))
        compose.onNodeWithText(label(R.string.home_current_pay_period)).assertIsDisplayed()
        compose.onNodeWithTag("homeSummaryPeriod", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextEquals("${formatDate(period.start)} – ${formatDate(period.endInclusive)}")
    }

    @Test fun homeScreenShowsItsRootTitle() {
        compose.setContent {
            MaterialTheme {
                HomeScreen()
            }
        }

        compose.onNodeWithText(label(R.string.home_title)).assertExists()
    }

    @Test fun hiddenSectionsAreOmittedFromTheRenderedLayout() {
        compose.setContent {
            MaterialTheme {
                HomeScreen(sections = listOf(HomeSection.READY_TO_BUDGET, HomeSection.RECENT_ACTIVITY))
            }
        }

        compose.onAllNodesWithText(label(HomeSection.READY_TO_BUDGET.titleRes)).assertCountEquals(1)
        compose.onNodeWithText(label(HomeSection.RECENT_ACTIVITY.titleRes)).assertExists()
        compose.onNodeWithText(label(HomeSection.REPORTS.titleRes)).assertDoesNotExist()
    }

    @Test fun customizeButtonInvokesItsCallback() {
        var clicked = false
        compose.setContent {
            MaterialTheme {
                HomeScreen(onCustomizeClick = { clicked = true })
            }
        }

        compose.onNodeWithContentDescription("Customize Home").performClick()

        assertTrue(clicked)
    }

    @Test fun reportsSectionRoutesToTheSharedReportsDestination() {
        var reportsClicked = false
        compose.setContent {
            MaterialTheme {
                HomeScreen(
                    sections = listOf(HomeSection.REPORTS),
                    onReportsClick = { reportsClicked = true },
                )
            }
        }

        compose.onNodeWithText(label(R.string.home_dashboards)).performClick()

        assertTrue(
            "Home's Reports shortcut must route into the same Reports destination used " +
                "elsewhere in the app, not a duplicate implementation",
            reportsClicked,
        )
    }

    @Test fun favoriteCategoryRowRoutesToCategory() {
        var clickedCategory: String? = null
        var budgetClicked = false
        val projection = HomeDashboardProjection.empty().copy(
            favoriteCategories = listOf(BudgetCategory("Groceries", 0, 0, id = "groceries")),
        )
        compose.setContent {
            MaterialTheme {
                HomeScreen(
                    sections = listOf(HomeSection.FAVORITE_CATEGORIES),
                    projection = projection,
                    onBudgetClick = { budgetClicked = true },
                    onCategoryClick = { clickedCategory = it },
                )
            }
        }

        compose.onNodeWithText("Groceries").performClick()

        assertTrue(
            "Tapping a favorite category should open that category (by its id, since names repeat across groups), " +
                "not the generic Budget overview",
            clickedCategory == "groceries" && !budgetClicked,
        )
    }

    @Test fun favoriteCategoriesRenderAsBudgetStyleRows() {
        val projection = HomeDashboardProjection.empty().copy(
            favoriteCategories = listOf(
                BudgetCategory("Groceries", 1_000, -400, id = "groceries"),
                BudgetCategory("Transport", 500, -100, id = "transport"),
            ),
        )
        compose.setContent {
            MaterialTheme {
                HomeScreen(
                    sections = listOf(HomeSection.FAVORITE_CATEGORIES),
                    projection = projection,
                )
            }
        }

        compose.onAllNodesWithTag("favoriteCategoryRow").assertCountEquals(2)
        compose.onNodeWithText("Groceries").assertExists()
        compose.onNodeWithText("Transport").assertExists()
    }

    @Test fun favoriteRowsFollowBudgetAndAccountDisplayOptions() {
        var showDetails by mutableStateOf(true)
        val projection = HomeDashboardProjection.empty().copy(
            favoriteCategories = listOf(BudgetCategory("Groceries", 100, 4, id = "groceries")),
            favoriteAccounts = listOf(Account("Daily account", 0, "savings", id = "daily")),
        )
        compose.setContent {
            MaterialTheme {
                CompositionLocalProvider(LocalCategoryEmojis provides mapOf("groceries" to "🥕")) {
                    HomeScreen(
                        sections = listOf(HomeSection.FAVORITE_CATEGORIES, HomeSection.FAVORITE_ACCOUNTS),
                        projection = projection,
                        budgetDisplay = BudgetDisplayOptions(showSpent = showDetails, showCategoryIcons = showDetails),
                        showAccountTypeLabels = showDetails,
                    )
                }
            }
        }

        val groceries = compose.onNodeWithText("Groceries", useUnmergedTree = true)
        val withIcon = groceries.getUnclippedBoundsInRoot().left
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val spent = context.getString(R.string.budget_budgeted_amount, formatMoneyCents(10_000, hideDecimalPlaces = false)) +
            " · " + context.getString(R.string.budget_spent_amount, formatMoneyCents(400, hideDecimalPlaces = false))
        compose.onNodeWithText(spent, useUnmergedTree = true).assertExists()
        // The detail line starts with the name, past the status dot and the icon.
        val detailLeft = compose.onNodeWithTag("favoriteCategoryDetail", useUnmergedTree = true).getUnclippedBoundsInRoot().left
        assertEquals(withIcon.value, detailLeft.value, 1f)
        val barLeft = compose.onNodeWithTag("favoriteCategoryProgress", useUnmergedTree = true).getUnclippedBoundsInRoot().left
        assertEquals(withIcon.value, barLeft.value, 1f)
        compose.onNodeWithText("Savings", useUnmergedTree = true).assertExists()

        compose.runOnIdle { showDetails = false }

        assertTrue(groceries.getUnclippedBoundsInRoot().left < withIcon)
        compose.onNodeWithText(spent, useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithText("Savings", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithText("Daily account", useUnmergedTree = true).assertExists()
    }

    @Test fun favoriteCategoriesShowFiveRowsAndScrollTheRest() {
        val favorites = (1..7).map { BudgetCategory("Category $it", 1_000, -100, id = "category-$it") }
        val projection = HomeDashboardProjection.empty().copy(favoriteCategories = favorites)
        compose.setContent {
            MaterialTheme {
                HomeScreen(
                    sections = listOf(HomeSection.FAVORITE_CATEGORIES),
                    projection = projection,
                )
            }
        }

        compose.onNodeWithText("Category 5").assertIsDisplayed()
        // Half of the sixth row peeks out as the cue that the list scrolls; the seventh is hidden.
        compose.onNodeWithText("Category 6").assertExists()
        compose.onNodeWithText("Category 7").assertIsNotDisplayed()
        compose.onNodeWithText("Category 7").performScrollTo().assertIsDisplayed()
    }

    @Test fun favoriteAccountsShowFiveRowsAndScrollTheRest() {
        val favorites = (1..7).map { Account("Account $it", 0, "checking", id = "account-$it") }
        val projection = HomeDashboardProjection.empty().copy(favoriteAccounts = favorites)
        compose.setContent {
            MaterialTheme {
                HomeScreen(
                    sections = listOf(HomeSection.FAVORITE_ACCOUNTS),
                    projection = projection,
                )
            }
        }

        compose.onNodeWithText("Account 5").assertIsDisplayed()
        // Half of the sixth row peeks out as the cue that the list scrolls; the seventh is hidden.
        compose.onNodeWithText("Account 6").assertExists()
        compose.onNodeWithText("Account 7").assertIsNotDisplayed()
        compose.onNodeWithText("Account 7").performScrollTo().assertIsDisplayed()
    }

    @Test fun favoriteAccountRowRoutesToItsTransactions() {
        var accountsClicked = false
        var clickedAccount: String? = null
        val projection = HomeDashboardProjection.empty().copy(
            favoriteAccounts = listOf(Account("Checking", 0, "savings", id = "checking")),
        )
        compose.setContent {
            MaterialTheme {
                HomeScreen(
                    sections = listOf(HomeSection.FAVORITE_ACCOUNTS),
                    projection = projection,
                    onAccountsClick = { accountsClicked = true },
                    onAccountClick = { clickedAccount = it },
                )
            }
        }

        compose.onNodeWithText("Checking").performClick()

        assertTrue(
            "Tapping a favorite account should open that account's transactions, not the generic Accounts overview",
            clickedAccount == "Checking" && !accountsClicked,
        )
    }

    @Test fun upcomingRowRoutesToSchedules() {
        var schedulesClicked = false
        val schedule = ScheduleListItem(
            ActualScheduleSummary(
                "rent", "Rent", null, null, null, null, null, null, null,
                ScheduleAmountOp.APPROXIMATE, null, null, false, false, null, null,
                false, null, null, null,
            ),
            ScheduleStatus.SCHEDULED, null, null,
        )
        val projection = HomeDashboardProjection.empty().copy(upcomingSchedules = listOf(schedule))
        compose.setContent {
            MaterialTheme {
                HomeScreen(
                    sections = listOf(HomeSection.UPCOMING),
                    projection = projection,
                    onSchedulesClick = { schedulesClicked = true },
                )
            }
        }

        compose.onNodeWithText("Rent").performClick()

        assertTrue(schedulesClicked)
    }

    @Test fun recentActivityRowRoutesToTransactions() {
        var transactionsClicked = false
        val transaction = Transaction("t1", "2026-09-20", "Coffee Shop", "Dining", "Checking", -500, false)
        val projection = HomeDashboardProjection.empty().copy(recentTransactions = listOf(transaction))
        compose.setContent {
            MaterialTheme {
                HomeScreen(
                    sections = listOf(HomeSection.RECENT_ACTIVITY),
                    projection = projection,
                    onTransactionsClick = { transactionsClicked = true },
                )
            }
        }

        compose.onNodeWithText("Coffee Shop").performClick()

        assertTrue(transactionsClicked)
    }

    @Test fun thisMonthCardRoutesToTransactions() {
        var transactionsClicked = false
        val transaction = Transaction("t1", "2026-09-20", "Coffee Shop", "Dining", "Checking", -500, false)
        val projection = HomeDashboardProjection.empty().copy(monthTransactions = listOf(transaction))
        compose.setContent {
            MaterialTheme {
                HomeScreen(
                    sections = listOf(HomeSection.THIS_MONTH),
                    projection = projection,
                    onTransactionsClick = { transactionsClicked = true },
                )
            }
        }

        compose.onNodeWithText(label(R.string.home_activity)).performClick()

        assertTrue(transactionsClicked)
    }

    @Test fun topSpendingRanksCategoriesAndRoutesToTheCategory() {
        var clicked: String? = null
        val projection = HomeDashboardProjection.empty().copy(
            topSpending = TopSpending(
                listOf(
                    BudgetCategory("Rent", 0, 0, id = "rent", spentCents = 90_000),
                    BudgetCategory("Food", 0, 0, id = "food", spentCents = 10_000),
                ),
                totalCents = 100_000,
            ),
        )
        compose.setContent {
            MaterialTheme {
                HomeScreen(sections = listOf(HomeSection.TOP_SPENDING), projection = projection,
                    onCategoryClick = { clicked = it })
            }
        }

        compose.onAllNodesWithTag("topSpendingRow").assertCountEquals(2)
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        compose.onNodeWithContentDescription(context.getString(R.string.home_share_of_spending, 90), useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Food", useUnmergedTree = true).performClick()
        assertEquals("food", clicked)
    }

    @Test fun spendingPaceDescribesTheChartAndRoutesToTransactions() {
        var transactionsClicked = false
        val projection = HomeDashboardProjection.empty().copy(
            spendingPace = SpendingPace(daysInPeriod = 30, current = listOf(1_000L, 2_500L),
                previous = List(31) { (it + 1) * 500L }),
        )
        compose.setContent {
            MaterialTheme {
                HomeScreen(sections = listOf(HomeSection.SPENDING_PACE), projection = projection,
                    onTransactionsClick = { transactionsClicked = true })
            }
        }

        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val description = context.getString(R.string.home_pace_chart_description,
            formatMoneyCents(2_500, false), formatMoneyCents(1_000, false))
        compose.onNodeWithContentDescription(description).assertExists()
        compose.onNodeWithText(context.getString(R.string.home_pace_more, formatMoneyCents(1_500, false))).assertExists()
        compose.onNodeWithTag("spendingPaceCard").performClick()
        assertTrue(transactionsClicked)
    }

    @Test fun favoriteReportRowRoutesDirectlyToThatReport() {
        var clickedReportId: String? = null
        var reportsClicked = false
        val projection = HomeDashboardProjection.empty().copy(
            favoriteReports = listOf(ReportDashboardPage("net-worth", "Net Worth", emptyList())),
        )
        compose.setContent {
            MaterialTheme {
                HomeScreen(
                    sections = listOf(HomeSection.REPORTS),
                    projection = projection,
                    onReportClick = { clickedReportId = it },
                    onReportsClick = { reportsClicked = true },
                )
            }
        }

        compose.onNodeWithText("Net Worth").performClick()

        assertTrue(
            "Tapping a favorited report should route directly to it, not the generic Reports shortcut",
            clickedReportId == "net-worth" && !reportsClicked,
        )
    }

    @Test fun readyToBudgetHeroShowsTheAmountAndOpensTheBudget() {
        var budgetClicked = false
        val projection = HomeDashboardProjection.empty().copy(
            budgetOverview = BudgetOverview(500_00, 200_00, 100_00, 400_00),
        )
        compose.setContent {
            MaterialTheme {
                HomeScreen(
                    sections = listOf(HomeSection.READY_TO_BUDGET),
                    projection = projection,
                    onBudgetClick = { budgetClicked = true },
                )
            }
        }

        compose.onNodeWithText("Available to assign").assertExists()
        compose.onNodeWithTag("readyToBudgetHero").performClick()

        assertTrue(budgetClicked)
    }

    @Test fun hidingBalancesMasksTheReadyToBudgetAmount() {
        BalanceVisibility.hidden = true
        val projection = HomeDashboardProjection.empty().copy(
            budgetOverview = BudgetOverview(500_00, 200_00, 100_00, 400_00),
        )
        compose.setContent {
            MaterialTheme {
                HomeScreen(
                    sections = listOf(HomeSection.READY_TO_BUDGET),
                    projection = projection,
                )
            }
        }

        compose.onNodeWithText("••••").assertExists()
    }

    @Test fun emptySectionsShowTheirEmptyStateCopy() {
        compose.setContent {
            MaterialTheme {
                HomeScreen(
                    sections = listOf(
                        HomeSection.FAVORITE_CATEGORIES,
                        HomeSection.FAVORITE_ACCOUNTS,
                        HomeSection.UPCOMING,
                        HomeSection.RECENT_ACTIVITY,
                    ),
                )
            }
        }

        compose.onNodeWithText("No favorite categories yet").assertExists()
        compose.onNodeWithText("No favorite accounts yet").assertExists()
        compose.onNodeWithText("No upcoming bills or schedules").assertExists()
        compose.onNodeWithText("No recent activity").assertExists()
    }

    @Test fun lastHomeSectionScrollsAboveTheTransactionFab() {
        val projection = HomeDashboardProjection.empty().copy(
            recentTransactions = List(5) { index ->
                Transaction("t$index", "20260920", "Last activity ${index + 1}", "Dining", "Checking", -500, false)
            },
        )
        compose.setContent {
            MaterialTheme {
                Scaffold(
                    floatingActionButton = {
                        ExtendedFloatingActionButton(
                            onClick = {},
                            modifier = Modifier.testTag("transactionFab"),
                        ) { androidx.compose.material3.Text("Transaction") }
                    },
                ) { padding ->
                    HomeScreen(
                        modifier = Modifier.fillMaxSize().padding(padding),
                        sections = HomeSection.entries.toList(),
                        projection = projection,
                    )
                }
            }
        }

        compose.onNodeWithTag("homeList").performScrollToNode(hasText("Last activity 5"))
        compose.waitForIdle()

        compose.onNodeWithText("Last activity 5").assertExists()
        compose.onNodeWithTag("transactionFab").assertExists()
    }

    @Test fun tappingASectionTitleReportsTheToggleAndACollapsedSectionHidesItsRows() {
        var toggled: HomeSection? = null
        val transaction = Transaction("t1", "2026-09-20", "Coffee Shop", "Dining", "Checking", -500, false)
        val projection = HomeDashboardProjection.empty().copy(recentTransactions = listOf(transaction))
        var collapsed by mutableStateOf(emptySet<HomeSection>())
        compose.setContent {
            MaterialTheme {
                HomeScreen(
                    sections = listOf(HomeSection.RECENT_ACTIVITY),
                    projection = projection,
                    collapsedSections = collapsed,
                    onToggleCollapsed = { toggled = it; collapsed = setOf(it) },
                )
            }
        }

        compose.onNodeWithText("Coffee Shop").assertExists()
        compose.onNodeWithText("Recent Activity").performClick()

        assertEquals(HomeSection.RECENT_ACTIVITY, toggled)
        compose.onNodeWithText("Coffee Shop").assertDoesNotExist()
        compose.onNodeWithText("Recent Activity").assertExists()
    }
}
