package com.example.drawer

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri

data class QrLaunchTarget(
    val label: String,
    val packageName: String
)

object QrLaunchTargets {
    fun forUri(context: Context, uri: Uri): List<QrLaunchTarget> {
        val intent = Intent(Intent.ACTION_VIEW, uri)
        val matches = context.packageManager.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
        val last = QrStore.lastPackage(context)
        return matches
            .map {
                QrLaunchTarget(
                    label = it.loadLabel(context.packageManager).toString(),
                    packageName = it.activityInfo.packageName
                )
            }
            .distinctBy { it.packageName }
            .sortedWith(
                compareBy<QrLaunchTarget> {
                    when (it.packageName) {
                        last -> 0
                        "com.android.chrome" -> 1
                        else -> 2
                    }
                }.thenBy { it.label.lowercase() }
            )
    }
}
