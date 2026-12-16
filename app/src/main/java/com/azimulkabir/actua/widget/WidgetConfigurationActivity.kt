package com.azimulkabir.actua.widget

import com.azimulkabir.actua.ui.theme.actuaButtonShape
import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.ActuaRepository
import com.azimulkabir.actua.data.budget.ActiveBudgetStore
import com.azimulkabir.actua.data.preferences.FavoritePreferences
import com.azimulkabir.actua.ui.settings.WidgetLookSection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class WidgetChoice(val id: String, val name: String, val subtitle: String)

class WidgetConfigurationActivity : WidgetConfigurationBaseActivity() {
    private var widgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        widgetId = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        )
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }
        setResult(
            Activity.RESULT_CANCELED,
            Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId),
        )
        val kind = kindForWidget(widgetId) ?: run {
            finish()
            return
        }
        enableEdgeToEdge()
        setContent {
            WidgetConfigurationTheme(this) {
                WidgetConfigurationScreen(
                    kind = kind,
                    widgetId = widgetId,
                    onCancel = ::finish,
                    onSave = { selected, style, look -> save(kind, selected, style, look) },
                    loadChoices = { loadChoices(kind) },
                )
            }
        }
    }

    private fun kindForWidget(widgetId: Int): WidgetKind? {
        val provider = AppWidgetManager.getInstance(this).getAppWidgetInfo(widgetId)?.provider ?: return null
        return when (provider) {
            ComponentName(this, FavouriteCategoriesWidgetProvider::class.java) -> WidgetKind.Categories
            ComponentName(this, AccountBalancesWidgetProvider::class.java) -> WidgetKind.Accounts
            ComponentName(this, SingleCategoryWidgetProvider::class.java) -> WidgetKind.SingleCategory
            ComponentName(this, SingleAccountWidgetProvider::class.java) -> WidgetKind.SingleAccount
            ComponentName(this, ReportCardWidgetProvider::class.java) -> WidgetKind.ReportCard
            else -> null
        }
    }

    private suspend fun loadChoices(kind: WidgetKind): List<WidgetChoice> = withContext(Dispatchers.IO) {
        val repository = ActuaRepository(this@WidgetConfigurationActivity)
        try {
            when (kind) {
                WidgetKind.Categories, WidgetKind.SingleCategory -> repository.budgetGroups()
                    .filterNot { it.hidden || it.isIncome }
                    .flatMap { group -> group.categories.filterNot { it.hidden }.mapNotNull { category ->
                        category.id?.let { WidgetChoice(it, category.name, group.name) }
                    } }
                WidgetKind.Accounts, WidgetKind.SingleAccount -> repository.accounts().filterNot { it.closed }.map {
                    WidgetChoice(
                        it.id, it.name,
                        if (it.offBudget) getString(R.string.widget_off_budget) else it.type,
                    )
                }
                WidgetKind.ReportCard -> repository.reportCardChoices().map {
                    WidgetChoice(it.id, it.name, "${it.kindLabel} · ${it.pageName}")
                }
            }
        } finally {
            repository.close()
        }
    }

    private fun save(kind: WidgetKind, selected: Set<String>, style: WidgetRowStyle, look: WidgetLookOverride?) {
        look?.let { WidgetLookPreferences(this).save(widgetId, it) }
        if (kind == WidgetKind.Categories) {
            val budgetId = ActiveBudgetStore(this).budgetId ?: "no-budget"
            FavoritePreferences(this).replace(budgetId, FavoritePreferences.Type.CATEGORY, selected)
        }
        WidgetPreferences(this).save(kind, widgetId, selected)
        if (kind.hasRowStyle) WidgetPreferences(this).saveRowStyle(kind, widgetId, style)
        lifecycleScope.launch(Dispatchers.IO) {
            val manager = AppWidgetManager.getInstance(this@WidgetConfigurationActivity)
            val provider = when (kind) {
                WidgetKind.Categories -> FavouriteCategoriesWidgetProvider()
                WidgetKind.Accounts -> AccountBalancesWidgetProvider()
                WidgetKind.SingleCategory -> SingleCategoryWidgetProvider()
                WidgetKind.SingleAccount -> SingleAccountWidgetProvider()
                WidgetKind.ReportCard -> ReportCardWidgetProvider()
            }
            WidgetUpdater.update(this@WidgetConfigurationActivity, manager, widgetId, provider)
            withContext(Dispatchers.Main) {
                setResult(Activity.RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
                finish()
            }
        }
    }
}

/** The list widgets, whose rows can be Simple or Highlighted. */
internal val WidgetKind.hasRowStyle: Boolean
    get() = this == WidgetKind.Categories || this == WidgetKind.Accounts

/** A list this long is worth searching. */
internal const val WIDGET_SEARCH_THRESHOLD = 8

/** The choices whose name or group contains [query], ignoring case; all of them for a blank query. */
internal fun List<WidgetChoice>.matching(query: String): List<WidgetChoice> {
    val needle = query.trim()
    if (needle.isEmpty()) return this
    return filter { it.name.contains(needle, ignoreCase = true) || it.subtitle.contains(needle, ignoreCase = true) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WidgetConfigurationScreen(
    kind: WidgetKind,
    widgetId: Int,
    onCancel: () -> Unit,
    onSave: (Set<String>, WidgetRowStyle, WidgetLookOverride?) -> Unit,
    loadChoices: suspend () -> List<WidgetChoice>,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var choices by remember { mutableStateOf<List<WidgetChoice>?>(null) }
    var query by remember { mutableStateOf("") }
    var selected by remember(kind, widgetId) {
        val existing = if (kind == WidgetKind.Categories) {
            val budgetId = ActiveBudgetStore(context).budgetId ?: "no-budget"
            FavoritePreferences(context).ids(budgetId, FavoritePreferences.Type.CATEGORY)
        } else {
            WidgetPreferences(context).selected(kind, widgetId)
        }
        mutableStateOf(existing)
    }
    var rowStyle by remember(kind, widgetId) { mutableStateOf(WidgetPreferences(context).rowStyle(kind, widgetId)) }
    var look by remember(widgetId) { mutableStateOf(WidgetLookPreferences(context).override(widgetId)) }
    val lookAvailable = WidgetStyles.accentTintedAvailable()
    LaunchedEffect(kind) { choices = loadChoices() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(stringResource(
                        when (kind) {
                            WidgetKind.Categories -> R.string.widget_favourite_categories
                            WidgetKind.Accounts -> R.string.widget_account_balances
                            WidgetKind.SingleCategory -> R.string.widget_single_category
                            WidgetKind.SingleAccount -> R.string.widget_single_account
                            WidgetKind.ReportCard -> R.string.widget_report_card
                        },
                    ))
                },
                navigationIcon = {
                    IconButton(onClick = onCancel) {
                        Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.widget_action_cancel))
                    }
                },
            )
        },
        bottomBar = {
            Button(shape = actuaButtonShape(), 
                onClick = { onSave(selected, rowStyle, look.takeIf { lookAvailable && widgetLookIsSupporter(context) }) },
                enabled = selected.isNotEmpty(),
                modifier = Modifier.fillMaxWidth().padding(16.dp),
            ) { Text(stringResource(R.string.widget_add)) }
        },
    ) { padding ->
        val loaded = choices
        when {
            loaded == null -> Column(
                Modifier.fillMaxSize().padding(padding),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) { CircularProgressIndicator() }

            loaded.isEmpty() -> ConfigurationMessage(
                stringResource(R.string.widget_no_available_items),
                Modifier.fillMaxSize().padding(padding),
            )

            else -> Column(Modifier.fillMaxSize().padding(padding)) {
                Text(
                    stringResource(
                        when (kind) {
                            WidgetKind.Categories -> R.string.widget_choose_categories
                            WidgetKind.Accounts -> R.string.widget_choose_accounts
                            WidgetKind.SingleCategory -> R.string.widget_choose_category
                            WidgetKind.SingleAccount -> R.string.widget_choose_account
                            WidgetKind.ReportCard -> R.string.widget_choose_report_card
                        },
                    ),
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (kind.hasRowStyle) {
                    RowStyleChoice(rowStyle, onChange = { rowStyle = it })
                }
                if (loaded.size >= WIDGET_SEARCH_THRESHOLD) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        singleLine = true,
                        placeholder = { Text(stringResource(R.string.widget_search_hint)) },
                        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                        trailingIcon = {
                            if (query.isNotEmpty()) {
                                IconButton(onClick = { query = "" }) {
                                    Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.widget_clear_search))
                                }
                            }
                        },
                    )
                }
                if (!kind.isSingle) {
                    Text(
                        stringResource(R.string.widget_selected_count, selected.size, MAX_WIDGET_ROWS),
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                val visible = loaded.matching(query)
                if (visible.isEmpty()) {
                    ConfigurationMessage(
                        stringResource(R.string.widget_no_matches, query.trim()),
                        Modifier.fillMaxSize(),
                    )
                } else {
                    LazyColumn(Modifier.fillMaxSize().selectableGroup()) {
                        if (lookAvailable) {
                            item(key = "widget_look") {
                                Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                                    WidgetLookSection(widgetLookIsSupporter(context), look, onLookChange = { look = it })
                                }
                            }
                        }
                        items(visible, key = { it.id }) { choice ->
                            val checked = choice.id in selected
                            if (kind.isSingle) {
                                // One widget shows one item: picking another replaces the choice.
                                ListItem(
                                    headlineContent = { Text(choice.name) },
                                    supportingContent = { Text(choice.subtitle) },
                                    leadingContent = { RadioButton(selected = checked, onClick = null) },
                                    modifier = Modifier.selectable(
                                        selected = checked,
                                        role = Role.RadioButton,
                                        onClick = { selected = setOf(choice.id) },
                                    ),
                                )
                            } else {
                                val enabled = checked || selected.size < MAX_WIDGET_ROWS
                                ListItem(
                                    headlineContent = { Text(choice.name) },
                                    supportingContent = { Text(choice.subtitle) },
                                    leadingContent = { Checkbox(checked = checked, onCheckedChange = null, enabled = enabled) },
                                    modifier = Modifier.toggleable(
                                        value = checked,
                                        enabled = enabled,
                                        role = Role.Checkbox,
                                        onValueChange = { on -> selected = if (on) selected + choice.id else selected - choice.id },
                                    ),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Simple (plain amounts, for narrow widgets) or Highlighted (amounts in a pill, for wider ones). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RowStyleChoice(style: WidgetRowStyle, onChange: (WidgetRowStyle) -> Unit) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
        Text(
            stringResource(R.string.widget_row_style),
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            WidgetRowStyle.entries.forEachIndexed { index, option ->
                SegmentedButton(
                    selected = option == style,
                    onClick = { onChange(option) },
                    shape = SegmentedButtonDefaults.itemShape(index, WidgetRowStyle.entries.size),
                ) {
                    Text(stringResource(when (option) {
                        WidgetRowStyle.Simple -> R.string.widget_row_style_simple
                        WidgetRowStyle.Highlighted -> R.string.widget_row_style_highlighted
                    }))
                }
            }
        }
    }
}

@Composable
private fun ConfigurationMessage(text: String, modifier: Modifier = Modifier) {
    Column(
        modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            Icons.Outlined.Search,
            contentDescription = null,
            modifier = Modifier.size(40.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text,
            modifier = Modifier.padding(top = 12.dp),
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
