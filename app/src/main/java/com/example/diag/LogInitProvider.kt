package com.example.diag

import android.app.Application
import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import com.example.BuildConfig

/**
 * Installs [LogCollector] BEFORE Application.onCreate() — ContentProviders
 * with a high initOrder run before FirebaseInitProvider and friends, so even
 * crashes during provider/Firebase init are captured in dev builds.
 * In normal builds this is a no-op (FILE_LOGGING == false).
 */
class LogInitProvider : ContentProvider() {

    override fun onCreate(): Boolean {
        try {
            if (BuildConfig.FILE_LOGGING) {
                val app = context?.applicationContext as? Application
                if (app != null) LogCollector.install(app)
            }
        } catch (_: Exception) {
            // Never break startup.
        }
        return true
    }

    override fun query(
        uri: Uri,
        projection: Array<String>?,
        selection: String?,
        selectionArgs: Array<String>?,
        sortOrder: String?
    ): Cursor? = null

    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<String>?): Int = 0
    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<String>?
    ): Int = 0
}
