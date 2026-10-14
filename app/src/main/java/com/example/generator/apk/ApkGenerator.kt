package com.example.generator.apk

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.core.content.FileProvider
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.android.apksig.ApkSigner
import com.example.data.model.CustomCssEntity
import com.example.data.model.UserscriptEntity
import com.example.data.model.WebAppEntity
import com.example.wrapper.WrapperActivity
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.security.KeyFactory
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.security.spec.PKCS8EncodedKeySpec
import java.util.zip.ZipFile

/**
 * On-device APK engine.
 *
 * The generator app ships a tiny "template APK" (built from the :template
 * module) that contains a real classes.dex, a real resources.arsc, real
 * resources and a manifest whose package/label are plain literals. To export an
 * app we:
 *
 *  1. rewrite the compiled AndroidManifest.xml (AXML) string pool to swap the
 *     package name and the app label,
 *  2. rewrite the package name inside resources.arsc,
 *  3. replace every launcher icon with the user's chosen bitmap,
 *  4. drop the template's old signature and add assets/netmagnet_config.json,
 *  5. rebuild the ZIP preserving `resources.arsc` uncompressed and 4-byte
 *     aligned (required on Android 11+),
 *  6. sign the result with JAR (v1) + APK Signature Scheme v2 using Google's
 *     apksig — the exact same technique apktool / APKTool M use when they
 *     repackage and re-sign an APK.
 */
object ApkGenerator {

    private const val TAG = "ApkGenerator"

    private const val TEMPLATE_ASSET = "template.apk"
    private const val SIGNING_KEY_ASSET = "signing_key.der"
    private const val SIGNING_CERT_ASSET = "signing_cert.der"
    private const val CONFIG_ASSET = "assets/netmagnet_config.json"

    private const val TEMPLATE_PACKAGE = "com.netmagnet.template"
    private const val TEMPLATE_ACTIVITY = "com.netmagnet.template.TemplateActivity"
    private const val TEMPLATE_LABEL = "NetMagnet"

    private val ICON_ENTRY = Regex("^res/(mipmap|drawable)[^/]*/ic_launcher\\.png$")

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
     * Builds a real, installable standalone APK for [app].
     */
    fun buildApk(
        context: Context,
        app: WebAppEntity,
        iconBitmap: Bitmap,
        apkName: String? = null,
        userscripts: List<UserscriptEntity> = emptyList(),
        cssList: List<CustomCssEntity> = emptyList(),
        onProgress: (String) -> Unit
    ): Result<File> {
        return try {
            onProgress("Lendo o motor de build (template)...")
            val templateBytes = readAsset(context, TEMPLATE_ASSET)
                ?: return Result.failure(
                    IllegalStateException(
                        "Template de build ausente (assets/$TEMPLATE_ASSET). " +
                            "O CI precisa gerar o módulo :template e copiá-lo para os assets do app."
                    )
                )

            val packageName = buildPackageName(app)
            val label = (apkName ?: app.name).ifBlank { "WebApp" }
            onProgress("Aplicando nome do app e pacote...")

            // Work from a real file because ZipFile needs random access.
            val templateFile = File(context.cacheDir, "netmagnet-template.apk")
            templateFile.writeBytes(templateBytes)

            val unsigned = File(context.cacheDir, "netmagnet-unsigned.apk")
            if (unsigned.exists()) unsigned.delete()

            onProgress("Reempacotando recursos e ícones...")
            FileOutputStream(unsigned).use { fos ->
                val writer = SimpleZipWriter(fos)
                val zip = ZipFile(templateFile)
                try {
                    val replacements = mapOf(
                        TEMPLATE_PACKAGE to packageName,
                        TEMPLATE_LABEL to label
                    )
                    val entries = zip.entries()
                    while (entries.hasMoreElements()) {
                        val entry = entries.nextElement()
                        if (entry.isDirectory) continue
                        val name = entry.name
                        // Drop the template's own signature; apksig adds a new one.
                        if (name.startsWith("META-INF/")) continue

                        val raw = zip.getInputStream(entry).use { it.readBytes() }
                        when {
                            name == "AndroidManifest.xml" ->
                                // The activity class name is protected: dex still
                                // contains com.netmagnet.template.TemplateActivity.
                                writer.addEntry(
                                    name,
                                    AxmlPatcher.patchStrings(
                                        raw,
                                        replacements,
                                        keepExact = setOf(TEMPLATE_ACTIVITY)
                                    )
                                )

                            name == "resources.arsc" ->
                                writer.addEntry(name, ArscPatcher.patchPackageName(raw, packageName), align = true)

                            ICON_ENTRY.matches(name) -> {
                                val size = densityFor(name)
                                writer.addEntry(name, if (size != null) resizeIconPng(iconBitmap, size) else raw)
                            }

                            else -> writer.addEntry(name, raw)
                        }
                    }
                } finally {
                    zip.close()
                    templateFile.delete()
                }

                writer.addEntry(
                    CONFIG_ASSET,
                    generateConfigJson(app, packageName, userscripts, cssList)
                        .toByteArray(Charsets.UTF_8)
                )
                writer.finish()
            }

            onProgress("Assinando APK (v1 + v2)...")
            val outputDir = File(context.getExternalFilesDir(null), "generated_apks").apply { mkdirs() }
            val apkFile = File(outputDir, "${sanitizeFileName(label)}.apk")
            if (apkFile.exists()) apkFile.delete()
            signApk(context, unsigned, apkFile)
            if (unsigned.exists()) unsigned.delete()

            if (!apkFile.exists() || apkFile.length() == 0L) {
                return Result.failure(IllegalStateException("Falha ao gerar o APK assinado"))
            }

            onProgress("APK pronto: ${apkFile.name} (${apkFile.length() / 1024} KB)")
            Result.success(apkFile)
        } catch (e: Exception) {
            Log.e(TAG, "Falha ao gerar APK", e)
            Result.failure(e)
        }
    }

    /**
     * Signs [input] with JAR (v1) + APK Signature Scheme v2 and writes [output].
     */
    private fun signApk(context: Context, input: File, output: File) {
        val keyBytes = readAsset(context, SIGNING_KEY_ASSET)
            ?: error("Chave de assinatura ausente (assets/$SIGNING_KEY_ASSET)")
        val certBytes = readAsset(context, SIGNING_CERT_ASSET)
            ?: error("Certificado de assinatura ausente (assets/$SIGNING_CERT_ASSET)")

        val privateKey = KeyFactory.getInstance("RSA").generatePrivate(PKCS8EncodedKeySpec(keyBytes))
        val certificate = CertificateFactory.getInstance("X.509")
            .generateCertificate(ByteArrayInputStream(certBytes)) as X509Certificate

        val signerConfig = ApkSigner.SignerConfig.Builder(
            "NetMagnet",
            privateKey,
            listOf(certificate)
        ).build()

        ApkSigner.Builder(listOf(signerConfig))
            .setInputApk(input)
            .setOutputApk(output)
            .setV1SigningEnabled(true)
            .setV2SigningEnabled(true)
            .setMinSdkVersion(24)
            .setOtherSignersSignaturesPreserved(false)
            .build()
            .sign()
    }

    private fun buildPackageName(app: WebAppEntity): String {
        var base = app.name.lowercase().replace(Regex("[^a-z0-9]"), "")
        if (base.isEmpty() || base[0].isDigit()) {
            base = "app$base"
        }
        base = base.take(20)
        val hash = (app.id.hashCode().toLong() and 0xFFFFFFFFL)
            .toString(16)
            .padStart(8, '0')
            .takeLast(6)
        return "com.netmagnet.$base$hash"
    }

    private fun densityFor(entryName: String): Int? = when {
        entryName.contains("ldpi") -> 36
        entryName.contains("xxxhdpi") -> 192
        entryName.contains("xxhdpi") -> 144
        entryName.contains("xhdpi") -> 96
        entryName.contains("hdpi") -> 72
        entryName.contains("mdpi") -> 48
        entryName.contains("nodpi") -> null
        entryName.contains("anydpi") -> null
        else -> 48
    }

    private fun resizeIconPng(source: Bitmap, size: Int): ByteArray {
        val scaled = if (source.width == size && source.height == size) {
            source
        } else {
            Bitmap.createScaledBitmap(source, size, size, true)
        }
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.PNG, 100, out)
        if (scaled !== source) {
            scaled.recycle()
        }
        return out.toByteArray()
    }

    private fun generateConfigJson(
        app: WebAppEntity,
        packageName: String,
        userscripts: List<UserscriptEntity>,
        cssList: List<CustomCssEntity>
    ): String {
        fun esc(s: String) = jsonEscape(s)
        val scriptsJson = userscripts.joinToString(",") {
            "{\"name\": \"${esc(it.name)}\", \"code\": \"${esc(it.code)}\", " +
                "\"enabled\": ${it.isEnabled}}"
        }
        val cssJson = cssList.joinToString(",") {
            "{\"name\": \"${esc(it.name)}\", \"code\": \"${esc(it.cssCode)}\", " +
                "\"enabled\": ${it.isEnabled}}"
        }
        return """{
  "id": "${esc(app.id)}",
  "name": "${esc(app.name)}",
  "url": "${esc(app.url)}",
  "package": "${esc(packageName)}",
  "version": "1.0.0",
  "createdAt": ${System.currentTimeMillis()},
  "desktopMode": ${app.desktopMode},
  "adblockEnabled": ${app.adblockEnabled},
  "cookieFooterBlockEnabled": ${app.cookieFooterBlockEnabled},
  "backgroundPlaybackEnabled": ${app.backgroundPlaybackEnabled},
  "jsEnabled": ${app.jsEnabled},
  "themeMode": "${esc(app.themeMode)}",
  "userscripts": [$scriptsJson],
  "customCss": [$cssJson]
}""".trimIndent()
    }

    /** Full JSON string escaping (quotes, backslashes AND control chars). */
    private fun jsonEscape(s: String): String {
        val sb = StringBuilder(s.length + 16)
        for (c in s) {
            when (c) {
                '\\' -> sb.append("\\\\")
                '"' -> sb.append("\\\"")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                else -> if (c < ' ') sb.append("\\u%04x".format(c.code)) else sb.append(c)
            }
        }
        return sb.toString()
    }

    /**
     * Locates the APK previously generated for [app] inside the app's
     * external files dir (generated_apks/<label>.apk). Returns null when it
     * has never been built (or was deleted with the trash button).
     */
    fun findGeneratedApk(context: Context, app: WebAppEntity): File? {
        val dir = File(context.getExternalFilesDir(null), "generated_apks")
        val expected = File(dir, "${sanitizeFileName(app.name)}.apk")
        if (expected.exists() && expected.length() > 0L) return expected
        return dir.listFiles()
            ?.filter { it.isFile && it.name.endsWith(".apk") }
            ?.maxByOrNull { it.lastModified() }
    }

    /** Writes [apkFile] bytes into a Storage Access Framework document. */
    fun exportApkTo(context: Context, apkFile: File, uri: Uri): Boolean {
        return try {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                apkFile.inputStream().use { it.copyTo(out) }
            } ?: false
        } catch (e: Exception) {
            false
        }
    }

    private fun sanitizeFileName(name: String): String {
        val cleaned = name
            .replace(Regex("[^a-zA-Z0-9 _-]"), "")
            .trim()
            .replace(Regex("\\s+"), "_")
        return cleaned.ifEmpty { "app" }
    }

    private fun readAsset(context: Context, name: String): ByteArray? = try {
        context.assets.open(name).use { it.readBytes() }
    } catch (e: Exception) {
        null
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
     * Shares the APK via Android Sharesheet.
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
}
