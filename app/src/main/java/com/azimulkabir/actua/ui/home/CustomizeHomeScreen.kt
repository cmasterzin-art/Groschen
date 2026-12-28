package com.azimulkabir.actua.ui.home

import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DragHandle
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import com.azimulkabir.actua.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.azimulkabir.actua.ui.navigation.floatingBarClearance
import com.azimulkabir.actua.R
import com.azimulkabir.actua.data.home.HomeDisplayMode
import com.azimulkabir.actua.data.home.HomeLayout
import com.azimulkabir.actua.data.home.HomeLayoutPlanner
import com.azimulkabir.actua.data.home.HomeSection
import com.azimulkabir.actua.ui.components.ActuaGroupedItem
import com.azimulkabir.actua.ui.components.ActuaScreenHeader
import com.azimulkabir.actua.ui.components.GroupPosition
import com.azimulkabir.actua.ui.components.dragReorderHandle
import com.azimulkabir.actua.ui.theme.Spacing
import kotlinx.coroutines.delay

private const val ROW_HEIGHT_DP = 64
private const val EDGE_SCROLL_ZONE_PX = 100f
private const val EDGE_SCROLL_SPEED_PX = 14f
private const val EDGE_SCROLL_POLL_DELAY_MS = 16L

/**
 * Show/hide and reorder the optional Home sections. Ready to Budget is pinned first and always
 * visible (see [HomeLayoutPlanner]), so it renders without a drag handle or visibility switch.
 *
 * Drag mutates [localOrder] in memory only; [onLayoutChange] fires once per committed change
 * (drag end, a switch flip, or Restore Defaults) rather than on every row crossed during a drag.
 */
@Composable
fun CustomizeHomeScreen(
    layout: HomeLayout,
    onBack: () -> Unit,
    onLayoutChange: (HomeLayout) -> Unit,
    modifier: Modifier = Modifier,
    tracking: Boolean = false,
    displayMode: HomeDisplayMode = HomeDisplayMode.COMPLETE,
    onDisplayModeChange: (HomeDisplayMode) -> Unit = {},
) {
    val sanitized = remember(layout, tracking) {
        HomeLayoutPlanner.restrict(HomeLayoutPlanner.sanitize(layout, tracking), tracking)
    }
    var localOrder by remember(sanitized) { mutableStateOf(sanitized.order) }
    var localHidden by remember(sanitized) { mutableStateOf(sanitized.hidden) }
    var draggingSection by remember { mutableStateOf<HomeSection?>(null) }
    var dragStartOrder by remember { mutableStateOf(sanitized.order) }
    var dragOffsetPx by remember { mutableStateOf(0f) }
    LaunchedEffect(sanitized) {
        if (draggingSection == null) {
            localOrder = sanitized.order
            localHidden = sanitized.hidden
        }
    }

    val listState = rememberLazyListState()
    val density = LocalDensity.current
    val rowHeightPx = with(density) { ROW_HEIGHT_DP.dp.toPx() }

    fun autoScrollDirection(section: HomeSection): Int {
        val info = listState.layoutInfo
        val item = info.visibleItemsInfo.firstOrNull { it.key == section.name } ?: return 0
        val top = item.offset + dragOffsetPx
        val bottom = top + item.size
        return when {
            top < EDGE_SCROLL_ZONE_PX -> -1
            bottom > info.viewportEndOffset - EDGE_SCROLL_ZONE_PX -> 1
            else -> 0
        }
    }

    fun checkSwaps(section: HomeSection) {
        while (dragOffsetPx > rowHeightPx / 2) {
            val stepped = HomeLayoutPlanner.moveSectionDown(localOrder, section, tracking)
            if (stepped != null) { localOrder = stepped; dragOffsetPx -= rowHeightPx } else { dragOffsetPx = rowHeightPx / 2; break }
        }
        while (dragOffsetPx < -rowHeightPx / 2) {
            val stepped = HomeLayoutPlanner.moveSectionUp(localOrder, section, tracking)
            if (stepped != null) { localOrder = stepped; dragOffsetPx += rowHeightPx } else { dragOffsetPx = -rowHeightPx / 2; break }
        }
    }

    fun onDragStart(section: HomeSection) {
        draggingSection = section
        dragStartOrder = localOrder
        dragOffsetPx = 0f
    }

    fun onDrag(section: HomeSection, deltaY: Float) {
        dragOffsetPx += deltaY
        checkSwaps(section)
    }

    fun onDragEnd(section: HomeSection) {
        if (HomeLayoutPlanner.hasMoved(dragStartOrder, localOrder, section)) {
            onLayoutChange(HomeLayout(localOrder, localHidden))
        }
        draggingSection = null
        dragOffsetPx = 0f
    }

    // A single continuous loop (rather than a scrollBy launched per drag delta, which would flood
    // the dispatcher with concurrent coroutines) so the list keeps scrolling and the dragged row
    // keeps swapping with its new neighbors even while the finger holds still at the edge. Feeding
    // the actual scrolled amount back into dragOffsetPx keeps the row glued to the finger instead
    // of drifting as the list's item offsets shift underneath it.
    LaunchedEffect(draggingSection) {
        val section = draggingSection ?: return@LaunchedEffect
        while (true) {
            val direction = autoScrollDirection(section)
            if (direction != 0) {
                val scrolled = listState.scrollBy(direction * EDGE_SCROLL_SPEED_PX)
                dragOffsetPx += scrolled
                checkSwaps(section)
            }
            delay(EDGE_SCROLL_POLL_DELAY_MS)
        }
    }

    fun stepByButton(section: HomeSection, direction: Int) {
        val stepped = if (direction < 0) HomeLayoutPlanner.moveSectionUp(localOrder, section, tracking)
            else HomeLayoutPlanner.moveSectionDown(localOrder, section, tracking)
        if (stepped == null) return
        localOrder = stepped
        onLayoutChange(HomeLayout(stepped, localHidden))
    }

    fun setHidden(section: HomeSection, hidden: Boolean) {
        localHidden = if (hidden) localHidden + section else localHidden - section
        onLayoutChange(HomeLayout(localOrder, localHidden))
    }

    val visibleOrder = localOrder
    val reorderable = remember(localOrder) { localOrder.filterNot { it == HomeSection.READY_TO_BUDGET } }

    Column(modifier.fillMaxSize()) {
        ActuaScreenHeader(title = stringResource(R.string.home_customize), onBack = onBack) {
            if (displayMode == HomeDisplayMode.COMPLETE) IconButton(onClick = {
                val defaults = HomeLayoutPlanner.restrict(HomeLayout.default(tracking), tracking)
                localOrder = defaults.order
                localHidden = defaults.hidden
                onLayoutChange(defaults)
            }) {
                Icon(Icons.Outlined.RestartAlt, contentDescription = stringResource(R.string.home_restore_layout))
            }
        }
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().testTag("customizeHomeList"),
            contentPadding = PaddingValues(top = Spacing.sm, bottom = floatingBarClearance() + Spacing.xl),
        ) {
            item(key = "home-display-mode") {
                Column(Modifier.fillMaxWidth().padding(horizontal = Spacing.screenHorizontal)) {
                    Text(stringResource(R.string.g090_home_mode), style = MaterialTheme.typography.titleSmall)
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        listOf(HomeDisplayMode.ESSENTIAL, HomeDisplayMode.COMPLETE).forEachIndexed { index, mode ->
                            SegmentedButton(
                                selected = displayMode == mode,
                                onClick = { if (displayMode != mode) onDisplayModeChange(mode) },
                                shape = SegmentedButtonDefaults.itemShape(index, 2),
                            ) {
                                Text(stringResource(if (mode == HomeDisplayMode.ESSENTIAL)
                                    R.string.g090_essential else R.string.g090_complete))
                            }
                        }
                    }
                    Text(
                        stringResource(if (displayMode == HomeDisplayMode.ESSENTIAL)
                            R.string.g090_essential_hint else R.string.home_customize_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = Spacing.sm),
                    )
                }
            }
            if (displayMode == HomeDisplayMode.ESSENTIAL) {
                val essential = layout.sectionsFor(displayMode, tracking)
                itemsIndexed(essential, key = { _, section -> section.name }) { index, section ->
                    ActuaGroupedItem(position = GroupPosition.of(index, essential.size)) {
                        Text(stringResource(section.titleRes), style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.fillMaxWidth().padding(Spacing.md))
                    }
                }
                return@LazyColumn
            }
            itemsIndexed(visibleOrder, key = { _, section -> section.name }) { index, section ->
                val isDragging = draggingSection == section
                val reorderIndex = reorderable.indexOf(section)
                ActuaGroupedItem(
                    position = GroupPosition.of(index, visibleOrder.size),
                    modifier = Modifier
                        .graphicsLayer { translationY = if (isDragging) dragOffsetPx else 0f }
                        .alpha(if (isDragging) 0.85f else 1f),
                ) {
                    HomeSectionRow(
                        section = section,
                        hidden = section in localHidden,
                        modifier = Modifier.fillMaxWidth().height(ROW_HEIGHT_DP.dp),
                        onDragStart = { onDragStart(section) },
                        onDrag = { deltaY -> onDrag(section, deltaY) },
                        onDragEnd = { onDragEnd(section) },
                        onMoveUp = { stepByButton(section, -1) },
                        onMoveDown = { stepByButton(section, +1) },
                        onHiddenChange = { hidden -> setHidden(section, hidden) },
                        canMoveUp = reorderIndex > 0,
                        canMoveDown = reorderIndex in 0 until reorderable.size - 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeSectionRow(
    section: HomeSection,
    hidden: Boolean,
    modifier: Modifier = Modifier,
    onDragStart: () -> Unit,
    onDrag: (Float) -> Unit,
    onDragEnd: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onHiddenChange: (Boolean) -> Unit,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
) {
    val pinned = section == HomeSection.READY_TO_BUDGET
    // Resolved once: semantics lambdas are not composable, so they take the ready strings.
    val sectionTitle = stringResource(section.titleRes)
    val dragLabel = stringResource(R.string.home_drag_reorder, sectionTitle)
    val moveUpLabel = stringResource(R.string.home_move_up, sectionTitle)
    val moveDownLabel = stringResource(R.string.home_move_down, sectionTitle)
    val showSectionLabel = stringResource(R.string.home_show_section, sectionTitle)
    Row(modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (!pinned) {
            Icon(
                Icons.Outlined.DragHandle,
                contentDescription = dragLabel,
                modifier = Modifier
                    .size(44.dp)
                    .padding(8.dp)
                    .dragReorderHandle(
                        key = section,
                        onDragStart = onDragStart,
                        onDrag = onDrag,
                        onDragEnd = onDragEnd,
                    ),
            )
        } else {
            Box(Modifier.size(44.dp))
        }
        Text(
            sectionTitle,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(start = 8.dp),
        )
        if (!pinned) {
            IconButton(
                onClick = onMoveUp,
                enabled = canMoveUp,
                modifier = Modifier.semantics { contentDescription = moveUpLabel },
            ) { Icon(Icons.Outlined.KeyboardArrowUp, null) }
            IconButton(
                onClick = onMoveDown,
                enabled = canMoveDown,
                modifier = Modifier.semantics { contentDescription = moveDownLabel },
            ) { Icon(Icons.Outlined.KeyboardArrowDown, null) }
            Switch(
                checked = !hidden,
                onCheckedChange = { checked -> onHiddenChange(!checked) },
                modifier = Modifier.semantics { contentDescription = showSectionLabel },
            )
        } else {
            Text(stringResource(R.string.home_required), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
