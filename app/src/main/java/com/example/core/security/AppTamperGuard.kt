package com.example.core.security

import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Debug
import com.example.BuildConfig
import java.io.File

/**
 * Runtime integrity & anti-tampering guard for release builds.
 * Detects manifest debuggable injection, active debuggers/ptrace attachment,
 * and runtime hooking frameworks (Frida, Xposed/LSPosed, Substrate) without
 * blocking legitimate phones or standard Android emulators.
 */
object AppTamperGuard {

    data class IntegrityReport(
        val isCompromised: Boolean,
        val reason: String? = null
    )

    fun verifyRuntimeIntegrity(context: Context): IntegrityReport {
        if (BuildConfig.DEBUG) {
            return IntegrityReport(isCompromised = false)
        }

        val isDebuggableFlagSet =
            (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        if (isDebuggableFlagSet) {
            return IntegrityReport(
                isCompromised = true,
                reason = "Modified debuggable build detected."
            )
        }

        if (Debug.isDebuggerConnected() || Debug.waitingForDebugger()) {
            return IntegrityReport(
                isCompromised = true,
                reason = "Active debugger attachment detected."
            )
        }

        if (hasActiveTracerPid()) {
            return IntegrityReport(
                isCompromised = true,
                reason = "Process tracing / instrumentation detected."
            )
        }

        if (hasHookingFrameworkLoaded()) {
            return IntegrityReport(
                isCompromised = true,
                reason = "Runtime hooking framework detected."
            )
        }

        return IntegrityReport(isCompromised = false)
    }

    private fun hasActiveTracerPid(): Boolean = runCatching {
        val statusFile = File("/proc/self/status")
        if (!statusFile.exists()) return@runCatching false
        statusFile.useLines { lines ->
            lines.any { line ->
                if (line.startsWith("TracerPid:")) {
                    val pid = line.substringAfter("TracerPid:").trim().toIntOrNull() ?: 0
                    pid > 0
                } else {
                    false
                }
            }
        }
    }.getOrDefault(false)

    private fun hasHookingFrameworkLoaded(): Boolean {
        val suspectClasses = listOf(
            "de.robv.android.xposed.XposedBridge",
            "de.robv.android.xposed.XposedHelpers",
            "com.saurik.substrate.MS"
        )
        for (className in suspectClasses) {
            val loaded = runCatching { Class.forName(className) }.isSuccess
            if (loaded) return true
        }

        return runCatching {
            val mapsFile = File("/proc/self/maps")
            if (!mapsFile.exists()) return@runCatching false
            val tokens = listOf("frida-agent", "frida-gadget", "libxposed", "substrate")
            mapsFile.useLines { lines ->
                lines.any { line ->
                    val lower = line.lowercase()
                    tokens.any { lower.contains(it) }
                }
            }
        }.getOrDefault(false)
    }
}
