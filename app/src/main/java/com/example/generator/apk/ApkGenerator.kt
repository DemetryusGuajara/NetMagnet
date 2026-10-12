package com.example.generator.apk

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.content.FileProvider
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.example.data.model.WebAppEntity
import com.example.wrapper.WrapperActivity
import java.io.ByteArrayOutputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object ApkGenerator {

    private const val TAG = "ApkGenerator"

    /**
     * Creates a native Home Screen shortcut for the WebApp with the custom icon and title.
     * When clicked, opens the WebApp in a dedicated document task in Android Recents.
     */
    fun pinShortcutToHomeScreen(context: Context, app: WebAppEntity, iconBitmap: Bitmap): Boolean {
        if (!ShortcutManagerCompat.isRequestPinShortcutSupported(context)) {
            return false
        }

        val launchIntent = Intent(context, WrapperActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            data = Uri.parse("netmagnet://webapp/${app.id}")
            putExtra(WrapperActivity.EXTRA_APP_ID, app.id)
            addFlags(Intent.FLAG_ACTIVITY_NEW_DOCUMENT or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
        }

        val shortcutInfo = ShortcutInfoCompat.Builder(context, "shortcut_${app.id}")
            .setShortLabel(app.name)
            .setLongLabel(app.name)
            .setIcon(IconCompat.createWithBitmap(iconBitmap))
            .setIntent(launchIntent)
            .build()

        return ShortcutManagerCompat.requestPinShortcut(context, shortcutInfo, null)
    }

    /**
     * Exports a NetMagnet webapp package (.apk) containing the manifest, icons and config.
     *
     * NOTE: um APK standalone totalmente instalavel exige classes.dex compilado
     * (via d8 a partir de um template LauncherActivity) + resources.arsc (via aapt2)
     * + assinatura real (apksig). Isso e o proximo passo; este metodo gera o pacote
     * com estrutura correta e digests validos, sem arquivos DEX/ARSC falsos que
     * quebram o instalador e sem codigo binario manual que quebra o build.
     */
    fun buildApk(
        context: Context,
        app: WebAppEntity,
        iconBitmap: Bitmap,
        apkName: String? = null,
        onProgress: (String) -> Unit
    ): Result<File> {
        return try {
            onProgress("Iniciando estrutura do APK...")
            val outputDir = File(context.getExternalFilesDir(null), "generated_apks").apply {
                if (!exists()) mkdirs()
            }
            val sanitizedName = (apkName ?: app.name).replace(Regex("[^a-zA-Z0-9_]"), "_")
            val packageName = "com.netmagnet.${sanitizedName.lowercase()}"
            val apkFile = File(outputDir, "${sanitizedName}.apk")
            if (apkFile.exists()) apkFile.delete()

            onProgress("Gerando AndroidManifest.xml...")
            val manifestXml = generateManifest(packageName, app.name)

            onProgress("Preparando icones...")
            val iconXxxhdpi = iconBitmapToPng(iconBitmap)
            val entries = linkedMapOf<String, ByteArray>(
                "AndroidManifest.xml" to manifestXml.toByteArray(Charsets.UTF_8),
                "assets/netmagnet_config.json" to generateConfigJson(app, packageName).toByteArray(Charsets.UTF_8),
                "res/drawable-mdpi/ic_launcher.png" to resizeIcon(iconXxxhdpi, 48),
                "res/drawable-hdpi/ic_launcher.png" to resizeIcon(iconXxxhdpi, 72),
                "res/drawable-xhdpi/ic_launcher.png" to resizeIcon(iconXxxhdpi, 96),
                "res/drawable-xxhdpi/ic_launcher.png" to resizeIcon(iconXxxhdpi, 144),
                "res/drawable-xxxhdpi/ic_launcher.png" to iconXxxhdpi,
                "res/drawable-mdpi/ic_launcher_round.png" to resizeIcon(iconXxxhdpi, 48),
                "res/drawable-hdpi/ic_launcher_round.png" to resizeIcon(iconXxxhdpi, 72),
                "res/drawable-xhdpi/ic_launcher_round.png" to resizeIcon(iconXxxhdpi, 96),
                "res/drawable-xxhdpi/ic_launcher_round.png" to resizeIcon(iconXxxhdpi, 144),
                "res/drawable-xxxhdpi/ic_launcher_round.png" to iconXxxhdpi
            )

            onProgress("Gerando assinatura (MANIFEST.MF)...")
            entries["META-INF/MANIFEST.MF"] = buildManifestMf(entries).toByteArray(Charsets.UTF_8)

            onProgress("Empacotando APK...")
            FileOutputStream(apkFile).use { fos ->
                ZipOutputStream(BufferedOutputStream(fos)).use { zos ->
                    for ((name, data) in entries) {
                        writeZipEntry(zos, name, data)
                    }
                }
            }

            Log.w(TAG, "Pacote exportado sem classes.dex/resources.arsc/assinatura apksig. " +
                "APK standalone instalavel = proximo passo (template DEX via d8 + ARSC via aapt2 + apksig).")
            onProgress("Pacote gerado com sucesso!")
            Result.success(apkFile)
        } catch (e: Exception) {
            Log.e(TAG, "Error building APK", e)
            Result.failure(e)
        }
    }

    private fun generateManifest(packageName: String, appName: String): String {
        val safeName = appName
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
        return """<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android"
    package="$packageName"
    android:versionCode="1"
    android:versionName="1.0">

    <uses-permission android:name="android.permission.INTERNET" />
    <uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE" />
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK" />
    <uses-permission android:name="android.permission.WAKE_LOCK" />
    <uses-permission android:name="android.permission.POST_NOTIFICATIONS" />

    <application
        android:allowBackup="true"
        android:icon="@drawable/ic_launcher"
        android:label="$safeName"
        android:roundIcon="@drawable/ic_launcher_round"
        android:supportsRtl="true"
        android:theme="@android:style/Theme.Material.Light.NoActionBar"
        android:usesCleartextTraffic="true"
        android:extractNativeLibs="true">

        <activity
            android:name=".LauncherActivity"
            android:exported="true"
            android:label="$safeName"
            android:theme="@android:style/Theme.Material.Light.NoActionBar"
            android:configChanges="orientation|screenSize|screenLayout|keyboardHidden|uiMode"
            android:windowSoftInputMode="adjustResize">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>

        <provider
            android:name="androidx.core.content.FileProvider"
            android:authorities="${packageName}.fileprovider"
            android:exported="false"
            android:grantUriPermissions="true">
            <meta-data
                android:name="android.support.FILE_PROVIDER_PATHS"
                android:resource="@xml/file_paths" />
        </provider>

    </application>
</manifest>""".trimIndent()
    }

    private fun generateConfigJson(app: WebAppEntity, packageName: String): String {
        fun esc(s: String) = s.replace("\\", "\\\\").replace("\"", "\\\"")
        return """{
  "id": "${esc(app.id)}",
  "name": "${esc(app.name)}",
  "url": "${esc(app.url)}",
  "package": "${esc(packageName)}",
  "version": "1.0.0",
  "createdAt": ${System.currentTimeMillis()},
  "desktopMode": ${app.desktopMode},
  "adblockEnabled": ${app.adblockEnabled},
  "cookieBlockerEnabled": ${app.cookieFooterBlockEnabled},
  "backgroundPlayback": ${app.backgroundPlaybackEnabled},
  "jsEnabled": ${app.jsEnabled}
}""".trimIndent()
    }

    private fun iconBitmapToPng(iconBitmap: Bitmap): ByteArray {
        ByteArrayOutputStream().use { out ->
            iconBitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            return out.toByteArray()
        }
    }

    private fun resizeIcon(iconPng: ByteArray, targetSize: Int): ByteArray {
        return try {
            val src = BitmapFactory.decodeByteArray(iconPng, 0, iconPng.size) ?: return iconPng
            if (src.width == targetSize && src.height == targetSize) return iconPng
            val scaled = Bitmap.createScaledBitmap(src, targetSize, targetSize, true)
            ByteArrayOutputStream().use { out ->
                scaled.compress(Bitmap.CompressFormat.PNG, 100, out)
                out.toByteArray()
            }
        } catch (e: Exception) {
            Log.w(TAG, "resizeIcon failed, using original", e)
            iconPng
        }
    }

    private fun buildManifestMf(entries: Map<String, ByteArray>): String {
        val sb = StringBuilder()
        sb.append("Manifest-Version: 1.0\n")
        sb.append("Created-By: NetMagnet\n")
        sb.append("\n")
        for ((name, data) in entries) {
            if (name.startsWith("META-INF/")) continue
            sb.append("Name: ").append(name).append("\n")
            sb.append("SHA-256-Digest: ").append(sha256Base64(data)).append("\n")
            sb.append("\n")
        }
        return sb.toString()
    }

    /**
     * Prompts Android Package Installer to install the generated APK file.
     */
    fun installApk(context: Context, apkFile: File) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(installIntent)
    }

    /**
     * Shares the APK via Android Sharesheet
     */
    fun shareApk(context: Context, apkFile: File) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/vnd.android.package-archive"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, apkFile.name)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Compartilhar APK"))
    }

    private fun writeZipEntry(zos: ZipOutputStream, name: String, data: ByteArray) {
        val entry = ZipEntry(name).apply {
            time = System.currentTimeMillis()
        }
        zos.putNextEntry(entry)
        zos.write(data)
        zos.closeEntry()
    }

    private fun sha256Base64(data: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(data)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            java.util.Base64.getEncoder().encodeToString(digest)
        } else {
            android.util.Base64.encodeToString(digest, android.util.Base64.NO_WRAP)
        }
    }
}
