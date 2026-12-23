package com.azimulkabir.actua.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.azimulkabir.actua.ui.components.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.budget.ActiveBudgetStore
import com.azimulkabir.actua.data.budget.BudgetFileManager
import com.azimulkabir.actua.data.budget.DemoBudgetManager
import com.azimulkabir.actua.ui.settings.ConnectionScreen
import com.azimulkabir.actua.ui.theme.Spacing
import com.azimulkabir.actua.ui.theme.actuaButtonShape
import com.azimulkabir.actua.util.suspendRunCatching
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The steps of first-launch onboarding, in the order a new user meets them. */
internal enum class OnboardingStep { GetStarted, Server, Restore }

/**
 * Start locally, connect to an Actual Budget server, restore a backup or try the demo.
 */
@Composable
internal fun OnboardingScreen(
    onBeforeBudgetReplacement: () -> Unit,
    onBudgetInstalled: () -> Unit,
    onLocalCreated: () -> Unit,
    onManage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var step by rememberSaveable { mutableStateOf(OnboardingStep.GetStarted) }
    when (step) {
        OnboardingStep.GetStarted -> OnboardingGetStarted(
            onConnect = { step = OnboardingStep.Server },
            onLocalCreated = onLocalCreated,
            onManage = onManage,
            onRestore = { step = OnboardingStep.Restore },
            onBeforeBudgetReplacement = onBeforeBudgetReplacement,
            onBudgetInstalled = onBudgetInstalled,
            modifier = modifier,
        )
        OnboardingStep.Server -> {
            BackHandler { step = OnboardingStep.GetStarted }
            ConnectionScreen(
                onBack = { step = OnboardingStep.GetStarted },
                onBeforeBudgetReplacement = onBeforeBudgetReplacement,
                onBudgetInstalled = onBudgetInstalled,
                onboarding = true,
                modifier = modifier,
            )
        }
        OnboardingStep.Restore -> {
            BackHandler { step = OnboardingStep.GetStarted }
            Column(modifier = modifier.fillMaxSize()) {
                IconButton(onClick = { step = OnboardingStep.GetStarted }) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.fs_back))
                }
                NoBudgetScreen(
                    onConnect = { step = OnboardingStep.Server },
                    onBudgetInstalled = onBudgetInstalled,
                    modifier = Modifier.weight(1f),
                    restoreOnly = true,
                )
            }
        }
    }
}

@Composable
private fun OnboardingGetStarted(
    onConnect: () -> Unit,
    onRestore: () -> Unit,
    onBeforeBudgetReplacement: () -> Unit,
    onBudgetInstalled: () -> Unit,
    onLocalCreated: () -> Unit,
    onManage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val files = remember { BudgetFileManager(context) }
    var openingDemo by remember { mutableStateOf(false) }
    var creatingStandalone by remember { mutableStateOf(false) }
    var demoError by remember { mutableStateOf<String?>(null) }
    val demoFailed = stringResource(R.string.could_not_create_demo_budget)

    fun openDemo() {
        openingDemo = true
        demoError = null
        onBeforeBudgetReplacement()
        scope.launch {
            suspendRunCatching { withContext(Dispatchers.IO) { DemoBudgetManager.recreate(files) } }
                .onSuccess { metadata -> ActiveBudgetStore(context).budgetId = metadata.id }
                .onFailure { demoError = it.message ?: demoFailed }
            // Reopens the repository either way: it was closed before the demo budget replaced it.
            onBudgetInstalled()
            openingDemo = false
        }
    }

    OnboardingPage(modifier) {
        Text(
            stringResource(R.string.onboarding_welcome_title),
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(R.string.onboarding_welcome_subtitle),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        OnboardingChoice(
            icon = Icons.Outlined.AccountBalanceWallet,
            primary = true,
            title = stringResource(R.string.onboarding_standalone),
            description = stringResource(R.string.onboarding_standalone_note),
            onClick = { creatingStandalone = true },
            enabled = !openingDemo,
        )
        OnboardingChoice(
            title = stringResource(R.string.onboarding_connect_server),
            description = stringResource(R.string.onboarding_connect_server_note),
            onClick = onConnect,
            enabled = !openingDemo,
            icon = Icons.Outlined.CloudSync,
        )
        OnboardingChoice(
            title = stringResource(R.string.onboarding_restore_backup),
            description = stringResource(R.string.onboarding_restore_backup_note),
            icon = Icons.Outlined.Restore,
            onClick = onRestore,
            enabled = !openingDemo,
        )
        OnboardingChoice(
            title = stringResource(R.string.onboarding_try_demo),
            description = stringResource(R.string.onboarding_demo_note),
            icon = Icons.Outlined.Explore,
            onClick = ::openDemo,
            enabled = !openingDemo,
            busy = openingDemo,
        )
        demoError?.let { Text(it, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center) }
        TextButton(onClick = onManage, enabled = !openingDemo) {
            Text(stringResource(R.string.navigation_manage))
        }
    }
    if (creatingStandalone) {
        CreateLocalBudgetDialog(
            onDismiss = { creatingStandalone = false },
            onCreated = {
                creatingStandalone = false
                onLocalCreated()
                onBudgetInstalled()
            },
        )
    }
}

/** One way to start: a button with a one-line explanation of what it does underneath. */
@Composable
private fun OnboardingChoice(
    icon: ImageVector,
    title: String,
    description: String,
    onClick: () -> Unit,
    enabled: Boolean,
    primary: Boolean = false,
    busy: Boolean = false,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs), horizontalAlignment = Alignment.CenterHorizontally) {
        val content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {
            if (busy) CircularProgressIndicator(Modifier.padding(end = Spacing.sm).size(18.dp), strokeWidth = 2.dp)
            else Icon(icon, contentDescription = null, modifier = Modifier.padding(end = Spacing.sm).size(20.dp))
            Text(title, textAlign = TextAlign.Center)
        }
        val buttonModifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
        if (primary) {
            Button(onClick = onClick, enabled = enabled, shape = actuaButtonShape(), modifier = buttonModifier, content = content)
        } else {
            FilledTonalButton(onClick = onClick, enabled = enabled, shape = actuaButtonShape(), modifier = buttonModifier, content = content)
        }
        Text(
            description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun OnboardingPage(modifier: Modifier, content: @Composable () -> Unit) {
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.xxl),
        verticalArrangement = Arrangement.spacedBy(Spacing.lg, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) { content() }
}
