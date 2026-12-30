package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "production_records")
data class ProductionRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val slNo: Int = 1,
    val date: String = "",
    val workOrder: String = "",
    val modelName: String = "",
    val qty: Int = 1,
    val boardNumbers: String = "",
    val tuveNumbers: String = "",
    val unitSlNo: String = "",
    val workAuthNo: String = "",
    val tenderNo: String = "",
    val cfgRecording: Boolean = false,
    val cfgNonRecording: Boolean = false,
    val cfgLaser: Boolean = false,
    val cfgLrf: Boolean = false,
    val cfg12PinLemo: Boolean = false,
    val cfg16PinLemo: Boolean = false,
    val oledSpec: String = "",
    val sensorSpec: String = "",
    val otherSpec: String = "",
    val buildIssues: String = "",
    val status: String = ProductionOptions.STATUS_WIP,
    val builtBy: String = "",
    val location: String = ProductionOptions.LOC_ASSEMBLY,
    val remarks: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun tuveList(): List<String> =
        tuveNumbers.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()

    fun boardList(): List<String> =
        boardNumbers.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()

    fun activeConfigLabels(): List<String> = buildList {
        if (cfgRecording) add("Recording")
        if (cfgNonRecording) add("Non Recording")
        if (cfgLaser) add("Laser")
        if (cfgLrf) add("LRF")
        if (cfg12PinLemo) add("12 Pin LEMO")
        if (cfg16PinLemo) add("16 Pin LEMO")
    }
}

object ProductionOptions {
    const val STATUS_COMPLETED = "COMPLETED"
    const val STATUS_WIP = "WORK IN PROGRESS"

    const val OLED_KOPIN = "KOPIN OLED"
    const val OLED_XGA = "XGA OLED"

    const val SENSOR_ATTO = "ATTO"
    const val SENSOR_ATHENA = "Athena"
    const val SENSOR_COOLED = "Cooled Sensor"
    const val SENSOR_II_TUBE = "II Tube"

    const val LOC_ASSEMBLY = "Assembly"
    const val LOC_UE_TEST = "UE test"

    val statuses = listOf(STATUS_COMPLETED, STATUS_WIP)
    val oledSpecs = listOf(OLED_KOPIN, OLED_XGA)
    val sensorSpecs = listOf(SENSOR_ATTO, SENSOR_ATHENA, SENSOR_COOLED, SENSOR_II_TUBE)
    val locations = listOf(LOC_ASSEMBLY, LOC_UE_TEST)
    val modelPresets: List<String> = emptyList()
    val builderPresets: List<String> = emptyList()

    val sheetHeaders = listOf(
        "SL NO",
        "Date",
        "Work Order",
        "Model Name",
        "Qty",
        "BOARD NO",
        "TUVE SL NO",
        "Unit SL no",
        "Work Authorization No",
        "Tender No.",
        "Unit Configuration",
        "OLED Specification",
        "Sensor Specification",
        "Other specification",
        "Build Issues",
        "Status",
        "Unit Build by",
        "Unit Location",
        "Remarks"
    )

    fun referenceSeedRecord(): ProductionRecord = ProductionRecord(
        slNo = 1,
        date = "18/06/2026",
        workOrder = "TD06",
        modelName = "",
        qty = 10,
        boardNumbers = "",
        tuveNumbers = listOf(
            "TUV-9027274",
            "TUV-9027235",
            "TUV-9027261",
            "TUV-9027273",
            "TUV-9027250",
            "TUV-9027230"
        ).joinToString("\n"),
        unitSlNo = "139511-139520",
        workAuthNo = "",
        tenderNo = "",
        cfgRecording = false,
        cfgNonRecording = false,
        cfgLaser = false,
        cfgLrf = false,
        cfg12PinLemo = false,
        cfg16PinLemo = true,
        oledSpec = OLED_KOPIN,
        sensorSpec = SENSOR_ATTO,
        otherSpec = "",
        buildIssues = "",
        status = STATUS_COMPLETED,
        builtBy = "",
        location = LOC_ASSEMBLY,
        remarks = "handed to store"
    )
}
