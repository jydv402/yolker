package com.jdmakes.yolker.data.update

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build

data class SemVer(
    val major: Int,
    val minor: Int,
    val patch: Int,
) : Comparable<SemVer> {
    override fun compareTo(other: SemVer): Int {
        if (major != other.major) return major.compareTo(other.major)
        if (minor != other.minor) return minor.compareTo(other.minor)
        return patch.compareTo(other.patch)
    }

    override fun toString(): String = "$major.$minor.$patch"
}

data class ReleaseApkAsset(
    val name: String,
    val downloadUrl: String,
    val sizeBytes: Long,
)

object AppVersion {
    fun parseSemVer(raw: String?): SemVer? {
        if (raw.isNullOrBlank()) return null
        val trimmed = raw.trim().removePrefix("v").removePrefix("V")
        // Ignore pre-release/build suffix for strict stable comparison if suffix exists.
        if (trimmed.contains('-')) return null
        val core = trimmed.substringBefore('+')
        val parts = core.split('.')
        if (parts.size !in 2..3) return null
        val major = parts[0].toIntOrNull() ?: return null
        val minor = parts[1].toIntOrNull() ?: return null
        val patch = if (parts.size == 3) parts[2].toIntOrNull() ?: return null else 0
        if (major < 0 || minor < 0 || patch < 0) return null
        return SemVer(major = major, minor = minor, patch = patch)
    }

    fun isNewerVersion(currentVersionName: String, remoteTagName: String): Boolean {
        val current = parseSemVer(currentVersionName) ?: return false
        val remote = parseSemVer(remoteTagName) ?: return false
        return remote > current
    }

    fun getInstalledVersionName(context: Context): String {
        return runCatching {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(0),
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, 0)
            }
            info.versionName?.takeIf { it.isNotBlank() } ?: "0.0.1"
        }.getOrDefault("0.0.1")
    }
}

object ReleaseAssetMatcher {
    fun selectBestApkAsset(
        assets: List<ReleaseApkAsset>,
        supportedAbis: List<String>,
    ): ReleaseApkAsset? {
        val apkAssets = assets.filter { it.name.endsWith(".apk", ignoreCase = true) }
        if (apkAssets.isEmpty()) return null

        for (abi in supportedAbis) {
            val normalizedAbi = abi.trim().lowercase()
            if (normalizedAbi.isEmpty()) continue
            val match = apkAssets.firstOrNull { asset ->
                val lowerName = asset.name.lowercase()
                lowerName.contains("-$normalizedAbi-") || lowerName.contains("_${normalizedAbi}_") ||
                    lowerName.contains("-$normalizedAbi.")
            }
            if (match != null) return match
        }

        val universal = apkAssets.firstOrNull { it.name.contains("universal", ignoreCase = true) }
        if (universal != null) return universal

        return if (apkAssets.size == 1) apkAssets.first() else null
    }
}
