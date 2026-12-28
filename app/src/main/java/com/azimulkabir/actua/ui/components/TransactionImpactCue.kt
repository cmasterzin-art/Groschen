package com.azimulkabir.actua.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.azimulkabir.actua.data.preferences.DisplayPreferences
import com.azimulkabir.actua.ui.theme.Spacing
import com.azimulkabir.actua.ui.theme.success
import kotlinx.coroutines.delay
import android.provider.Settings

/** How long each value of a [TransactionImpactPopup] pill holds before the next one slides in. */
private const val BALANCE_HOLD_MILLIS = 900L
private const val AMOUNT_HOLD_MILLIS = 1300L
private const val NEW_BALANCE_HOLD_MILLIS = 1800L
private const val SLIDE_MILLIS = 320

private const val STAGE_BALANCE = 0
private const val STAGE_AMOUNT = 1
private const val STAGE_NEW_BALANCE = 2

/**
 * A snapshot of how saving, editing, deleting or duplicating a transaction moved one budget
 * category's available balance, used to drive [TransactionImpactPopup]. An empty list means
 * nothing to show; more than one entry shows up when the change touches more than one category
 * (a split transaction, or an edit that moves the transaction to a different category).
 */
data class TransactionImpactCue(
    val categoryName: String,
    val balanceBeforeCents: Long,
    val balanceAfterCents: Long,
) {
    val deltaCents: Long get() = balanceAfterCents - balanceBeforeCents
    val isExpense: Boolean get() = deltaCents < 0
}

/**
 * A compact pill that slides up from the bottom of the screen for every budget category a
 * transaction change touched. Inside, one slot shows the category's previous balance, slides
 * up to the transaction amount (green with a plus for a gain, red with a minus for spend),
 * then slides up again to the new balance. Does nothing when "Show balance impact" is off in Manage.
 */
@Composable
fun TransactionImpactPopup(
    cues: List<TransactionImpactCue>,
    displayPreferences: DisplayPreferences,
    hideDecimalPlaces: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Do not animate out a previously visible amount: AnimatedVisibility keeps its content
    // alive during exit. Privacy wins immediately, including when toggled during a running cue.
    if (BalanceVisibility.hidden) {
        LaunchedEffect(cues) { if (cues.isNotEmpty()) onDismiss() }
        return
    }
    var stage by remember { mutableIntStateOf(STAGE_BALANCE) }
    // Read when a change lands, so turning the setting on or off in Manage applies to the next one.
    var enabled by remember { mutableStateOf(true) }
    LaunchedEffect(cues) {
        if (cues.isEmpty()) return@LaunchedEffect
        enabled = displayPreferences.showBalanceImpact
        if (!enabled) {
            onDismiss()
            return@LaunchedEffect
        }
        stage = STAGE_BALANCE
        delay(BALANCE_HOLD_MILLIS)
        stage = STAGE_AMOUNT
        delay(AMOUNT_HOLD_MILLIS)
        stage = STAGE_NEW_BALANCE
        delay(NEW_BALANCE_HOLD_MILLIS)
        onDismiss()
    }
    val context = LocalContext.current
    val animate = remember(cues) {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f
    }
    Box(modifier = modifier.fillMaxWidth().padding(horizontal = Spacing.lg, vertical = 128.dp)) {
        AnimatedVisibility(
            visible = cues.isNotEmpty() && enabled,
            modifier = Modifier.align(Alignment.BottomCenter).testTag("transactionImpactCue"),
            enter = slideInVertically(animationSpec = tween(SLIDE_MILLIS)) { it } + fadeIn(tween(SLIDE_MILLIS)),
            exit = slideOutVertically(animationSpec = tween(260)) { it } + fadeOut(tween(260)),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm), horizontalAlignment = Alignment.CenterHorizontally) {
                cues.forEach { cue -> TransactionImpactPill(cue, stage, animate, hideDecimalPlaces) }
            }
        }
    }
}

@Composable
private fun TransactionImpactPill(cue: TransactionImpactCue, stage: Int, animate: Boolean, hideDecimalPlaces: Boolean) {
    val accentColor = if (cue.isExpense) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.success
    val onContainer = MaterialTheme.colorScheme.onPrimaryContainer
    Card(
        shape = RoundedCornerShape(50),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Text(cue.categoryName, style = MaterialTheme.typography.labelLarge, color = onContainer, fontWeight = FontWeight.Bold)
            AnimatedContent(
                targetState = stage,
                transitionSpec = {
                    if (animate) {
                        (slideInVertically(tween(SLIDE_MILLIS)) { it } + fadeIn(tween(SLIDE_MILLIS))) togetherWith
                            (slideOutVertically(tween(SLIDE_MILLIS)) { -it } + fadeOut(tween(SLIDE_MILLIS)))
                    } else {
                        ContentTransform(EnterTransition.None, ExitTransition.None)
                    }
                },
                label = "balanceImpactValue",
            ) { value ->
                val text = when (value) {
                    STAGE_BALANCE -> formatMoneyCents(cue.balanceBeforeCents, hideDecimalPlaces)
                    STAGE_AMOUNT -> formatMoneyCents(cue.deltaCents, hideDecimalPlaces, showPositiveSign = true)
                    else -> formatMoneyCents(cue.balanceAfterCents, hideDecimalPlaces)
                }
                Text(
                    text,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (value == STAGE_BALANCE) onContainer else accentColor,
                )
            }
        }
    }
}
