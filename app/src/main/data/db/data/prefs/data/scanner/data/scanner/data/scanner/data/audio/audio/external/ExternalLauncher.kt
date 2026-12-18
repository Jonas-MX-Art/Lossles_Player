package com.audiopuro.app.external

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build

data class SearchTargetOption(val packageName: String, val label: String, val isSeeker: Boolean)

object ExternalLauncher {
    private val seekerPackages = listOf("com.companyname.seeker", "com.joshjdevl.seeker")

    fun detectSeeker(context: Context): String? {
        val pm = context.packageManager
        return seekerPackages.firstOrNull { pm.getLaunchIntentForPackage(it) != null }
    }

    fun listCandidateApps(context: Context): List<SearchTargetOption> {
        val pm = context.packageManager
        val list = mutableListOf<SearchTargetOption>()
        val seen = mutableSetOf<String>()

        detectSeeker(context)?.let { pkg ->
            list += SearchTargetOption(pkg, "Seeker (Soulseek)", isSeeker = true)
            seen += pkg
        }

        val viewIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com"))
        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(viewIntent, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(viewIntent, PackageManager.MATCH_DEFAULT_ONLY)
        }

        for (ri in resolved) {
            val pkg = ri.activityInfo?.packageName ?: continue
            if (pkg != context.packageName && seen.add(pkg)) {
                list += SearchTargetOption(pkg, ri.loadLabel(pm).toString(), isSeeker = false)
            }
        }
        return list
    }

    fun openExternal(context: Context, configuredPackage: String?, fallbackUrl: String): Boolean {
        val pm = context.packageManager
        val target = configuredPackage ?: detectSeeker(context)
        if (!target.isNullOrBlank()) {
            pm.getLaunchIntentForPackage(target)?.let { intent ->
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                return true
            }
        }

        val safeUrl = if (fallbackUrl.startsWith("http://") || fallbackUrl.startsWith("https://")) {
            fallbackUrl
        } else "https://bandcamp.com"

        val web = Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (!configuredPackage.isNullOrBlank()) setPackage(configuredPackage)
        }
        return runCatching { context.startActivity(web); true }.getOrDefault(false)
    }
}
