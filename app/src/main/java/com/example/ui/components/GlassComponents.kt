package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.ActivePillBg
import com.example.ui.theme.ActivePillText
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassBorderStrong
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.GlassSurfaceElevated
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SignalDanger
import com.example.ui.theme.SignalReady
import com.example.ui.theme.SignalWarn
import com.example.ui.theme.SmokedBase
import com.example.ui.theme.SmokedDeep
import com.example.ui.theme.TextDimmed
import com.example.ui.theme.TextPrimary

@Composable
fun SmokedGlassCard(
    modifier: Modifier = Modifier,
    elevated: Boolean = false,
    cornerRadius: Dp = 20.dp,
    contentPadding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val bgColor = if (elevated) GlassSurfaceElevated else GlassSurface
    val borderColor = if (elevated) GlassBorderStrong else GlassBorder
    Column(
        modifier = modifier
            .clip(shape)
            .background(bgColor)
            .drawBehind {
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (elevated) 0.05f else 0.03f),
                            Color.Transparent
                        ),
                        start = Offset.Zero,
                        end = Offset(size.width, size.height)
                    )
                )
            }
            .border(1.dp, borderColor, shape)
            .padding(contentPadding),
        content = content
    )
}

@Composable
fun MonochromePillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    loading: Boolean = false,
    secondary: Boolean = false,
    testTag: String? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "pillScale"
    )
    val baseModifier = modifier
        .heightIn(min = 48.dp)
        .scale(scale)
        .let { if (testTag != null) it.testTag(testTag) else it }

    if (secondary) {
        OutlinedButton(
            onClick = onClick,
            enabled = enabled && !loading,
            interactionSource = interactionSource,
            shape = RoundedCornerShape(50),
            border = BorderStroke(1.dp, GlassBorderStrong),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = GlassSurface,
                contentColor = TextPrimary,
                disabledContentColor = TextDimmed
            ),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
            modifier = baseModifier
        ) {
            PillButtonInner(text = text, icon = icon, loading = loading, tint = TextPrimary)
        }
    } else {
        Button(
            onClick = onClick,
            enabled = enabled && !loading,
            interactionSource = interactionSource,
            shape = RoundedCornerShape(50),
            colors = ButtonDefaults.buttonColors(
                containerColor = ActivePillBg,
                contentColor = ActivePillText,
                disabledContainerColor = GlassSurfaceElevated,
                disabledContentColor = TextDimmed
            ),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            modifier = baseModifier
        ) {
            PillButtonInner(
                text = text,
                icon = icon,
                loading = loading,
                tint = if (enabled && !loading) ActivePillText else TextDimmed
            )
        }
    }
}

@Composable
private fun PillButtonInner(
    text: String,
    icon: ImageVector?,
    loading: Boolean,
    tint: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
                color = tint
            )
            Spacer(Modifier.width(8.dp))
        } else if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun SmokedChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    testTag: String? = null
) {
    val bg = if (selected) ActivePillBg else GlassSurface
    val fg = if (selected) ActivePillText else TextPrimary
    val border = if (selected) ActivePillBg else GlassBorder

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = bg,
        contentColor = fg,
        border = BorderStroke(1.dp, border),
        modifier = modifier
            .heightIn(min = 48.dp)
            .let { if (testTag != null) it.testTag(testTag) else it }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    trailing: @Composable (() -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )
            if (subtitle != null) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextDimmed
                )
            }
        }
        if (trailing != null) {
            trailing()
        }
    }
}

enum class LogLevel { INFO, SUCCESS, WARN, ERROR }

data class StudioLogEntry(
    val id: Long,
    val timestamp: String,
    val tag: String,
    val message: String,
    val level: LogLevel = LogLevel.INFO
)

@Composable
fun CollapsibleConsoleDrawer(
    logs: List<StudioLogEntry>,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    LaunchedEffect(logs.size, expanded) {
        if (expanded && logs.isNotEmpty()) {
            listState.animateScrollToItem(logs.lastIndex)
        }
    }

    val shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(SmokedDeep.copy(alpha = 0.96f))
            .border(1.dp, GlassBorder, shape)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable(onClick = onToggleExpanded)
                .padding(horizontal = 14.dp, vertical = 6.dp)
                .testTag("console_drawer_toggle"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = MeyIcons.Terminal,
                    contentDescription = "Console Logs",
                    tint = TextDimmed,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "CONSOLE (${logs.size})",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextPrimary
                )
                logs.lastOrNull()?.let { latest ->
                    Text(
                        text = latest.message,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextDimmed,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (expanded && logs.isNotEmpty()) {
                    IconButton(
                        onClick = onClear,
                        modifier = Modifier.testTag("console_clear_button")
                    ) {
                        Icon(
                            imageVector = MeyIcons.Trash,
                            contentDescription = "Clear Logs",
                            tint = TextDimmed,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Icon(
                    imageVector = if (expanded) MeyIcons.ChevronDown else MeyIcons.ChevronUp,
                    contentDescription = if (expanded) "Collapse console" else "Expand console",
                    tint = TextDimmed,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(spring(stiffness = Spring.StiffnessMedium)) + fadeIn(),
            exit = shrinkVertically(spring(stiffness = Spring.StiffnessMedium)) + fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp)
                    .background(SmokedBase)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                if (logs.isEmpty()) {
                    Text(
                        text = "FFmpegKit, Media3 & Gemini telemetry will stream here.",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextDimmed,
                        modifier = Modifier.align(Alignment.Center)
                    )
                } else {
                    LazyColumn(
                        state = listState,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(logs, key = { it.id }) { entry ->
                            val color = when (entry.level) {
                                LogLevel.INFO -> TextPrimary
                                LogLevel.SUCCESS -> SignalReady
                                LogLevel.WARN -> SignalWarn
                                LogLevel.ERROR -> SignalDanger
                            }
                            Text(
                                text = "[${entry.timestamp}] [${entry.tag}] ${entry.message}",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 11.sp,
                                lineHeight = 15.sp,
                                color = color
                            )
                        }
                    }
                }
            }
        }
    }
}

data class FannedPresetItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val tag: String
)

@Composable
fun FannedPresetDeck(
    items: List<FannedPresetItem>,
    selectedId: String,
    onSelect: (FannedPresetItem) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items.forEachIndexed { index, item ->
            val selected = item.id == selectedId
            val rotation by animateFloatAsState(
                targetValue = if (selected) 0f else (index - 1) * 1.6f,
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                label = "fanRot"
            )
            val shape = RoundedCornerShape(16.dp)
            Surface(
                onClick = { onSelect(item) },
                shape = shape,
                color = if (selected) ActivePillBg else GlassSurface,
                border = BorderStroke(1.dp, if (selected) ActivePillBg else GlassBorder),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 78.dp)
                    .graphicsLayer { rotationZ = rotation }
                    .testTag("preset_card_${item.id}")
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = item.tag,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) ActivePillText.copy(alpha = 0.7f) else TextDimmed,
                        maxLines = 1
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = if (selected) ActivePillText else TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = item.subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) ActivePillText.copy(alpha = 0.75f) else TextDimmed,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
