package com.med.sleepmanager.device

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GameFreezerTest {
    private val path = "/sys/fs/cgroup/uid_10114/pid_21808"

    /** Minimal fake of the kernel state behind the privileged shell. */
    private class Device(
        var pid: Int? = 21808,
        val hasFreezer: Boolean = true,
        val writable: Boolean = true,
        val path: String
    ) {
        var frozen = false
        var stopped = false
        var reachable = true
        val commands = mutableListOf<String>()

        fun run(command: String): Result<String?> {
            commands += command
            if (!reachable) return Result.failure(IllegalStateException("gone"))
            return Result.success(
                when {
                    command.startsWith("pidof") -> pid?.toString()
                    command.startsWith("ls -d") -> path.takeIf { hasFreezer }
                    command.startsWith("echo") || command.startsWith("sleep") -> {
                        if (writable && command.startsWith("echo")) frozen = command.startsWith("echo 1")
                        if (pid == null) null else "frozen ${if (frozen) 1 else 0}"
                    }
                    command.startsWith("kill") -> {
                        stopped = command.startsWith("kill -STOP")
                        if (stopped) "State:\tT (stopped)" else "State:\tS (sleeping)"
                    }
                    else -> null
                }
            )
        }
    }

    private fun device(hasFreezer: Boolean = true, writable: Boolean = true) =
        Device(hasFreezer = hasFreezer, writable = writable, path = path)

    @Test fun freezesAndResumesThroughTheKernelFreezer() {
        val device = device()
        val freezer = GameFreezer(device::run)
        val game = freezer.locate("dev.eden.eden_emulator", 10114)!!
        assertEquals(path, game.freezerPath)
        assertTrue(freezer.freeze(game))
        assertTrue(device.frozen)
        assertEquals(GameResumeResult.RESUMED, freezer.resume(game))
        assertFalse(device.frozen)
    }

    @Test fun aPausedAppCanRespondAndIsPausedAgain() {
        val device = device()
        val freezer = GameFreezer(device::run)
        val game = freezer.locate("dev.eden.eden_emulator", 10114)!!
        freezer.letRespond(game)
        assertEquals(
            "echo 0 > $path/cgroup.freeze; sleep 0.2; echo 1 > $path/cgroup.freeze",
            device.commands.last()
        )
        freezer.letRespond(game.copy(freezerPath = null))
        assertEquals("kill -CONT 21808; sleep 0.2; kill -STOP 21808", device.commands.last())
    }

    @Test fun reportsAFreezerThatCannotBeWritten() {
        val freezer = GameFreezer(device(writable = false)::run)
        assertFalse(freezer.freeze(freezer.locate("dev.eden.eden_emulator", 10114)!!))
    }

    @Test fun fallsBackToASignalWithoutAFreezer() {
        val device = device(hasFreezer = false)
        val freezer = GameFreezer(device::run)
        val game = freezer.locate("dev.eden.eden_emulator", 10114)!!
        assertNull(game.freezerPath)
        assertTrue(freezer.freeze(game))
        assertEquals(GameResumeResult.RESUMED, freezer.resume(game))
        assertFalse(device.stopped)
    }

    @Test fun tellsWhenTheGameWasClosedDuringSleep() {
        val device = device()
        val freezer = GameFreezer(device::run)
        val game = freezer.locate("dev.eden.eden_emulator", 10114)!!
        device.pid = null
        assertEquals(GameResumeResult.CLOSED_DURING_SLEEP, freezer.resume(game))
    }

    @Test fun anUnreachableShellIsAFailureSoResumeIsRetried() {
        val device = device()
        val freezer = GameFreezer(device::run)
        val game = freezer.locate("dev.eden.eden_emulator", 10114)!!
        device.reachable = false
        assertEquals(GameResumeResult.FAILED, freezer.resume(game))
    }

    @Test fun unsafeNamesNeverReachTheShell() {
        val device = device()
        assertNull(GameFreezer(device::run).locate("a.b;reboot", 10114))
        assertTrue(device.commands.isEmpty())
    }

    @Test fun storedStateRoundTripsAndRejectsDamage() {
        val game = PausedGame("dev.eden.eden_emulator", 21808, path)
        assertEquals(game, PausedGame.decode(game.encode()))
        val signal = game.copy(freezerPath = null)
        assertEquals(signal, PausedGame.decode(signal.encode()))
        listOf("", "a.b|x|", "a.b|12|/data/x", "a b.c|12|", "a.b|0|").forEach {
            assertNull(it, PausedGame.decode(it))
        }
    }
}
