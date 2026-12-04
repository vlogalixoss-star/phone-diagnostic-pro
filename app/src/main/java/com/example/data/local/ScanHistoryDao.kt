package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ScanHistoryDao {
    @Query("SELECT * FROM scan_history ORDER BY timestamp DESC LIMIT 50")
    fun getAllHistory(): Flow<List<ScanHistoryEntity>>

    @Query("SELECT * FROM scan_history WHERE type IN ('JUNK_CLEAN', 'VIDEO_CLEAN') ORDER BY timestamp DESC LIMIT 1")
    fun getLastCleanup(): Flow<ScanHistoryEntity?>

    @Query("SELECT * FROM scan_history WHERE type = 'SECURITY_SCAN' ORDER BY timestamp DESC LIMIT 1")
    fun getLastSecurityScan(): Flow<ScanHistoryEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(record: ScanHistoryEntity)

    @Query("DELETE FROM scan_history")
    suspend fun clearAll()
}
