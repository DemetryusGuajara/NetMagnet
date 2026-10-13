package com.example.diag

import android.app.Application
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.BuildConfig
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

/**
 * File-based diagnostics, active in the official build
 * (BuildConfig.FILE_LOGGING == true, on for the "dev" build type that ships
 * to users). Debug builds have it compiled out, so zero overhead there.
 * Everything stays on-device: logs live in the app's own files (plus
 * Downloads/NetMagnet after a crash, with a Toast) and are only shared
 * when the user explicitly exports them — nothing is ever transmitted.
 *
 * Installed from THREE places (first one wins, install is idempotent):
 *  - LogInitProvider (a ContentProvider with initOrder=100, runs BEFORE
 *    Application.onCreate — even before FirebaseInitProvider — so crashes
 *    during provider/Firebase init are still captured);
 *  - NetMagnetApp.onCreate();
 *  - MainActivity.onCreate() (belt and braces).
 *
 * What it does:
 *  - on every start, appends a launch marker to logs/netmagnet-dev-log.txt
 *    (external files dir — no permission needed, no root needed) and mirrors
 *    every line to logcat;
 *  - installs an UncaughtExceptionHandler that writes a full crash report
 *    (timestamp, version, device, thread, stack trace + last log lines)
 *    to logs/crash-<ts>.txt, then delegates to the previous handler;
 *  - captures logcat continuously into the same file (rotation ~1 MB);
 *  - on the next launch after a crash, copies the crash report into the
 *    public Downloads/NetMagnet folder (MediaStore, API 29+) and remembers
 *    it for the in-app "crash detected" dialog;
 *  - export: SAF file picker (save anywhere), share sheet, or MediaStore.
 */
object LogCollector {

    private const val TAG = "NetMagnetLog"
    private const val LOG_FILE = "netmagnet-dev-log.txt"
    private const val CRASH_FLAG = "previous-run-crashed.flag"
    private const val MAX_BYTES = 1024L * 1024L

    private val dateFmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)
    private val fileFmt = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US)

    private val installed = AtomicBoolean(false)
    private var lastCrash: File? = null

    /** Crash report from the previous run, if any (set during install). */
    fun lastCrashReport(): File? = lastCrash

    fun logsDir(context: Context): File =
        File(context.getExternalFilesDir(null), "logs").apply { mkdirs() }

    private fun ts(): String = dateFmt.format(Date())
    private fun fts(): String = fileFmt.format(Date())

    fun suggestFileName(): String = "netmagnet-diag-${fts()}.txt"

    private fun deviceLine(): String =
        "version=${BuildConfig.VERSION_NAME} " +
            "device=${Build.MANUFACTURER} ${Build.MODEL} " +
            "sdk=${Build.VERSION.SDK_INT} abi=${Build.SUPPORTED_ABIS.firstOrNull()}"

    @Synchronized
    fun append(context: Context, line: String) {
        try {
            // NOTE: never mirror to logcat here — the capture thread reads
            // logcat back, so any Log.* call would create an exponential
            // echo loop that floods the file and buries the real signal.
            val dir = logsDir(context)
            val f = File(dir, LOG_FILE)
            if (f.exists() && f.length() > MAX_BYTES) {
                val bak = File(dir, "$LOG_FILE.old")
                if (bak.exists()) bak.delete()
                f.renameTo(bak)
            }
            f.appendText("[${ts()}] $line\n")
        } catch (_: Exception) {
            // Logging must never crash the app.
        }
    }

    fun install(app: Application) {
        if (!installed.compareAndSet(false, true)) return
        try {
            append(app, "===== APP START ${deviceLine()} =====")
            handlePreviousCrash(app)
            installCrashHandler(app)
            startLogcatCapture(app)
            startAnrWatchdog(app)
            append(app, "LogCollector installed OK")
        } catch (e: Exception) {
            Log.e(TAG, "LogCollector.install failed", e)
        }
    }

    /** One-line status for the Settings diagnostics card. */
    fun statusText(context: Context): String {
        return try {
            val f = File(logsDir(context), LOG_FILE)
            val kb = if (f.exists()) f.length() / 1024 else 0
            "log: $kb KB • ${f.absolutePath}"
        } catch (_: Exception) {
            "log: (indisponível)"
        }
    }

    /** Writes a marker line so the user can PROVE saving works. Returns status. */
    fun writeTestEntry(context: Context): String {
        append(context, "LOG SELF-TEST OK — esta linha prova que a gravação em arquivo funciona")
        return statusText(context)
    }

    private fun installCrashHandler(app: Application) {
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                val dir = logsDir(app)
                val report = buildString {
                    appendLine("===== CRASH ${ts()} =====")
                    appendLine(deviceLine())
                    appendLine("thread=${thread.name}")
                    appendLine("----- stack trace -----")
                    appendLine(Log.getStackTraceString(throwable))
                    appendLine("----- last app log lines -----")
                    appendLine(tail(File(dir, LOG_FILE)))
                }
                File(dir, "crash-${fts()}.txt").writeText(report)
                File(dir, CRASH_FLAG).writeText("crashed at ${ts()}")
                append(app, "FATAL EXCEPTION on ${thread.name}: $throwable")
            } catch (_: Exception) {
            }
            prev?.uncaughtException(thread, throwable)
        }
    }

    private fun startLogcatCapture(app: Application) {
        Thread({
            try {
                val bin = if (File("/system/bin/logcat").exists()) "/system/bin/logcat" else "logcat"
                val p = ProcessBuilder(bin, "-v", "threadtime")
                    .redirectErrorStream(true)
                    .start()
                p.inputStream.bufferedReader().forEachLine { line ->
                    // Defense in depth: never re-capture our own lines,
                    // otherwise they echo exponentially and drown the log.
                    if (!line.contains(TAG)) append(app, line)
                }
            } catch (_: Exception) {
            }
        }, "NetMagnetLogcat").apply { isDaemon = true; start() }
    }

    /**
     * ANR watchdog: pings the main thread every 3s; if it stays blocked for
     * 8s+, dumps every thread's stack to anr-<ts>.txt. Catches the "app
     * fechou sem exception" case that the crash handler cannot see.
     */
    private fun startAnrWatchdog(app: Application) {
        Thread({
            val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
            while (true) {
                try {
                    Thread.sleep(3000)
                } catch (_: Exception) {
                    return@Thread
                }
                val responded = java.util.concurrent.CountDownLatch(1)
                try {
                    mainHandler.post { responded.countDown() }
                } catch (_: Exception) {
                    return@Thread
                }
                val ok = try {
                    responded.await(8, java.util.concurrent.TimeUnit.SECONDS)
                } catch (_: Exception) {
                    false
                }
                if (!ok) {
                    try {
                        writeAnrReport(app)
                    } catch (_: Exception) {
                    }
                    try {
                        Thread.sleep(30000) // cooldown: one report per stall
                    } catch (_: Exception) {
                        return@Thread
                    }
                }
            }
        }, "NetMagnetAnrWatch").apply { isDaemon = true; start() }
    }

    private fun writeAnrReport(app: Application) {
        val dir = logsDir(app)
        val report = buildString {
            appendLine("===== ANR (main thread bloqueada 8s+) ${ts()} =====")
            appendLine(deviceLine())
            appendLine("----- todas as threads -----")
            try {
                Thread.getAllStackTraces().forEach { (t, stack) ->
                    appendLine("Thread ${t.name} (state=${t.state}):")
                    stack.forEach { appendLine("    at $it") }
                }
            } catch (e: Exception) {
                appendLine("(stacks indisponíveis: $e)")
            }
            appendLine("----- last app log lines -----")
            appendLine(tail(File(dir, LOG_FILE)))
        }
        File(dir, "anr-${fts()}.txt").writeText(report)
        append(app, "ANR detectada: main thread bloqueada 8s+ (relatório salvo)")
    }

    private fun handlePreviousCrash(app: Application) {
        try {
            val dir = logsDir(app)
            val flag = File(dir, CRASH_FLAG)
            if (!flag.exists()) {
                // Still remember the newest crash/ANR report for the dialog.
                lastCrash = dir.listFiles { f ->
                    f.name.startsWith("crash-") || f.name.startsWith("anr-")
                }?.maxByOrNull { it.name }
                return
            }
            flag.delete()
            val crash = dir.listFiles { f ->
                f.name.startsWith("crash-") || f.name.startsWith("anr-")
            }?.maxByOrNull { it.name }
            lastCrash = crash
            if (crash != null && copyToDownloads(app, crash, crash.name)) {
                Toast.makeText(
                    app,
                    "Crash anterior salvo em Downloads/NetMagnet/${crash.name}",
                    Toast.LENGTH_LONG
                ).show()
            } else {
                append(app, "previous run crashed; report at ${crash?.absolutePath}")
            }
        } catch (_: Exception) {
        }
    }

    private fun tail(f: File, maxLines: Int = 200): String {
        return try {
            if (!f.exists()) "(no app log yet)"
            else f.readLines().takeLast(maxLines).joinToString("\n")
        } catch (_: Exception) {
            "(unreadable)"
        }
    }

    private fun dumpLogcat(): String {
        return try {
            val bin = if (File("/system/bin/logcat").exists()) "/system/bin/logcat" else "logcat"
            val p = Runtime.getRuntime().exec(arrayOf(bin, "-d", "-v", "threadtime"))
            p.inputStream.bufferedReader().readText().takeLast(200_000)
        } catch (_: Exception) {
            "(logcat dump unavailable)"
        }
    }

    /** Best effort: copy into public Downloads/NetMagnet (no permission needed on API 29+). */
    fun copyToDownloads(context: Context, src: File, name: String): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        return try {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                put(MediaStore.MediaColumns.MIME_TYPE, "text/plain")
                put(
                    MediaStore.MediaColumns.RELATIVE_PATH,
                    Environment.DIRECTORY_DOWNLOADS + "/NetMagnet"
                )
            }
            val uri = context.contentResolver.insert(
                MediaStore.Downloads.EXTERNAL_CONTENT_URI, values
            ) ?: return false
            context.contentResolver.openOutputStream(uri)?.use { out ->
                src.inputStream().copyTo(out)
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    fun exportLog(context: Context): File? {
        return try {
            val dir = logsDir(context)
            val out = File(dir, suggestFileName())
            out.bufferedWriter().use { w ->
                w.appendLine("NetMagnet diagnostic log ${ts()}")
                w.appendLine(deviceLine())
                w.appendLine("--- app log ($LOG_FILE) ---")
                val main = File(dir, LOG_FILE)
                w.appendLine(if (main.exists()) main.readText() else "(empty)")
                val old = File(dir, "$LOG_FILE.old")
                if (old.exists()) {
                    w.appendLine("--- previous ($LOG_FILE.old) ---")
                    w.appendLine(old.readText())
                }
                w.appendLine("--- logcat -d (visible to this app) ---")
                w.appendLine(dumpLogcat())
                w.appendLine("--- saved crash/ANR reports ---")
                dir.listFiles { f ->
                    f.name.startsWith("crash-") || f.name.startsWith("anr-")
                }
                    ?.sortedByDescending { it.name }
                    ?.take(3)
                    ?.forEach {
                        w.appendLine(">>> ${it.name}")
                        w.appendLine(it.readText())
                    }
            }
            out
        } catch (_: Exception) {
            null
        }
    }

    /** Writes the full diagnostic report to a SAF (Storage Access Framework) Uri. */
    fun writeExportTo(context: Context, uri: Uri): Boolean {
        return try {
            val tmp = exportLog(context) ?: return false
            context.contentResolver.openOutputStream(uri)?.use { out ->
                tmp.inputStream().copyTo(out)
            } ?: return false
            copyToDownloads(context, tmp, tmp.name) // extra best-effort copy
            true
        } catch (_: Exception) {
            false
        }
    }

    fun exportAndShare(context: Context) {
        val f = exportLog(context)
        if (f == null) {
            Toast.makeText(context, "Falha ao gerar o log", Toast.LENGTH_LONG).show()
            return
        }
        val inDownloads = copyToDownloads(context, f, f.name)
        try {
            val uri = FileProvider.getUriForFile(
                context, "${context.packageName}.fileprovider", f
            )
            val share = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(share, "Enviar log de diagnóstico")
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
        } catch (_: Exception) {
        }
        Toast.makeText(
            context,
            if (inDownloads) "Log salvo em Downloads/NetMagnet/${f.name}"
            else "Log salvo em: ${f.absolutePath}",
            Toast.LENGTH_LONG
        ).show()
    }
}
