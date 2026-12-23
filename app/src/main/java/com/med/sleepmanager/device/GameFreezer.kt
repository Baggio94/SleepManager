package com.med.sleepmanager.device

import com.med.sleepmanager.rules.GamePauseRules

/** A process SleepManager paused, with what is needed to resume it. */
data class PausedGame(
    val packageName: String,
    val pid: Int,
    /** Kernel freezer directory, or null when the process was stopped by signal. */
    val freezerPath: String?
) {
    fun encode(): String = listOf(packageName, pid, freezerPath.orEmpty()).joinToString("|")

    companion object {
        private val FREEZER_PATH = Regex("/sys/fs/cgroup/(apps/)?uid_\\d+/pid_\\d+")

        fun isFreezerPath(value: String): Boolean = FREEZER_PATH.matches(value)

        /** Null when the stored value is damaged; it is never run as a command. */
        fun decode(value: String): PausedGame? {
            val parts = value.split('|')
            if (parts.size != 3) return null
            val pid = parts[1].toIntOrNull()?.takeIf { it > 1 } ?: return null
            val path = parts[2].ifEmpty { null }
            if (!GamePauseRules.isSafePackageName(parts[0])) return null
            if (path != null && !isFreezerPath(path)) return null
            return PausedGame(parts[0], pid, path)
        }
    }
}

enum class GameResumeResult { RESUMED, CLOSED_DURING_SLEEP, FAILED }

/**
 * Pauses and resumes one app process through a privileged shell.
 *
 * The kernel freezer is used directly instead of `am freeze`: that command
 * does not exist on Android 13, and on Android 14 and 15 the system may undo
 * it a few seconds later. SIGSTOP is the fallback when it is not writable.
 *
 * Some devices only return the first line of a command, so every command
 * here prints a single line.
 */
class GameFreezer(private val execute: (String) -> Result<String?>) {

    fun focusedPackages(): List<String> =
        GamePauseRules.focusedPackages(
            run("dumpsys window | grep -o 'mFocusedApp=[^}]*' | tr '\\n' ' '")
        )

    /** Finds the running process without changing it. */
    fun locate(packageName: String, uid: Int): PausedGame? {
        if (!GamePauseRules.isSafePackageName(packageName) || uid <= 0) return null
        val pid = pidOf(packageName) ?: return null
        val path =
            run(
                "ls -d /sys/fs/cgroup/uid_$uid/pid_$pid " +
                    "/sys/fs/cgroup/apps/uid_$uid/pid_$pid 2>/dev/null"
            )
                ?.lineSequence()
                ?.map(String::trim)
                ?.firstOrNull(PausedGame::isFreezerPath)
        return PausedGame(packageName, pid, path)
    }

    fun freeze(game: PausedGame): Boolean =
        if (game.freezerPath != null) {
            run(
                "echo 1 > ${game.freezerPath}/cgroup.freeze; sleep 0.3; " +
                    "grep frozen ${game.freezerPath}/cgroup.events"
            ) == "frozen 1"
        } else {
            run("kill -STOP ${game.pid}; sleep 0.2; grep State /proc/${game.pid}/status")
                ?.contains("T (stopped)") == true
        }

    /**
     * Lets a paused app run for a moment, then pauses it again.
     *
     * Android still sends broadcasts to a paused app and closes it as "not
     * responding" after 10 to 60 seconds without an answer.
     */
    fun letRespond(game: PausedGame) {
        if (game.freezerPath != null) {
            val file = "${game.freezerPath}/cgroup.freeze"
            run("echo 0 > $file; sleep $RESPONSE_SECONDS; echo 1 > $file")
        } else {
            run("kill -CONT ${game.pid}; sleep $RESPONSE_SECONDS; kill -STOP ${game.pid}")
        }
    }

    fun resume(game: PausedGame): GameResumeResult {
        val stillPaused =
            if (game.freezerPath != null) {
                val events = "${game.freezerPath}/cgroup.events"
                run("echo 0 > ${game.freezerPath}/cgroup.freeze; grep frozen $events") == "frozen 1" &&
                    run("sleep 0.1; grep frozen $events") == "frozen 1"
            } else {
                run("kill -CONT ${game.pid}; sleep 0.1; grep State /proc/${game.pid}/status")
                    ?.contains("T (stopped)") == true
            }
        if (stillPaused) return GameResumeResult.FAILED

        val current = execute("pidof -s ${game.packageName}")
        return when {
            current.isFailure -> GameResumeResult.FAILED
            current.getOrNull()?.trim()?.toIntOrNull() == game.pid -> GameResumeResult.RESUMED
            else -> GameResumeResult.CLOSED_DURING_SLEEP
        }
    }

    /** True while any app keeps an audio output open, which blocks deep sleep. */
    fun audioKeepsDeviceAwake(): Boolean? =
        run("dumpsys power | grep -c \"PARTIAL_WAKE_LOCK.*'AudioMix'\"")
            ?.toIntOrNull()
            ?.let { it > 0 }

    private fun pidOf(packageName: String): Int? =
        run("pidof -s $packageName")?.toIntOrNull()?.takeIf { it > 1 }

    private fun run(command: String): String? =
        execute(command).getOrNull()?.trim()?.ifEmpty { null }

    private companion object {
        /** Enough to answer broadcasts; audio only rarely reopens, for seconds. */
        const val RESPONSE_SECONDS = "0.2"
    }
}
