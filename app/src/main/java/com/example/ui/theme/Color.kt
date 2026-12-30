package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

// Primary brand colors (Google Sheets emerald inspired)
val SheetEmerald = Color(0xFF137333)
val SheetEmeraldDark = Color(0xFF0D5225)
val SheetEmeraldLight = Color(0xFF81C995)
val SheetEmeraldContainer = Color(0xFFE6F4EA)
val OnSheetEmeraldContainer = Color(0xFF0A3818)

// Secondary industrial slate blue (selection & filter accents)
val SheetBlue = Color(0xFF1A73E8)
val SheetBlueContainer = Color(0xFFD2E3FC)
val OnSheetBlueContainer = Color(0xFF0D3A73)

// Neutral surfaces
val CanvasLight = Color(0xFFF6F8F9)
val SurfaceWhite = Color(0xFFFFFFFF)
val SurfaceVariantLight = Color(0xFFF1F3F4)
val BorderLight = Color(0xFFD0D7DE)
val BorderStrongLight = Color(0xFF9AA0A6)
val InkPrimary = Color(0xFF1F2328)
val InkSecondary = Color(0xFF5F6368)

// Dark mode surfaces
val CanvasDark = Color(0xFF121517)
val SurfaceDark = Color(0xFF1B1F23)
val SurfaceVariantDark = Color(0xFF252A30)
val BorderDark = Color(0xFF3A4149)
val InkDarkPrimary = Color(0xFFE8EAED)
val InkDarkSecondary = Color(0xFF9AA0A6)

// Reference Google Sheet warm peach header
val SheetPeachHeader = Color(0xFFFCE5CD)
val SheetPeachHeaderDark = Color(0xFF4A3728)
val SheetPeachHeaderText = Color(0xFF1F2328)
val SheetPeachHeaderTextDark = Color(0xFFFFE6CC)

val SheetLetterBgLight = Color(0xFFF1F3F4)
val SheetLetterBgDark = Color(0xFF23282E)

// Dropdown pill colors matching the reference spreadsheet
@Immutable
data class PillStyle(val background: Color, val content: Color)

object SheetPills {
    val Completed = PillStyle(Color(0xFFD9EAD3), Color(0xFF137333))
    val Wip = PillStyle(Color(0xFFFCE8B2), Color(0xFF8C4F00))

    val KopinOled = PillStyle(Color(0xFFF4CCCC), Color(0xFFA61C1C))
    val XgaOled = PillStyle(Color(0xFFEAD1DC), Color(0xFF741B47))

    val Atto = PillStyle(Color(0xFFF9CB9C), Color(0xFF783F04))
    val Athena = PillStyle(Color(0xFFD2E3FC), Color(0xFF185ABC))
    val CooledSensor = PillStyle(Color(0xFFCEEAD6), Color(0xFF0D652D))
    val IiTube = PillStyle(Color(0xFFFCE8B2), Color(0xFF7F4E00))

    val ModelGreen = PillStyle(Color(0xFFD9EAD3), Color(0xFF137333))
    val ModelBlue = PillStyle(Color(0xFFD2E3FC), Color(0xFF185ABC))
    val ModelTeal = PillStyle(Color(0xFFCFE8E5), Color(0xFF005B52))
    val ModelPlum = PillStyle(Color(0xFFEAD1DC), Color(0xFF741B47))

    val BuilderCrimson = PillStyle(Color(0xFF990000), Color(0xFFFFFFFF))
    val BuilderNavy = PillStyle(Color(0xFF1C4587), Color(0xFFFFFFFF))
    val BuilderTeal = PillStyle(Color(0xFF0B5345), Color(0xFFFFFFFF))
    val BuilderAmber = PillStyle(Color(0xFF9A5700), Color(0xFFFFFFFF))
    val BuilderPlum = PillStyle(Color(0xFF6A1B4D), Color(0xFFFFFFFF))
    val BuilderSlate = PillStyle(Color(0xFF37474F), Color(0xFFFFFFFF))

    val LocAssembly = PillStyle(Color(0xFFD9EAD3), Color(0xFF137333))
    val LocUeTest = PillStyle(Color(0xFFDCE4FA), Color(0xFF283593))

    val IssueTint = PillStyle(Color(0xFFFCE8E6), Color(0xFFA50E0E))
    val Neutral = PillStyle(Color(0xFFEFF1F3), Color(0xFF42474D))

    fun forStatus(status: String): PillStyle = when (status.trim().uppercase()) {
        "COMPLETED" -> Completed
        "WORK IN PROGRESS", "WIP" -> Wip
        else -> Neutral
    }

    fun forOled(spec: String): PillStyle = when (spec.trim().uppercase()) {
        "KOPIN OLED" -> KopinOled
        "XGA OLED" -> XgaOled
        "" -> Neutral
        else -> ModelBlue
    }

    fun forSensor(spec: String): PillStyle = when (spec.trim().uppercase()) {
        "ATTO" -> Atto
        "ATHENA" -> Athena
        "COOLED SENSOR" -> CooledSensor
        "II TUBE" -> IiTube
        "" -> Neutral
        else -> ModelTeal
    }

    fun forLocation(location: String): PillStyle = when (location.trim().uppercase()) {
        "ASSEMBLY" -> LocAssembly
        "UE TEST" -> LocUeTest
        else -> Neutral
    }

    fun forModel(model: String): PillStyle {
        val m = model.trim().uppercase()
        if (m.isEmpty()) return Neutral
        return listOf(ModelGreen, ModelBlue, ModelTeal, ModelPlum)[
            (m.hashCode() and 0x7FFFFFFF) % 4
        ]
    }

    fun forBuilder(builder: String): PillStyle {
        val b = builder.trim().uppercase()
        if (b.isEmpty()) return Neutral
        return listOf(
            BuilderCrimson,
            BuilderNavy,
            BuilderTeal,
            BuilderAmber,
            BuilderPlum,
            BuilderSlate
        )[(b.hashCode() and 0x7FFFFFFF) % 6]
    }
}
