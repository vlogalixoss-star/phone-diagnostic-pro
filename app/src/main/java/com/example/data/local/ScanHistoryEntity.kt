package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class ScanRecordType {
    JUNK_CLEAN,
    VIDEO_CLEAN,
    SECURITY_SCAN,
    FULL_SCAN,
    OPTIMIZE_APP
}

@Entity(tableName = "scan_history")
data class ScanHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String,
    val itemsChecked: Int,
    val itemsActed: Int,
    val bytesFreed: Long,
    val flaggedCount: Int,
    val timestamp: Long = System.currentTimeMillis()
)
