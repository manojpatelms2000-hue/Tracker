package com.example.data

import kotlinx.coroutines.flow.Flow

class ProductionRepository(private val dao: ProductionDao) {
    val allRecords: Flow<List<ProductionRecord>> = dao.observeAllRecords()

    suspend fun getNextSlNo(): Int = dao.getMaxSlNo() + 1

    suspend fun insert(record: ProductionRecord): Long {
        val now = System.currentTimeMillis()
        val slNo = if (record.slNo <= 0) dao.getMaxSlNo() + 1 else record.slNo
        return dao.insertRecord(
            record.copy(
                id = 0L,
                slNo = slNo,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun update(record: ProductionRecord) {
        dao.updateRecord(record.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun duplicate(record: ProductionRecord): Long {
        val nextSl = dao.getMaxSlNo() + 1
        val now = System.currentTimeMillis()
        return dao.insertRecord(
            record.copy(
                id = 0L,
                slNo = nextSl,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun delete(record: ProductionRecord) {
        dao.deleteRecord(record)
    }

    suspend fun deleteById(id: Long) {
        dao.deleteRecordById(id)
    }

    suspend fun importAll(records: List<ProductionRecord>, replaceExisting: Boolean) {
        if (replaceExisting) {
            dao.deleteAll()
        }
        val startSl = if (replaceExisting) 1 else dao.getMaxSlNo() + 1
        val now = System.currentTimeMillis()
        val normalized = records.mapIndexed { index, record ->
            record.copy(
                id = 0L,
                slNo = if (replaceExisting && record.slNo > 0) record.slNo else startSl + index,
                createdAt = now,
                updatedAt = now
            )
        }
        if (normalized.isNotEmpty()) {
            dao.insertRecords(normalized)
        }
    }
}
