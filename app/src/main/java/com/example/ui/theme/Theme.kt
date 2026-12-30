package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class SheetGridColors(
    val headerBackground: Color,
    val headerText: Color,
    val columnLetterBg: Color,
    val columnLetterText: Color,
    val cellBackground: Color,
    val cellAltBackground: Color,
    val cellText: Color,
    val cellMutedText: Color,
    val gridLine: Color,
    val gridLineStrong: Color,
    val selectionBorder: Color
)

val LocalSheetColors = staticCompositionLocalOf {
    SheetGridColors(
        headerBackground = SheetPeachHeader,
        headerText = SheetPeachHeaderText,
        columnLetterBg = SheetLetterBgLight,
        columnLetterText = InkSecondary,
        cellBackground = SurfaceWhite,
        cellAltBackground = Color(0xFFFAFBFB),
        cellText = InkPrimary,
        cellMutedText = InkSecondary,
        gridLine = BorderLight,
        gridLineStrong = BorderStrongLight,
        selectionBorder = SheetBlue
    )
}

private val LightColorScheme = lightColorScheme(
    primary = SheetEmerald,
    onPrimary = Color.White,
    primaryContainer = SheetEmeraldContainer,
    onPrimaryContainer = OnSheetEmeraldContainer,
    secondary = SheetBlue,
    onSecondary = Color.White,
    secondaryContainer = SheetBlueContainer,
    onSecondaryContainer = OnSheetBlueContainer,
    background = CanvasLight,
    onBackground = InkPrimary,
    surface = SurfaceWhite,
    onSurface = InkPrimary,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = InkSecondary,
    outline = BorderStrongLight,
    outlineVariant = BorderLight
)

private val DarkColorScheme = darkColorScheme(
    primary = SheetEmeraldLight,
    onPrimary = Color(0xFF003914),
    primaryContainer = Color(0xFF0F4D22),
    onPrimaryContainer = SheetEmeraldContainer,
    secondary = Color(0xFF8AB4F8),
    onSecondary = Color(0xFF062E6F),
    secondaryContainer = Color(0xFF1A3A6E),
    onSecondaryContainer = SheetBlueContainer,
    background = CanvasDark,
    onBackground = InkDarkPrimary,
    surface = SurfaceDark,
    onSurface = InkDarkPrimary,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = InkDarkSecondary,
    outline = Color(0xFF5F6872),
    outlineVariant = BorderDark
)

val AppShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun LineSheetTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val sheetColors = if (darkTheme) {
        SheetGridColors(
            headerBackground = SheetPeachHeaderDark,
            headerText = SheetPeachHeaderTextDark,
            columnLetterBg = SheetLetterBgDark,
            columnLetterText = InkDarkSecondary,
            cellBackground = SurfaceDark,
            cellAltBackground = Color(0xFF1E2328),
            cellText = InkDarkPrimary,
            cellMutedText = InkDarkSecondary,
            gridLine = BorderDark,
            gridLineStrong = Color(0xFF5C6570),
            selectionBorder = Color(0xFF8AB4F8)
        )
    } else {
        SheetGridColors(
            headerBackground = SheetPeachHeader,
            headerText = SheetPeachHeaderText,
            columnLetterBg = SheetLetterBgLight,
            columnLetterText = InkSecondary,
            cellBackground = SurfaceWhite,
            cellAltBackground = Color(0xFFFAFBFB),
            cellText = InkPrimary,
            cellMutedText = InkSecondary,
            gridLine = BorderLight,
            gridLineStrong = BorderStrongLight,
            selectionBorder = SheetBlue
        )
    }

    CompositionLocalProvider(LocalSheetColors provides sheetColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = AppShapes,
            content = content
        )
    }
}
