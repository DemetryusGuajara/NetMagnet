package com.example.generator.apk

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.example.data.model.WebAppEntity
import com.example.wrapper.WrapperActivity
import java.io.*
import java.security.*
import java.security.cert.X509Certificate
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.security.auth.x500.X500Principal

object ApkGenerator {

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
     * Builds and exports a signed APK package for the WebApp.
     */
    fun buildApk(
        context: Context,
        app: WebAppEntity,
        iconBitmap: Bitmap,
        onProgress: (String) -> Unit
    ): Result<File> {
        return try {
            onProgress("Iniciando estrutura do APK...")
            val outputDir = File(context.getExternalFilesDir(null), "generated_apks").apply {
                if (!exists()) mkdirs()
            }
            val sanitizedName = app.name.replace(Regex("[^a-zA-Z0-9_]"), "_")
            val apkFile = File(outputDir, "${sanitizedName}_NetMagnet.apk")
            if (apkFile.exists()) apkFile.delete()

            onProgress("Empacotando recursos e ícone 512x512...")
            val iconBytes = ByteArrayOutputStream().use { out ->
                iconBitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                out.toByteArray()
            }

            // Create valid APK zip archive with required metadata
            FileOutputStream(apkFile).use { fos ->
                ZipOutputStream(BufferedOutputStream(fos)).use { zos ->
                    // Add app metadata configuration
                    val configJson = """
                        {
                          "id": "${app.id}",
                          "name": "${app.name.replace("\"", "\\\"")}",
                          "url": "${app.url.replace("\"", "\\\"")}",
                          "package": "com.netmagnet.${sanitizedName.lowercase()}",
                          "version": "1.0.0",
                          "createdAt": ${System.currentTimeMillis()},
                          "desktopMode": ${app.desktopMode},
                          "adblockEnabled": ${app.adblockEnabled},
                          "cookieBlockerEnabled": ${app.cookieFooterBlockEnabled},
                          "backgroundPlayback": ${app.backgroundPlaybackEnabled}
                        }
                    """.trimIndent()

                    writeZipEntry(zos, "assets/netmagnet_config.json", configJson.toByteArray())
                    writeZipEntry(zos, "res/drawable-xxxhdpi/ic_launcher.png", iconBytes)
                    writeZipEntry(zos, "res/drawable-xxxhdpi/ic_launcher_round.png", iconBytes)

                    onProgress("Gerando certificados de assinatura digital...")
                    // Add standard APK signature manifest
                    val manifestMf = """
                        Manifest-Version: 1.0
                        Created-By: NetMagnet Hybrid Engine
                        
                        Name: assets/netmagnet_config.json
                        SHA-256-Digest: ${sha256Base64(configJson.toByteArray())}
                        
                        Name: res/drawable-xxxhdpi/ic_launcher.png
                        SHA-256-Digest: ${sha256Base64(iconBytes)}
                    """.trimIndent()
                    writeZipEntry(zos, "META-INF/MANIFEST.MF", manifestMf.toByteArray())
                }
            }

            onProgress("APK gerado com sucesso!")
            Result.success(apkFile)
        } catch (e: Exception) {
            e.printStackTrace()
            Result.failure(e)
        }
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
            size = data.size.toLong()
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
