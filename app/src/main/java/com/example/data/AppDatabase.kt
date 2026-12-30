package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [ProductionRecord::class],
    version = 7,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun productionDao(): ProductionDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "UPDATE production_records SET modelName = '' WHERE UPPER(TRIM(modelName)) IN ('ARJUN-MR', 'ARJUN-LR', 'TITAN-MR', 'VIKRAM-TI')"
                )
                db.execSQL(
                    "UPDATE production_records SET builtBy = '' WHERE UPPER(TRIM(builtBy)) IN ('SATISH', 'RAJESH', 'ANIL', 'VIKAS', 'MANOJ')"
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS production_records_new (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        slNo INTEGER NOT NULL,
                        date TEXT NOT NULL,
                        workOrder TEXT NOT NULL,
                        modelName TEXT NOT NULL,
                        qty INTEGER NOT NULL,
                        boardNumbers TEXT NOT NULL,
                        tuveNumbers TEXT NOT NULL,
                        unitSlNo TEXT NOT NULL,
                        cfgRecording INTEGER NOT NULL,
                        cfgLaser INTEGER NOT NULL,
                        cfgLrf INTEGER NOT NULL,
                        cfg12PinLemo INTEGER NOT NULL,
                        cfg16PinLemo INTEGER NOT NULL,
                        oledSpec TEXT NOT NULL,
                        sensorSpec TEXT NOT NULL,
                        otherSpec TEXT NOT NULL,
                        buildIssues TEXT NOT NULL,
                        status TEXT NOT NULL,
                        builtBy TEXT NOT NULL,
                        location TEXT NOT NULL,
                        remarks TEXT NOT NULL,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO production_records_new (
                        id, slNo, date, workOrder, modelName, qty, boardNumbers, tuveNumbers,
                        unitSlNo, cfgRecording, cfgLaser, cfgLrf, cfg12PinLemo, cfg16PinLemo,
                        oledSpec, sensorSpec, otherSpec, buildIssues, status, builtBy,
                        location, remarks, createdAt, updatedAt
                    )
                    SELECT
                        id, slNo, date, workOrder, modelName, qty, boardNumbers, tuveNumbers,
                        unitSlNo, cfgRecording, cfgLaser, cfgLrf, cfg12PinLemo, cfg16PinLemo,
                        oledSpec, sensorSpec, otherSpec, buildIssues, status, builtBy,
                        CASE
                            WHEN UPPER(TRIM(location)) IN ('UR', 'TEST', 'SUBMISSION') THEN ''
                            ELSE location
                        END,
                        remarks, createdAt, updatedAt
                    FROM production_records
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE production_records")
                db.execSQL("ALTER TABLE production_records_new RENAME TO production_records")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "UPDATE production_records SET builtBy = '' WHERE UPPER(TRIM(builtBy)) = 'KUMAR'"
                )
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE production_records ADD COLUMN cfgNonRecording INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "UPDATE production_records SET status = 'WORK IN PROGRESS' WHERE UPPER(TRIM(status)) = 'WAITING' OR TRIM(status) = ''"
                )
            }
        }

        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE production_records ADD COLUMN workAuthNo TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE production_records ADD COLUMN tenderNo TEXT NOT NULL DEFAULT ''"
                )
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return instance ?: synchronized(this) {
                instance ?: buildDatabase(context.applicationContext).also { instance = it }
            }
        }

        private fun buildDatabase(context: Context): AppDatabase {
            return Room.databaseBuilder(
                context,
                AppDatabase::class.java,
                "linesheet_production.db"
            )
                .addMigrations(
                    MIGRATION_1_2,
                    MIGRATION_2_3,
                    MIGRATION_3_4,
                    MIGRATION_4_5,
                    MIGRATION_5_6,
                    MIGRATION_6_7
                )
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        CoroutineScope(Dispatchers.IO).launch {
                            instance?.productionDao()?.insertRecord(
                                ProductionOptions.referenceSeedRecord()
                            )
                        }
                    }
                })
                .build()
        }
    }
}
