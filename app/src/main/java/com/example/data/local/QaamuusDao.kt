package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface QaamuusDao {

    @Query("SELECT COUNT(*) FROM words")
    fun observeWordCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM words")
    suspend fun getWordCountOnce(): Int

    @Query(
        """
        SELECT COUNT(*) FROM words
        WHERE (:partOfSpeech IS NULL OR partOfSpeech = :partOfSpeech)
        AND (
            :letterPrefix IS NULL
            OR (
                normalizedWord LIKE :letterPrefix || '%'
                AND (:excludePrefix IS NULL OR normalizedWord NOT LIKE :excludePrefix || '%')
            )
        )
        """
    )
    fun countBrowseWords(
        partOfSpeech: String?,
        letterPrefix: String?,
        excludePrefix: String?
    ): Flow<Int>

    @Query(
        """
        SELECT * FROM words
        WHERE (:partOfSpeech IS NULL OR partOfSpeech = :partOfSpeech)
        AND (
            :letterPrefix IS NULL
            OR (
                normalizedWord LIKE :letterPrefix || '%'
                AND (:excludePrefix IS NULL OR normalizedWord NOT LIKE :excludePrefix || '%')
            )
        )
        ORDER BY
            CASE
                WHEN normalizedWord LIKE 'b%' THEN 1
                WHEN normalizedWord LIKE 't%' THEN 2
                WHEN normalizedWord LIKE 'j%' THEN 3
                WHEN normalizedWord LIKE 'x%' THEN 4
                WHEN normalizedWord LIKE 'kh%' THEN 5
                WHEN normalizedWord LIKE 'd%' AND normalizedWord NOT LIKE 'dh%' THEN 6
                WHEN normalizedWord LIKE 'r%' THEN 7
                WHEN normalizedWord LIKE 's%' AND normalizedWord NOT LIKE 'sh%' THEN 8
                WHEN normalizedWord LIKE 'sh%' THEN 9
                WHEN normalizedWord LIKE 'dh%' THEN 10
                WHEN normalizedWord LIKE 'c%' THEN 11
                WHEN normalizedWord LIKE 'g%' THEN 12
                WHEN normalizedWord LIKE 'f%' THEN 13
                WHEN normalizedWord LIKE 'q%' THEN 14
                WHEN normalizedWord LIKE 'k%' AND normalizedWord NOT LIKE 'kh%' THEN 15
                WHEN normalizedWord LIKE 'l%' THEN 16
                WHEN normalizedWord LIKE 'm%' THEN 17
                WHEN normalizedWord LIKE 'n%' THEN 18
                WHEN normalizedWord LIKE 'w%' THEN 19
                WHEN normalizedWord LIKE 'h%' THEN 20
                WHEN normalizedWord LIKE 'y%' THEN 21
                WHEN normalizedWord LIKE 'a%' THEN 22
                WHEN normalizedWord LIKE 'e%' THEN 23
                WHEN normalizedWord LIKE 'i%' THEN 24
                WHEN normalizedWord LIKE 'o%' THEN 25
                WHEN normalizedWord LIKE 'u%' THEN 26
                ELSE 99
            END ASC,
            normalizedWord ASC,
            senseNumber ASC
        LIMIT :limit
        """
    )
    fun browseWords(
        partOfSpeech: String?,
        letterPrefix: String?,
        excludePrefix: String?,
        limit: Int
    ): Flow<List<WordEntity>>

    @Query(
        """
        SELECT COUNT(*) FROM words
        WHERE (:partOfSpeech IS NULL OR partOfSpeech = :partOfSpeech)
        AND (
            normalizedWord = :primary
            OR normalizedWord = :stem1
            OR normalizedWord = :stem2
            OR normalizedWord LIKE :primary || '%'
            OR normalizedWord LIKE :stem1 || '%'
            OR normalizedWord LIKE :stem2 || '%'
            OR REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(normalizedWord, 'aa', 'a'), 'ee', 'e'), 'ii', 'i'), 'oo', 'o'), 'uu', 'u'), '''', ''), '-', ''), ' ', '') LIKE :collapsed || '%'
            OR word LIKE '%' || :primary || '%'
            OR definitionSo LIKE '%' || :primary || '%'
            OR synonyms LIKE '%' || :primary || '%'
        )
        """
    )
    fun countSearchForgiving(
        primary: String,
        stem1: String,
        stem2: String,
        collapsed: String,
        partOfSpeech: String?
    ): Flow<Int>

    @Query(
        """
        SELECT * FROM words
        WHERE (:partOfSpeech IS NULL OR partOfSpeech = :partOfSpeech)
        AND (
            normalizedWord = :primary
            OR normalizedWord = :stem1
            OR normalizedWord = :stem2
            OR normalizedWord LIKE :primary || '%'
            OR normalizedWord LIKE :stem1 || '%'
            OR normalizedWord LIKE :stem2 || '%'
            OR REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(normalizedWord, 'aa', 'a'), 'ee', 'e'), 'ii', 'i'), 'oo', 'o'), 'uu', 'u'), '''', ''), '-', ''), ' ', '') LIKE :collapsed || '%'
            OR word LIKE '%' || :primary || '%'
            OR definitionSo LIKE '%' || :primary || '%'
            OR synonyms LIKE '%' || :primary || '%'
        )
        ORDER BY
            CASE
                WHEN normalizedWord = :primary THEN 0
                WHEN normalizedWord = :stem1 THEN 1
                WHEN normalizedWord = :stem2 THEN 2
                WHEN normalizedWord LIKE :primary || '%' THEN 3
                WHEN normalizedWord LIKE :stem1 || '%' THEN 4
                WHEN REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(normalizedWord, 'aa', 'a'), 'ee', 'e'), 'ii', 'i'), 'oo', 'o'), 'uu', 'u'), '''', ''), '-', ''), ' ', '') = :collapsed THEN 5
                WHEN synonyms LIKE '%' || :primary || '%' THEN 6
                ELSE 7
            END,
            normalizedWord ASC,
            senseNumber ASC
        LIMIT :limit
        """
    )
    fun searchForgiving(
        primary: String,
        stem1: String,
        stem2: String,
        collapsed: String,
        partOfSpeech: String?,
        limit: Int
    ): Flow<List<WordEntity>>

    @Query(
        """
        SELECT * FROM words
        WHERE REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(normalizedWord, 'aa', 'a'), 'ee', 'e'), 'ii', 'i'), 'oo', 'o'), 'uu', 'u'), '''', ''), '-', ''), ' ', '') = :collapsed
        ORDER BY senseNumber ASC
        LIMIT 1
        """
    )
    suspend fun getWordByCollapsedExact(collapsed: String): WordEntity?

    @Query("SELECT * FROM words WHERE id = :wordId")
    fun observeWordById(wordId: Long): Flow<WordEntity?>

    @Query("SELECT * FROM words WHERE id = :wordId")
    suspend fun getWordById(wordId: Long): WordEntity?

    @Query("SELECT * FROM words WHERE normalizedWord = :normalized ORDER BY senseNumber ASC LIMIT 1")
    suspend fun getWordByNormalized(normalized: String): WordEntity?

    @Query("SELECT * FROM words WHERE isBookmarked = 1 ORDER BY bookmarkedAt DESC, word COLLATE NOCASE ASC")
    fun observeBookmarks(): Flow<List<WordEntity>>

    @Query("SELECT * FROM words WHERE isBookmarked = 1 ORDER BY bookmarkedAt DESC, word COLLATE NOCASE ASC")
    suspend fun getBookmarksOnce(): List<WordEntity>

    @Query("UPDATE words SET isBookmarked = :bookmarked, bookmarkedAt = :bookmarkedAt WHERE id = :wordId")
    suspend fun setBookmark(wordId: Long, bookmarked: Boolean, bookmarkedAt: Long?)

    @Query("SELECT COUNT(*) FROM words WHERE isWordOfDayCandidate = 1")
    suspend fun getWordOfDayCandidateCount(): Int

    @Query("SELECT * FROM words WHERE isWordOfDayCandidate = 1 ORDER BY id ASC LIMIT 1 OFFSET :offset")
    suspend fun getWordOfDayCandidateAt(offset: Int): WordEntity?

    @Query("SELECT * FROM words WHERE isWordOfDayCandidate = 1 ORDER BY id ASC LIMIT :limit OFFSET :offset")
    suspend fun getQuizCandidatesWindow(offset: Int, limit: Int): List<WordEntity>

    @Query(
        """
        SELECT COUNT(*) FROM words
        WHERE LENGTH(normalizedWord) = 5
        AND normalizedWord NOT GLOB '*[^a-z]*'
        AND isWordOfDayCandidate = 1
        """
    )
    suspend fun countFiveLetterCandidates(): Int

    @Query(
        """
        SELECT * FROM words
        WHERE LENGTH(normalizedWord) = 5
        AND normalizedWord NOT GLOB '*[^a-z]*'
        AND isWordOfDayCandidate = 1
        ORDER BY id ASC
        LIMIT 1 OFFSET :offset
        """
    )
    suspend fun getFiveLetterCandidateAt(offset: Int): WordEntity?

    @Query("SELECT COUNT(*) FROM words WHERE normalizedWord = :normalized")
    suspend fun countExactNormalizedWord(normalized: String): Int

    @Query("SELECT * FROM words ORDER BY id ASC LIMIT 1 OFFSET :offset")
    suspend fun getWordAt(offset: Int): WordEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWordsBatch(words: List<WordEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWord(word: WordEntity): Long

    @Query("DELETE FROM words WHERE isCustom = 0")
    suspend fun clearBundledWords()

    @Query("SELECT * FROM word_history ORDER BY viewedAt DESC LIMIT 100")
    fun observeWordHistory(): Flow<List<WordHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWordHistory(entry: WordHistoryEntity)

    @Query("DELETE FROM word_history WHERE wordId = :wordId")
    suspend fun deleteWordHistory(wordId: Long)

    @Query("DELETE FROM word_history")
    suspend fun clearWordHistory()

    @Query("SELECT * FROM search_history ORDER BY searchedAt DESC LIMIT 40")
    fun observeSearchHistory(): Flow<List<SearchHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSearchHistory(entry: SearchHistoryEntity)

    @Query("DELETE FROM search_history WHERE id = :id")
    suspend fun deleteSearchHistory(id: Long)

    @Query("DELETE FROM search_history")
    suspend fun clearSearchHistory()
}
