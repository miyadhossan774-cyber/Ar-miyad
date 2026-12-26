package com.example.ui.theme

import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ArenaDarkColorScheme = darkColorScheme(
    primary = AlphaCyan,
    onPrimary = ArenaVoid,
    primaryContainer = AlphaCyanDeep,
    onPrimaryContainer = InkPrimary,
    secondary = OmegaCoral,
    onSecondary = ArenaVoid,
    secondaryContainer = OmegaCoralDeep,
    onSecondaryContainer = InkPrimary,
    tertiary = BeaconGold,
    onTertiary = ArenaVoid,
    background = ArenaVoid,
    onBackground = InkPrimary,
    surface = ArenaDeepSlate,
    onSurface = InkPrimary,
    surfaceVariant = ArenaSurfaceVariant,
    onSurfaceVariant = InkSecondary,
    outline = ArenaPanelBorder,
    error = HealthCrit,
    onError = InkPrimary,
)

private val ArenaShapes = Shapes(
    extraSmall = CutCornerShape(4.dp),
    small = CutCornerShape(6.dp),
    medium = CutCornerShape(10.dp),
    large = CutCornerShape(14.dp),
    extraLarge = CutCornerShape(18.dp),
)

@Composable
fun MyApplicationTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = ArenaDarkColorScheme,
        typography = Typography,
        shapes = ArenaShapes,
        content = content,
    )
}
