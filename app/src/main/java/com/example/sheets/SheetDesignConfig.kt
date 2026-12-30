package com.example.sheets

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.SheetPeachHeader
import com.example.ui.theme.SheetPeachHeaderDark
import com.example.ui.theme.SheetPeachHeaderText
import com.example.ui.theme.SheetPeachHeaderTextDark

enum class SheetDesignPreset(
    val title: String,
    val subtitle: String,
    val badge: String
) {
    STANDARD_20(
        title = "Standard",
        subtitle = "Ref design · Work Auth & Tender · 5 config rows",
        badge = "20 Col"
    ),
    EXTENDED_20(
        title = "Extended",
        subtitle = "Work Auth & Tender · Full 6 config rows",
        badge = "20 Col"
    ),
    COMPACT_18(
        title = "Compact",
        subtitle = "Classic layout · No Work Auth/Tender · 6 rows",
        badge = "18 Col"
    ),
    CUSTOM(
        title = "Custom",
        subtitle = "Edit colors, columns, layout & row height",
        badge = "Editable"
    );

    companion object {
        fun fromName(name: String?): SheetDesignPreset =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: STANDARD_20
    }
}

enum class SheetHeaderPalette(
    val label: String,
    val lightBg: Color,
    val lightFg: Color,
    val darkBg: Color,
    val darkFg: Color,
    val bgHex: String,
    val fgHex: String
) {
    PEACH(
        label = "Peach",
        lightBg = SheetPeachHeader,
        lightFg = SheetPeachHeaderText,
        darkBg = SheetPeachHeaderDark,
        darkFg = SheetPeachHeaderTextDark,
        bgHex = "#FCE5CD",
        fgHex = "#1F2328"
    ),
    EMERALD(
        label = "Emerald",
        lightBg = Color(0xFFD9EAD3),
        lightFg = Color(0xFF0A3818),
        darkBg = Color(0xFF1F4028),
        darkFg = Color(0xFFD9EAD3),
        bgHex = "#D9EAD3",
        fgHex = "#0A3818"
    ),
    BLUE(
        label = "Blue",
        lightBg = Color(0xFFD2E3FC),
        lightFg = Color(0xFF0D3A73),
        darkBg = Color(0xFF1E375A),
        darkFg = Color(0xFFD2E3FC),
        bgHex = "#D2E3FC",
        fgHex = "#0D3A73"
    ),
    SLATE(
        label = "Slate",
        lightBg = Color(0xFFE8EAED),
        lightFg = Color(0xFF1F2328),
        darkBg = Color(0xFF323840),
        darkFg = Color(0xFFE8EAED),
        bgHex = "#E8EAED",
        fgHex = "#1F2328"
    );

    companion object {
        fun fromName(name: String?): SheetHeaderPalette =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: PEACH
    }
}

enum class SheetRowDensity(
    val label: String,
    val sheetRowHeightPx: Int,
    val appSubRowHeightDp: Int
) {
    COMPACT("Compact", 24, 29),
    NORMAL("Normal", 28, 33),
    TALL("Tall", 34, 38);

    companion object {
        fun fromName(name: String?): SheetRowDensity =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: NORMAL
    }
}

@Immutable
data class SheetDesignConfig(
    val preset: SheetDesignPreset = SheetDesignPreset.STANDARD_20,
    val headerPalette: SheetHeaderPalette = SheetHeaderPalette.PEACH,
    val includeWorkAuth: Boolean = true,
    val includeTender: Boolean = true,
    val includeNonRecording: Boolean = false,
    val useColoredPills: Boolean = true,
    val useMergedBlocks: Boolean = true,
    val useDropdowns: Boolean = true,
    val freezeHeaderAndSlNo: Boolean = true,
    val rowDensity: SheetRowDensity = SheetRowDensity.NORMAL
) {
    fun resolved(): ResolvedSheetDesign = when (preset) {
        SheetDesignPreset.STANDARD_20 -> ResolvedSheetDesign(
            preset = preset,
            headerPalette = SheetHeaderPalette.PEACH,
            includeWorkAuth = true,
            includeTender = true,
            includeNonRecording = false,
            useColoredPills = true,
            useMergedBlocks = true,
            useDropdowns = true,
            freezeHeaderAndSlNo = true,
            rowDensity = SheetRowDensity.NORMAL
        )

        SheetDesignPreset.EXTENDED_20 -> ResolvedSheetDesign(
            preset = preset,
            headerPalette = SheetHeaderPalette.PEACH,
            includeWorkAuth = true,
            includeTender = true,
            includeNonRecording = true,
            useColoredPills = true,
            useMergedBlocks = true,
            useDropdowns = true,
            freezeHeaderAndSlNo = true,
            rowDensity = SheetRowDensity.NORMAL
        )

        SheetDesignPreset.COMPACT_18 -> ResolvedSheetDesign(
            preset = preset,
            headerPalette = SheetHeaderPalette.PEACH,
            includeWorkAuth = false,
            includeTender = false,
            includeNonRecording = true,
            useColoredPills = true,
            useMergedBlocks = true,
            useDropdowns = true,
            freezeHeaderAndSlNo = true,
            rowDensity = SheetRowDensity.NORMAL
        )

        SheetDesignPreset.CUSTOM -> ResolvedSheetDesign(
            preset = preset,
            headerPalette = headerPalette,
            includeWorkAuth = includeWorkAuth,
            includeTender = includeTender,
            includeNonRecording = includeNonRecording,
            useColoredPills = useColoredPills,
            useMergedBlocks = useMergedBlocks,
            useDropdowns = useDropdowns,
            freezeHeaderAndSlNo = freezeHeaderAndSlNo,
            rowDensity = rowDensity
        )
    }

    fun withPreset(newPreset: SheetDesignPreset): SheetDesignConfig = when (newPreset) {
        SheetDesignPreset.CUSTOM -> copy(preset = SheetDesignPreset.CUSTOM)
        else -> {
            val base = SheetDesignConfig(preset = newPreset).resolved()
            copy(
                preset = newPreset,
                headerPalette = base.headerPalette,
                includeWorkAuth = base.includeWorkAuth,
                includeTender = base.includeTender,
                includeNonRecording = base.includeNonRecording,
                useColoredPills = base.useColoredPills,
                useMergedBlocks = base.useMergedBlocks,
                useDropdowns = base.useDropdowns,
                freezeHeaderAndSlNo = base.freezeHeaderAndSlNo,
                rowDensity = base.rowDensity
            )
        }
    }
}

@Immutable
data class ResolvedSheetDesign(
    val preset: SheetDesignPreset,
    val headerPalette: SheetHeaderPalette,
    val includeWorkAuth: Boolean,
    val includeTender: Boolean,
    val includeNonRecording: Boolean,
    val useColoredPills: Boolean,
    val useMergedBlocks: Boolean,
    val useDropdowns: Boolean,
    val freezeHeaderAndSlNo: Boolean,
    val rowDensity: SheetRowDensity
) {
    val configItems: List<Pair<String, String>> = buildList {
        add("Recording" to "cfgRecording")
        if (includeNonRecording) add("Non Recording" to "cfgNonRecording")
        add("Laser" to "cfgLaser")
        add("LRF" to "cfgLrf")
        add("12 Pin LEMO" to "cfg12PinLemo")
        add("16 Pin LEMO" to "cfg16PinLemo")
    }

    val configRowCount: Int get() = configItems.size

    val columnCount: Int
        get() = 18 + (if (includeWorkAuth) 1 else 0) + (if (includeTender) 1 else 0)

    fun summaryLabel(): String = buildString {
        append("$columnCount cols • $configRowCount cfg rows • ")
        append(if (useMergedBlocks) "Merged" else "Flat")
        if (useColoredPills) append(" • Pills")
    }
}
