package app.froud.apkinject.data.history

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "history")
data class HistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val label: String,
    val source: String,
    val timestamp: Long,
    val durationMs: Long,
    val findings: Int,
    val crashed: Boolean,
    val reportPath: String,
    val rebuiltPath: String?,
)

data class HistoryItem(
    val id: Long,
    val packageName: String,
    val label: String,
    val source: String,
    val timestamp: Long,
    val durationMs: Long,
    val findings: Int,
    val crashed: Boolean,
    val reportPath: String,
    val rebuiltPath: String?,
)
