package com.flaply.focus.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlin.math.abs

@Composable
fun WheelRollerPicker(
    label: String,
    value: Int,
    range: IntRange,
    accentColor: Color,
    modifier: Modifier = Modifier,
    itemHeight: Dp = 40.dp,
    width: Dp = 80.dp,
    padTwoDigits: Boolean = true,
    suffix: String = "",
    labels: List<String>? = null,
    onValueChange: (Int) -> Unit
) {
    val values = remember(range) { range.toList() }
    val initialIndex = remember(range) { (value - range.first).coerceIn(0, values.lastIndex) }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialIndex)
    val flingBehavior = rememberSnapFlingBehavior(lazyListState = listState)
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val isLightSurface = MaterialTheme.colorScheme.surface.luminance() > 0.55f
    val trackBg = if (isLightSurface) Color(0xFFE7E2D8) else Color(0xFF0D0D11)
    val trackBorder = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
    val lensBg = MaterialTheme.colorScheme.onSurface.copy(alpha = if (isLightSurface) 0.08f else 0.07f)
    val selectedFg = MaterialTheme.colorScheme.onSurface
    val unselectedFg = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.36f)

    val centerIndex by remember {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val viewportCenter = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2
            layoutInfo.visibleItemsInfo.minByOrNull { item ->
                abs((item.offset + item.size / 2) - viewportCenter)
            }?.index ?: listState.firstVisibleItemIndex
        }
    }

    LaunchedEffect(value) {
        val targetIdx = (value - range.first).coerceIn(0, values.lastIndex)
        if (!listState.isScrollInProgress && listState.firstVisibleItemIndex != targetIdx) {
            listState.scrollToItem(targetIdx)
        }
    }

    LaunchedEffect(listState) {
        snapshotFlow { centerIndex }
            .distinctUntilChanged()
            .drop(1)
            .collect { idx ->
                val newValue = values.getOrNull(idx) ?: return@collect
                if (newValue != value) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onValueChange(newValue)
                }
            }
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (label.isNotEmpty()) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(bottom = 6.dp)
            )
        }

        Box(
            modifier = Modifier
                .width(width)
                .height(itemHeight * 3)
                .clip(RoundedCornerShape(16.dp))
                .background(trackBg)
                .border(1.dp, trackBorder, RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center
        ) {
            // Clean neutral center lens with subtle accent hairline
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp)
                    .height(itemHeight)
                    .clip(RoundedCornerShape(12.dp))
                    .background(lensBg)
                    .border(1.2.dp, accentColor.copy(alpha = 0.72f), RoundedCornerShape(12.dp))
            )

            LazyColumn(
                state = listState,
                flingBehavior = flingBehavior,
                contentPadding = PaddingValues(vertical = itemHeight),
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                items(values.size) { index ->
                    val itemValue = values[index]
                    val isCenter = index == centerIndex
                    val display = labels?.getOrNull(index) ?: if (padTwoDigits) {
                        itemValue.toString().padStart(2, '0') + suffix
                    } else {
                        "$itemValue$suffix"
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(itemHeight)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                scope.launch { listState.animateScrollToItem(index) }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = display,
                            color = if (isCenter) selectedFg else unselectedFg,
                            fontSize = if (labels != null) {
                                if (isCenter) 15.sp else 12.sp
                            } else {
                                if (isCenter) 22.sp else 16.sp
                            },
                            fontWeight = if (isCenter) FontWeight.Black else FontWeight.Medium,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                            modifier = Modifier.alpha(if (isCenter) 1f else 0.72f)
                        )
                    }
                }
            }
        }
    }
}
