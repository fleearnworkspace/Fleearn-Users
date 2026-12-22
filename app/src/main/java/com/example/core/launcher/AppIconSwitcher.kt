package com.example.core.launcher

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import com.example.R

data class FleearnAppIconOption(
    val key: String,
    val label: String,
    val aliasClassName: String,
    val previewResId: Int,
    val premiumOnly: Boolean
)

object AppIconSwitcher {
    val options: List<FleearnAppIconOption> = listOf(
        FleearnAppIconOption(
            key = "Winterlands",
            label = "Winterlands 2026",
            aliasClassName = "com.example.LauncherDefault",
            previewResId = R.drawable.ic_fleearn_brand_logo,
            premiumOnly = false
        ),
        FleearnAppIconOption(
            key = "Classic",
            label = "Classic",
            aliasClassName = "com.example.LauncherClassic",
            previewResId = R.drawable.ic_custom_logo_classic,
            premiumOnly = true
        ),
        FleearnAppIconOption(
            key = "Frost",
            label = "Frost",
            aliasClassName = "com.example.LauncherFrost",
            previewResId = R.drawable.ic_custom_logo_frost,
            premiumOnly = true
        ),
        FleearnAppIconOption(
            key = "Amber",
            label = "Amber",
            aliasClassName = "com.example.LauncherAmber",
            previewResId = R.drawable.ic_custom_logo_amber,
            premiumOnly = true
        ),
        FleearnAppIconOption(
            key = "Aurora",
            label = "Aurora",
            aliasClassName = "com.example.LauncherAurora",
            previewResId = R.drawable.ic_custom_logo_aurora,
            premiumOnly = true
        ),
        FleearnAppIconOption(
            key = "Ember",
            label = "Ember",
            aliasClassName = "com.example.LauncherEmber",
            previewResId = R.drawable.ic_custom_logo_ember,
            premiumOnly = true
        ),
        FleearnAppIconOption(
            key = "Pulse",
            label = "Pulse",
            aliasClassName = "com.example.LauncherPulse",
            previewResId = R.drawable.ic_custom_logo_pulse,
            premiumOnly = true
        ),
        FleearnAppIconOption(
            key = "Crimson",
            label = "Crimson",
            aliasClassName = "com.example.LauncherCrimson",
            previewResId = R.drawable.ic_custom_logo_crimson,
            premiumOnly = true
        ),
        FleearnAppIconOption(
            key = "Obsidian",
            label = "Obsidian",
            aliasClassName = "com.example.LauncherObsidian",
            previewResId = R.drawable.ic_custom_logo_obsidian,
            premiumOnly = true
        ),
        FleearnAppIconOption(
            key = "Teal",
            label = "Midnight",
            aliasClassName = "com.example.LauncherTeal",
            previewResId = R.drawable.ic_custom_logo_teal,
            premiumOnly = true
        )
    )

    fun applyLauncherIcon(context: Context, key: String): Boolean {
        val target = options.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: options.first()
        val pm = context.packageManager
        val pkg = context.packageName
        return runCatching {
            // Enable target first so the system always has an active launcher entry
            pm.setComponentEnabledSetting(
                ComponentName(pkg, target.aliasClassName),
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP
            )
            options.forEach { opt ->
                if (opt.aliasClassName != target.aliasClassName) {
                    pm.setComponentEnabledSetting(
                        ComponentName(pkg, opt.aliasClassName),
                        PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                        PackageManager.DONT_KILL_APP
                    )
                }
            }
            true
        }.getOrDefault(false)
    }
}
