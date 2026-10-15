package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * A generated app. This is the ONLY thing NetMagnet stores: the generator is
 * an APK factory, not a web-app manager. The generated APK carries its own
 * wrapper (favorites, accounts, scripts, CSS) inside itself.
 */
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

@Entity(tableName = "app_settings")
data class AppSettingEntity(
    @PrimaryKey
    val key: String,
    val value: String
)