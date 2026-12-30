package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "words",
    indices = [
        Index(value = ["normalizedWord"]),
        Index(value = ["partOfSpeech"]),
        Index(value = ["isBookmarked"]),
        Index(value = ["isWordOfDayCandidate"])
    ]
)
data class WordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val word: String,
    val normalizedWord: String,
    val phonetic: String,
    val partOfSpeech: String,
    val posCode: String = "",
    val senseNumber: String = "",
    val inflections: String = "",
    val definitionSo: String,
    val definitionEn: String,
    val exampleSo: String,
    val exampleEn: String,
    val synonyms: String,
    val seeAlso: String = "",
    val category: String,
    val isBookmarked: Boolean = false,
    val bookmarkedAt: Long? = null,
    val isCustom: Boolean = false,
    val isWordOfDayCandidate: Boolean = true
)

@Entity(tableName = "word_history")
data class WordHistoryEntity(
    @PrimaryKey val wordId: Long,
    val word: String,
    val partOfSpeech: String,
    val definitionPreview: String,
    val viewedAt: Long
)

@Entity(
    tableName = "search_history",
    indices = [Index(value = ["query"], unique = true)]
)
data class SearchHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val query: String,
    val searchedAt: Long
)
