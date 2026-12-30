package com.example.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ProductionDao {
    @Query("SELECT * FROM production_records ORDER BY slNo ASC, id ASC")
    fun observeAllRecords(): Flow<List<ProductionRecord>>

    @Query("SELECT COALESCE(MAX(slNo), 0) FROM production_records")
    suspend fun getMaxSlNo(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecord(record: ProductionRecord): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecords(records: List<ProductionRecord>)

    @Update
    suspend fun updateRecord(record: ProductionRecord)

    @Delete
    suspend fun deleteRecord(record: ProductionRecord)

    @Query("DELETE FROM production_records WHERE id = :id")
    suspend fun deleteRecordById(id: Long)

    @Query("DELETE FROM production_records")
    suspend fun deleteAll()
}
