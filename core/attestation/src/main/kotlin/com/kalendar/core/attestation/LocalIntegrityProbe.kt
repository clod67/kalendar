package com.kalendar.core.attestation

import android.content.Context
import android.os.Build
import java.io.File

/**
 * Collects the offline tamper signals. Everything here is observable by an attacker, which is why
 * the Play Integrity verdict is the authoritative half of the decision.
 */
object LocalIntegrityProbe {

    private val EMULATOR_HARDWARE = setOf("goldfish", "ranchu", "vbox86", "qemu", "android_x86")
    private val EMULATOR_FINGERPRINTS = listOf("generic", "unknown", "generic_x86")
    private val HOOKING_CLASSES = listOf(
        "de.robv.android.xposed.XposedBridge",
        "de.robv.android.xposed.XC_MethodHook",
        "re.frida.Gadget",
    )
    private val HOOKING_PATHS = listOf(
        "/data/local/tmp/frida-server",
        "/data/local/tmp/re.frida.server",
        "/data/adb/lspd",
    )

    fun collect(
        context: Context,
        rootEnvironment: RootEnvironment = AndroidRootEnvironment(),
    ): DeviceSignals {
        val root = RootAccessProbe.probe(rootEnvironment, executeSu = false)
        return DeviceSignals(
            bootloaderUnlocked = readBootloaderUnlocked(),
            verifiedBootState = VerifiedBootState.parse(systemProperty("ro.boot.verifiedbootstate")),
            buildTagsTestKeys = Build.TAGS?.contains("test-keys") == true,
            debuggable = (context.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0,
            secureBuild = systemProperty("ro.secure") != "0",
            emulator = isEmulator(),
            rootIndicators = root.indicators,
            suBinaryPaths = root.suBinaries,
            hookingFrameworks = detectHooking(),
            packageName = context.packageName,
            installerPackage = installerOf(context),
        )
    }

    fun isEmulator(): Boolean {
        val fingerprint = Build.FINGERPRINT.lowercase()
        val model = Build.MODEL.lowercase()
        val product = Build.PRODUCT.lowercase()
        val hardware = Build.HARDWARE.lowercase()
        return EMULATOR_FINGERPRINTS.any { fingerprint.startsWith(it) } ||
            fingerprint.contains("emulator") ||
            model.contains("google_sdk") ||
            model.contains("emulator") ||
            model.contains("android sdk built for") ||
            product.contains("sdk_gphone") ||
            product.contains("emulator") ||
            hardware in EMULATOR_HARDWARE ||
            Build.DEVICE.startsWith("generic")
    }

    fun readBootloaderUnlocked(): Boolean {
        val flashLocked = systemProperty("ro.boot.flash.locked")
        val verifiedBoot = VerifiedBootState.parse(systemProperty("ro.boot.verifiedbootstate"))
        return flashLocked == "0" || verifiedBoot == VerifiedBootState.ORANGE || verifiedBoot == VerifiedBootState.RED
    }

    private fun detectHooking(): List<String> = buildList {
        HOOKING_CLASSES.forEach { className ->
            runCatching { Class.forName(className) }.onSuccess { add("class $className") }
        }
        HOOKING_PATHS.filter { File(it).exists() }.forEach { add("artifact at $it") }
        runCatching {
            val maps = File("/proc/self/maps")
            if (maps.canRead()) {
                maps.useLines { lines ->
                    if (lines.any { it.contains("frida", ignoreCase = true) || it.contains("xposed", ignoreCase = true) }) {
                        add("instrumentation library mapped")
                    }
                }
            }
        }
    }

    private fun installerOf(context: Context): String? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            context.packageManager.getInstallSourceInfo(context.packageName).installingPackageName
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getInstallerPackageName(context.packageName)
        }
    }.getOrNull()

    fun isInstalledFromPlay(context: Context): Boolean {
        val installer = installerOf(context) ?: return false
        return installer == "com.android.vending" || installer == "com.google.android.feedback"
    }

    internal fun systemProperty(name: String): String? = runCatching {
        val systemProperties = Class.forName("android.os.SystemProperties")
        val get = systemProperties.getMethod("get", String::class.java)
        get.invoke(null, name) as? String
    }.getOrNull()
}

/**
 * Real device access for [RootAccessProbe]. Reads system properties through
 * `android.os.SystemProperties` and, when asked, runs `su -c id` once.
 */
class AndroidRootEnvironment(
    private val suTimeoutMillis: Long = 4_000,
) : RootEnvironment {

    override fun exists(path: String): Boolean = runCatching { File(path).exists() }.getOrDefault(false)

    override fun isExecutable(path: String): Boolean = runCatching { File(path).canExecute() }.getOrDefault(false)

    override fun getProperty(name: String): String? = LocalIntegrityProbe.systemProperty(name)

    override fun runSu(command: String): String? = runCatching {
        val process = ProcessBuilder("su", "-c", command)
            .redirectErrorStream(true)
            .start()
        val finished = process.waitFor(suTimeoutMillis, java.util.concurrent.TimeUnit.MILLISECONDS)
        if (!finished) {
            process.destroyForcibly()
            return@runCatching null
        }
        val output = process.inputStream.bufferedReader().use { it.readText() }.trim()
        if (process.exitValue() == 0) output else null
    }.getOrNull()
}
