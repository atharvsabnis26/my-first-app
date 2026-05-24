package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "generated_history")
data class GeneratedHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val prompt: String,
    val contentType: String,  // Email, WhatsApp Reply, Message, Caption, etc.
    val tone: String,         // Formal, Friendly, Professional, Polite, Confident, Casual, etc.
    val language: String,     // English, Hindi, Marathi, etc.
    val generatedText: String,
    val timestamp: Long = System.currentTimeMillis()
)
