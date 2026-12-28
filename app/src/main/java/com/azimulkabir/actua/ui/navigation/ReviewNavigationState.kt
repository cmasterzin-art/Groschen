package com.azimulkabir.actua.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue

/**
 * Saved return markers for the active budget's action center, monthly close and bank review.
 * Keep related Compose state in a single holder so the generated navigation dispatch captures
 * one JVM reference instead of an independent parameter for every saved property.
 */
internal class ReviewNavigationState(
    categoryMonth: MutableState<String?>,
    billsOriginTab: MutableState<MainDestination?>,
    budgetOriginTab: MutableState<MainDestination?>,
    budgetOriginDetail: MutableState<DetailDestination>,
    previousMonth: MutableState<String?>,
    bankFocus: MutableState<String?>,
    bankOwner: MutableState<String?>,
    bankRequest: MutableIntState,
) {
    var categoryMonth by categoryMonth
    var billsOriginTab by billsOriginTab
    var budgetOriginTab by budgetOriginTab
    var budgetOriginDetail by budgetOriginDetail
    var previousMonth by previousMonth
    var bankFocus by bankFocus
    var bankOwner by bankOwner
    var bankRequest by bankRequest
}

@Composable
internal fun rememberReviewNavigationState(activeBudgetId: String?): ReviewNavigationState =
    ReviewNavigationState(
        categoryMonth = rememberSaveable(activeBudgetId) { mutableStateOf<String?>(null) },
        billsOriginTab = rememberSaveable(activeBudgetId) { mutableStateOf<MainDestination?>(null) },
        budgetOriginTab = rememberSaveable(activeBudgetId) { mutableStateOf<MainDestination?>(null) },
        budgetOriginDetail = rememberSaveable(activeBudgetId) { mutableStateOf(DetailDestination.Main) },
        previousMonth = rememberSaveable(activeBudgetId) { mutableStateOf<String?>(null) },
        bankFocus = rememberSaveable(activeBudgetId) { mutableStateOf<String?>(null) },
        bankOwner = rememberSaveable(activeBudgetId) { mutableStateOf<String?>(null) },
        bankRequest = rememberSaveable(activeBudgetId) { mutableIntStateOf(0) },
    )
