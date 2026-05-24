package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DraftDao {
    @Query("SELECT * FROM drafts ORDER BY timestamp DESC")
    fun getAllDrafts(): Flow<List<DraftEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDraft(draft: DraftEntity)

    @Query("DELETE FROM drafts WHERE id = :id")
    suspend fun deleteDraftById(id: Long)

    @Query("DELETE FROM drafts")
    suspend fun deleteAllDrafts()

    // --- Generated History Queries ---
    @Query("SELECT * FROM generated_history ORDER BY timestamp DESC")
    fun getAllHistory(): Flow<List<GeneratedHistoryEntity>>

    @Query("SELECT * FROM generated_history WHERE contentType = :contentType ORDER BY timestamp DESC LIMIT 6")
    suspend fun getRecentHistoryByFormat(contentType: String): List<GeneratedHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistory(history: GeneratedHistoryEntity)

    @Query("DELETE FROM generated_history WHERE id = :id")
    suspend fun deleteHistoryById(id: Long)

    @Query("DELETE FROM generated_history")
    suspend fun deleteAllHistory()
}
