package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "web_apps")
data class WebAppEntity(
    @PrimaryKey
    val id: String,
    val name: String,
    val url: String,
    val iconPath: String? = null,
    val iconVectorName: String = "Public",
    val iconColorHex: String = "#80D8FF",
    val isCustomFileIcon: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val desktopMode: Boolean = false,
    val adblockEnabled: Boolean = true,
    val cookieFooterBlockEnabled: Boolean = true,
    val backgroundPlaybackEnabled: Boolean = false,
    val jsEnabled: Boolean = true,
    val themeMode: String = "SYSTEM", // SYSTEM, LIGHT, DARK
    val apkPath: String? = null // absolute path of the generated APK in internal storage
)

@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey
    val id: String,
    val webAppId: String,
    val name: String,
    val iconName: String = "Person",
    val colorHex: String = "#80D8FF",
    val isDefault: Boolean = false
)

@Entity(tableName = "bookmarks")
data class BookmarkEntity(
    @PrimaryKey
    val id: String,
    val accountId: String,
    val webAppId: String,
    val title: String,
    val url: String,
    val iconName: String = "Bookmark",
    val colorHex: String = "#80D8FF",
    val orderIndex: Int = 0
)

@Entity(tableName = "userscripts")
data class UserscriptEntity(
    @PrimaryKey
    val id: String,
    val webAppId: String,
    val name: String,
    val code: String,
    val isEnabled: Boolean = true
)

@Entity(tableName = "custom_css")
data class CustomCssEntity(
    @PrimaryKey
    val id: String,
    val webAppId: String,
    val name: String,
    val cssCode: String,
    val isEnabled: Boolean = true
)

@Entity(tableName = "app_settings")
data class AppSettingEntity(
    @PrimaryKey
    val key: String,
    val value: String
)
