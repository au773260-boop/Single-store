package com.example.util

import android.app.DownloadManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import com.example.data.StoreApp

sealed interface DownloadLaunchResult {
    data class Started(val message: String?) : DownloadLaunchResult
    data class Failed(val errorMessage: String) : DownloadLaunchResult
}

object ApkDownloadHelper {
    fun launchAppDownload(context: Context, app: StoreApp): DownloadLaunchResult {
        val rawUrl = app.downloadUrl.trim()
        if (!rawUrl.startsWith("https://")) {
            return DownloadLaunchResult.Failed("Invalid download link.")
        }

        val uri = try {
            Uri.parse(rawUrl)
        } catch (_: Exception) {
            return DownloadLaunchResult.Failed("Invalid download link.")
        }

        if (isDirectApkUrl(rawUrl) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
            if (dm != null) {
                try {
                    val safeTitle = app.title
                        .replace(Regex("[^a-zA-Z0-9._-]"), "_")
                        .trim('_')
                        .ifBlank { "app" }
                    val safeVersion = app.version
                        .replace(Regex("[^a-zA-Z0-9._-]"), "_")
                        .trim('_')
                        .ifBlank { "1.0" }
                    val fileName = "${safeTitle}_v${safeVersion}.apk"

                    val request = DownloadManager.Request(uri)
                        .setTitle("${app.title} v${app.version}")
                        .setDescription("Downloading APK from Single Store")
                        .setMimeType("application/vnd.android.package-archive")
                        .setNotificationVisibility(
                            DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED
                        )
                        .setAllowedOverMetered(true)
                        .setAllowedOverRoaming(true)
                        .setDestinationInExternalPublicDir(
                            Environment.DIRECTORY_DOWNLOADS,
                            fileName
                        )

                    dm.enqueue(request)
                    return DownloadLaunchResult.Started(
                        "Downloading ${app.title} APK — check notifications to install."
                    )
                } catch (_: Exception) {
                    // Fall back to ACTION_VIEW below if DownloadManager cannot handle this URI
                }
            }
        }

        return try {
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            DownloadLaunchResult.Started(null)
        } catch (_: ActivityNotFoundException) {
            DownloadLaunchResult.Failed("No browser found to open download link.")
        } catch (_: Exception) {
            DownloadLaunchResult.Failed("Unable to open download link.")
        }
    }

    fun isDirectApkUrl(url: String): Boolean {
        val clean = url.trim().substringBefore('?').substringBefore('#')
        return clean.endsWith(".apk", ignoreCase = true)
    }
}
