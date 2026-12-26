package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.Team
import com.example.ui.theme.AlphaCyan
import com.example.ui.theme.AlphaCyanSoft
import com.example.ui.theme.ArenaPanel
import com.example.ui.theme.ArenaPanelBorder
import com.example.ui.theme.ArenaVoid
import com.example.ui.theme.HealthCrit
import com.example.ui.theme.HealthGreen
import com.example.ui.theme.HealthWarn
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.OmegaCoral
import com.example.ui.theme.OmegaCoralSoft
import com.example.ui.theme.ShieldBlue

fun teamAccentColor(team: Team): Color = when (team) {
    Team.ALPHA -> AlphaCyan
    Team.OMEGA -> OmegaCoral
    Team.UNASSIGNED -> InkSecondary
}

fun teamSoftColor(team: Team): Color = when (team) {
    Team.ALPHA -> AlphaCyanSoft
    Team.OMEGA -> OmegaCoralSoft
    Team.UNASSIGNED -> ArenaPanel
}

@Composable
fun TacticalPanel(
    modifier: Modifier = Modifier,
    borderColor: Color = ArenaPanelBorder,
    backgroundColor: Color = ArenaPanel,
    cutSize: Dp = 10.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    val shape = CutCornerShape(cutSize)
    Box(
        modifier = modifier
            .clip(shape)
            .background(backgroundColor)
            .border(1.dp, borderColor, shape),
        content = content,
    )
}

@Composable
fun TacticalButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    accent: Color = AlphaCyan,
    filled: Boolean = true,
    enabled: Boolean = true,
    testTag: String? = null,
) {
    val shape = CutCornerShape(8.dp)
    val bgBrush = if (filled && enabled) {
        Brush.horizontalGradient(listOf(accent.copy(alpha = 0.92f), accent.copy(alpha = 0.72f)))
    } else {
        Brush.horizontalGradient(listOf(ArenaPanel, ArenaPanel))
    }
    val contentColor = if (filled && enabled) ArenaVoid else if (enabled) accent else InkSecondary.copy(alpha = 0.5f)
    val borderColor = if (enabled) accent.copy(alpha = if (filled) 1f else 0.75f) else ArenaPanelBorder

    Box(
        modifier = modifier
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(bgBrush)
            .border(BorderStroke(1.2.dp, borderColor), shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text.uppercase(),
                style = MaterialTheme.typography.labelLarge,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun StatusPill(
    label: String,
    dotColor: Color,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    onClick: (() -> Unit)? = null,
) {
    val shape = CutCornerShape(6.dp)
    Surface(
        modifier = modifier
            .heightIn(min = if (onClick != null) 48.dp else 28.dp)
            .clip(shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        color = ArenaPanel,
        border = BorderStroke(1.dp, dotColor.copy(alpha = 0.55f)),
        shape = shape,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = dotColor, modifier = Modifier.size(14.dp))
            } else {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CutCornerShape(2.dp))
                        .background(dotColor),
                )
            }
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = InkPrimary,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
fun SegmentedHealthBar(
    health: Int,
    maxHealth: Int,
    shieldActive: Boolean,
    modifier: Modifier = Modifier,
) {
    val fraction = (health.toFloat() / maxHealth.toFloat()).coerceIn(0f, 1f)
    val barColor = when {
        shieldActive -> ShieldBlue
        fraction > 0.55f -> HealthGreen
        fraction > 0.25f -> HealthWarn
        else -> HealthCrit
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(10.dp)
            .clip(CutCornerShape(3.dp))
            .background(Color(0x66060D1A))
            .border(1.dp, barColor.copy(alpha = 0.45f), CutCornerShape(3.dp)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(fraction)
                .background(
                    Brush.horizontalGradient(
                        listOf(barColor.copy(alpha = 0.85f), barColor),
                    ),
                ),
        )
    }
}

fun formatClock(totalSeconds: Int): String {
    val s = totalSeconds.coerceAtLeast(0)
    val m = s / 60
    val rem = s % 60
    return "%d:%02d".format(m, rem)
}
