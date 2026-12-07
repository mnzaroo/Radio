package com.mnzaroo.globalradio.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface StationDao {
    @Query("SELECT * FROM stations WHERE isFavorite = 1 ORDER BY presetSlot ASC, favoritedAt ASC")
    fun favorites(): Flow<List<Station>>

    @Query("SELECT * FROM stations WHERE isFavorite = 1")
    suspend fun favoritesOnce(): List<Station>

    @Query("SELECT * FROM stations WHERE isCustom = 1 ORDER BY name COLLATE NOCASE")
    fun custom(): Flow<List<Station>>

    @Query("SELECT * FROM stations WHERE lastPlayedAt > 0 ORDER BY lastPlayedAt DESC LIMIT 50")
    fun recents(): Flow<List<Station>>

    @Query("SELECT id FROM stations WHERE isFavorite = 1")
    fun favoriteIds(): Flow<List<String>>

    @Query("SELECT * FROM stations WHERE id = :id")
    suspend fun get(id: String): Station?

    @Upsert
    suspend fun upsert(station: Station)

    @Delete
    suspend fun delete(station: Station)
}

@Database(entities = [Station::class], version = 2, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun stationDao(): StationDao
}
