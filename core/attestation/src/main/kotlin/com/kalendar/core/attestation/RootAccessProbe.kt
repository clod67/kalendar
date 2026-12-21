package com.kalendar.core.attestation

/**
 * Root evidence. All system access goes through [RootEnvironment] so the detection logic stays
 * unit-testable and never touches the network.
 */
data class RootReport(
    val suGranted: Boolean = false,
    val suBinaries: List<String> = emptyList(),
    val indicators: List<String> = emptyList(),
    val suCommandOutput: String? = null,
) {
    val hasRootArtifacts: Boolean get() = suBinaries.isNotEmpty() || indicators.isNotEmpty()

    val hasRootAccess: Boolean get() = suGranted

    val details: List<String>
        get() = buildList {
            suBinaries.forEach { add("su binary at $it") }
            addAll(indicators)
            suCommandOutput?.trim()?.takeIf { it.isNotEmpty() }?.let { add("su -c id -> $it") }
        }
}

interface RootEnvironment {
    fun exists(path: String): Boolean
    fun isExecutable(path: String): Boolean
    fun getProperty(name: String): String?
    fun runSu(command: String): String?
}

object RootAccessProbe {

    val SU_PATHS: List<String> = listOf(
        "/system/bin/su",
        "/system/xbin/su",
        "/sbin/su",
        "/su/bin/su",
        "/system/sd/xbin/su",
        "/system/bin/failsafe/su",
        "/data/local/su",
        "/data/local/bin/su",
        "/data/local/xbin/su",
        "/system/xbin/daemonsu",
        "/magisk/.core/bin/su",
    )

    val MAGISK_PATHS: List<String> = listOf(
        "/sbin/.magisk",
        "/data/adb/magisk",
        "/data/adb/magisk.db",
        "/data/adb/modules",
        "/debug_ramdisk/.magisk",
    )

    val BUSYBOX_PATHS: List<String> = listOf(
        "/system/xbin/busybox",
        "/system/bin/busybox",
        "/data/local/busybox",
    )

    private val ROOT_PROPERTIES: Map<String, String> = mapOf(
        "ro.debuggable" to "1",
        "ro.secure" to "0",
        "service.adb.root" to "1",
    )

    /**
     * @param executeSu whether to ask for root by running `su -c id`. This shows the superuser
     *   prompt on rooted devices, so callers trigger it from an explicit user action.
     * @param forceSuExecution run the su command even when no artifacts were found.
     */
    fun probe(
        environment: RootEnvironment,
        executeSu: Boolean = true,
        forceSuExecution: Boolean = false,
    ): RootReport {
        val suBinaries = SU_PATHS.filter { environment.exists(it) && environment.isExecutable(it) }
        val indicators = buildList {
            MAGISK_PATHS.filter { environment.exists(it) }.forEach { add("magisk artifact at $it") }
            BUSYBOX_PATHS.filter { environment.exists(it) }.forEach { add("busybox at $it") }
            ROOT_PROPERTIES.forEach { (name, expected) ->
                if (environment.getProperty(name) == expected) add("$name=$expected")
            }
            if (environment.getProperty("ro.build.selinux") == "0") add("SELinux disabled")
        }

        val shouldRunSu = executeSu && (forceSuExecution || suBinaries.isNotEmpty() || indicators.isNotEmpty())
        val output = if (shouldRunSu) environment.runSu("id") else null
        val granted = output?.contains("uid=0") == true

        return RootReport(
            suGranted = granted,
            suBinaries = suBinaries,
            indicators = indicators,
            suCommandOutput = output,
        )
    }
}
