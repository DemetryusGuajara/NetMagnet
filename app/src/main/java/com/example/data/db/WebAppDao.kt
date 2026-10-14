package com.example.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.AccountEntity
import com.example.data.model.AppSettingEntity
import com.example.data.model.BookmarkEntity
import com.example.data.model.CustomCssEntity
import com.example.data.model.UserscriptEntity
import com.example.data.model.WebAppEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface WebAppDao {

    // WebApps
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

    // Accounts
    @Query("SELECT * FROM accounts WHERE webAppId = :webAppId ORDER BY isDefault DESC, name ASC")
    fun getAccountsForWebApp(webAppId: String): Flow<List<AccountEntity>>

    @Query("SELECT * FROM accounts WHERE id = :id LIMIT 1")
    suspend fun getAccountById(id: String): AccountEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAccount(account: AccountEntity)

    @Update
    suspend fun updateAccount(account: AccountEntity)

    @Delete
    suspend fun deleteAccount(account: AccountEntity)

    @Query("DELETE FROM accounts WHERE webAppId = :webAppId")
    suspend fun deleteAccountsForWebApp(webAppId: String)

    // Bookmarks
    @Query("SELECT * FROM bookmarks WHERE accountId = :accountId ORDER BY orderIndex ASC")
    fun getBookmarksForAccount(accountId: String): Flow<List<BookmarkEntity>>

    @Query("SELECT * FROM bookmarks WHERE webAppId = :webAppId")
    suspend fun getAllBookmarksForWebApp(webAppId: String): List<BookmarkEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBookmark(bookmark: BookmarkEntity)

    @Update
    suspend fun updateBookmark(bookmark: BookmarkEntity)

    @Delete
    suspend fun deleteBookmark(bookmark: BookmarkEntity)

    @Query("DELETE FROM bookmarks WHERE accountId = :accountId")
    suspend fun deleteBookmarksForAccount(accountId: String)

    // Userscripts
    @Query("SELECT * FROM userscripts WHERE webAppId = :webAppId ORDER BY name ASC")
    fun getUserscriptsForWebApp(webAppId: String): Flow<List<UserscriptEntity>>

    @Query("SELECT * FROM userscripts WHERE webAppId = :webAppId AND isEnabled = 1")
    suspend fun getEnabledUserscripts(webAppId: String): List<UserscriptEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUserscript(script: UserscriptEntity)

    @Update
    suspend fun updateUserscript(script: UserscriptEntity)

    @Delete
    suspend fun deleteUserscript(script: UserscriptEntity)

    // Custom CSS
    @Query("SELECT * FROM custom_css WHERE webAppId = :webAppId ORDER BY name ASC")
    fun getCustomCssForWebApp(webAppId: String): Flow<List<CustomCssEntity>>

    @Query("SELECT * FROM custom_css WHERE webAppId = :webAppId AND isEnabled = 1")
    suspend fun getEnabledCustomCss(webAppId: String): List<CustomCssEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomCss(css: CustomCssEntity)

    @Update
    suspend fun updateCustomCss(css: CustomCssEntity)

    @Delete
    suspend fun deleteCustomCss(css: CustomCssEntity)

    @Query("DELETE FROM bookmarks WHERE webAppId = :webAppId")
    suspend fun deleteBookmarksForWebApp(webAppId: String)

    @Query("DELETE FROM userscripts WHERE webAppId = :webAppId")
    suspend fun deleteScriptsForWebApp(webAppId: String)

    @Query("DELETE FROM custom_css WHERE webAppId = :webAppId")
    suspend fun deleteCssForWebApp(webAppId: String)

    // App Settings
    @Query("SELECT value FROM app_settings WHERE `key` = :key LIMIT 1")
    suspend fun getSetting(key: String): String?

    @Query("SELECT * FROM app_settings")
    suspend fun getAllSettings(): List<AppSettingEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun setSetting(setting: AppSettingEntity)
}
