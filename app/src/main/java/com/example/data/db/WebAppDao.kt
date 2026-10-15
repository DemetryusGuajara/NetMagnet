package com.example.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.AppSettingEntity
import com.example.data.model.WebAppEntity
import kotlinx.coroutines.flow.Flow

/** Only the generated-APK registry and app settings live here. */
@Dao
interface WebAppDao {

    @Query("SELECT * FROM web_apps ORDER BY createdAt DESC")
    fun getAllWebApps(): Flow<List<WebAppEntity>>

    @Query("SELECT * FROM web_apps WHERE id = :id LIMIT 1")
    suspend fun getWebAppById(id: String): WebAppEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWebApp(app: WebAppEntity)

    @Update
    suspend fun updateWebApp(app: WebAppEntity)

    @Delete
    suspend fun deleteWebApp(app: WebAppEntity)

    // App settings (e.g. language choice)
    @Query("SELECT value FROM app_settings WHERE `key` = :key LIMIT 1")
    suspend fun getSetting(key: String): String?

    @Query("SELECT * FROM app_settings")
    suspend fun getAllSettings(): List<AppSettingEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun setSetting(setting: AppSettingEntity)
}