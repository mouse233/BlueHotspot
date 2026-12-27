package io.github.mouse233.bluehotspot.server.tethering

import android.os.Process
import be.mygod.librootkotlinx.RootCommand
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.parcelize.Parcelize

/** VPN Hotspot 2.19.1 handles Wi-Fi sharing in its own foreground service. */
@Parcelize
internal class RootVpnHotspotCommand(
    private val operation: Int,
    private val downstream: String,
) : RootCommand<RootTetheringResult> {
    override suspend fun execute(): RootTetheringResult = withContext(Dispatchers.IO) {
        val uid = Process.myUid()
        if (uid != 0) return@withContext RootTetheringResult(TetheringBackendResult.ERROR_NOT_ROOT, uid)
        val request = serviceRequest(operation, downstream)
        val enabled = operation == ENABLE
        val active = isActive()
        if (request != null && active != enabled) {
            val response = runCommand(*request.toTypedArray())
            check(response.lineSequence().none { it.startsWith("Error:") }) { response }
            // The service queues the change. Wait for it to commit or remove this interface.
            repeat(24) {
                delay(150)
                if (isActive() == enabled) return@withContext RootTetheringResult(if (enabled) ON else OFF, uid)
            }
            return@withContext RootTetheringResult(FAILED, uid)
        }
        RootTetheringResult(if (active) ON else OFF, uid)
    }

    private fun isActive(): Boolean =
        hasDownstream(runCommand("/system/bin/ip", "-4", "rule", "show"), downstream)

    private fun runCommand(vararg args: String): String {
        val child = ProcessBuilder("/system/bin/timeout", "4", *args).redirectErrorStream(true).start()
        try {
            val output = child.inputStream.bufferedReader().use { it.readText() }
            check(child.waitFor() == 0) { "VPN Hotspot command failed: $output" }
            return output
        } finally {
            child.destroy()
        }
    }

    companion object {
        const val SERVICE = "be.mygod.vpnhotspot/.TetheringService"
        const val QUERY = 0
        const val ENABLE = 1
        const val DISABLE = 2
        const val ON = 1001
        const val OFF = 1002
        const val FAILED = -1

        fun serviceRequest(operation: Int, downstream: String): List<String>? {
            require(downstream.matches(Regex("[a-zA-Z0-9][a-zA-Z0-9_.-]{0,14}")))
            val extra = when (operation) {
                QUERY -> return null
                ENABLE -> listOf("--esa", "interface.add", downstream)
                DISABLE -> listOf("--es", "interface.remove", downstream)
                else -> error("Unknown VPN Hotspot operation")
            }
            return listOf(
                "/system/bin/cmd", "activity", "start-foreground-service", "--user", "current",
                "-n", SERVICE,
            ) + extra
        }

        // VPN Hotspot's Routing.commit installs this guard for every managed downstream,
        // even when the VPN upstream changes. Read it without editing any routing rules.
        private val downstreamRule = Regex("""17980:\s+from all iif (\S+) unreachable""")

        fun hasDownstream(rules: String, downstream: String): Boolean = rules.lineSequence().any {
            downstreamRule.matchEntire(it.trim())?.groupValues?.get(1) == downstream
        }
    }
}
