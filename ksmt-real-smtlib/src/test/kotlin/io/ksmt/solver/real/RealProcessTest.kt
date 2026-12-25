package io.ksmt.solver.real

import io.ksmt.KContext
import io.ksmt.expr.KExpr
import io.ksmt.sort.KBoolSort
import io.ksmt.solver.KSolverStatus
import io.ksmt.utils.ArithUtils.toRealValue
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.condition.EnabledForJreRange
import org.junit.jupiter.api.condition.EnabledOnOs
import org.junit.jupiter.api.condition.JRE
import org.junit.jupiter.api.condition.OS
import java.nio.file.Files
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

class RealProcessTest {
    @Test
    fun interruptWhileCheckingAssumptionsIsPreserved() = KContext().use { ctx ->
        ctx.testSolver().use { solver ->
            val assumptions = object : AbstractList<KExpr<KBoolSort>>() {
                override val size = 1
                private var first = true
                override fun get(index: Int): KExpr<KBoolSort> {
                    if (first) solver.interrupt()
                    first = false
                    return ctx.trueExpr
                }
            }
            assertEquals(KSolverStatus.UNKNOWN, solver.checkWithAssumptions(assumptions, 1.seconds))
            assertTrue("interrupted" in solver.reasonOfUnknown())
        }
    }

    @Test
    fun acceptOnlyOneExactRationalBinding() = KContext().use { ctx ->
        fun value(term: String) = parseRealValue(ctx, "sat\n((v0 $term))", "v0")
        for (term in listOf("(- (/ 2 6))", "(- (/ 1.0 3.0))", "(/ (- 1) 3)")) {
            assertEquals(ctx.mkRealNum(-1, 3).toRealValue(), assertNotNull(value(term)).toRealValue())
        }
        assertEquals(ctx.mkRealNum(1, 8).toRealValue(), assertNotNull(value("0.125")).toRealValue())
        for (term in listOf("real.pi", "(/ 1 0)", "(sin 90.0)", "0.125?", "1) (v1 0", "NaN", "x")) {
            assertNull(value(term))
        }
        assertNull(parseRealValue(ctx, "sat\n((v0 0))", "v1"))
        assertNull(parseRealValue(ctx, "unknown\n((v0 0))", "v0"))
    }

    @Test
    @Timeout(2)
    fun truncatedBindingWithLongWhitespaceIsRejectedPromptly() = KContext().use { ctx ->
        val spaces = " ".repeat(3072)
        assertNull(parseRealValue(ctx, "sat\n((v0" + spaces + "!", "v0"))
        assertNull(parseRealValue(ctx, "sat\n((v0 1" + spaces + "!))", "v0"))
        assertEquals(ctx.mkRealNum(1), parseRealValue(ctx, "sat\n((v0" + spaces + "1" + spaces + "))", "v0"))
    }

    @Test
    @EnabledOnOs(OS.LINUX, OS.MAC)
    fun diagnosticOrMultipleAnswersCannotProveAnything() = KContext().use { ctx ->
        for (command in listOf(
            "echo '(error bad)'; echo sat", "echo unsat; echo sat", "echo unsat; exit 1",
            "echo warning >&2; echo sat", "echo delta-sat", "echo unknown", "exit 0"
        )) {
            ctx.testSolver("/bin/sh", listOf("-c", command)).use { solver ->
                assertEquals(KSolverStatus.UNKNOWN, solver.check(2.seconds), command)
                assertNull(solver.getRationalValue(ctx.mkConst("x", ctx.realSort), 2.seconds))
            }
        }
    }

    @Test
    @EnabledOnOs(OS.LINUX, OS.MAC)
    fun candidateReplayRetainsAssumptionsAndIsInvalidatedByMutation() = KContext().use { ctx ->
        val command = """
            input=$(/bin/cat)
            echo sat
            case "${'$'}input" in
              *"(assert "*" (sin v0)"*"(get-value (v0))"*) echo '((v0 (/ 1 2)))' ;;
            esac
        """.trimIndent()
        ctx.testSolver("/bin/sh", listOf("-c", command), trustSat = false).use { solver ->
            with(ctx) {
                val x = mkConst("x", realSort)
                val assumption = solver.trig.sin(x) eq mkRealNum(1)
                val result = solver.checkWithAssumptions(listOf(assumption), 2.seconds)
                assertEquals(KSolverStatus.UNKNOWN, result)
                assertEquals(KSolverStatus.SAT, solver.rawStatus)
                assertContains(solver.reasonOfUnknown(), "validation")
                assertEquals(mkRealNum(1, 2).toRealValue(), assertNotNull(solver.getRationalValue(x, 2.seconds)).toRealValue())
                solver.push()
                assertNull(solver.getRationalValue(x, 2.seconds))
                assertEquals(KSolverStatus.SAT, solver.check(2.seconds))
            }
        }
    }

    @Test
    @EnabledOnOs(OS.LINUX, OS.MAC)
    @EnabledForJreRange(min = JRE.JAVA_9)
    fun timeoutAndInterruptStopChildrenOfAWaitingLauncher() = KContext().use { ctx ->
        val dir = Files.createTempDirectory("ksmt-launcher-").toFile()
        val pidFile = dir.resolve("pid")
        val executor = Executors.newSingleThreadExecutor()
        try {
            // Record the actual grandchild. Killing both shells alone must not pass this test.
            val script = """(/bin/sleep 10 & echo $! > "$1"; wait) & wait"""
            val args = listOf("-c", script, "sh", pidFile.absolutePath)
            ctx.testSolver("/bin/sh", args).use { solver ->
                assertEquals(KSolverStatus.UNKNOWN, solver.check(500.milliseconds))
                assertContains(solver.reasonOfUnknown(), "timeout")
                val timedOutPid = pidFile.readText().trim().toLong()
                ProcessHandle.of(timedOutPid).ifPresent { it.onExit().get(2, TimeUnit.SECONDS) }
                assertTrue(pidFile.delete())

                val result = executor.submit<KSolverStatus> { solver.check(5.seconds) }
                val start = System.nanoTime()
                while (pidFile.length() == 0L && System.nanoTime() - start < TimeUnit.SECONDS.toNanos(2)) Thread.sleep(5)
                val child = ProcessHandle.of(pidFile.readText().trim().toLong()).get()
                assertTrue(child.isAlive)
                solver.interrupt()
                assertEquals(KSolverStatus.UNKNOWN, result.get(2, TimeUnit.SECONDS))
                assertContains(solver.reasonOfUnknown(), "interrupted")
                child.onExit().get(2, TimeUnit.SECONDS)
                assertFalse(child.isAlive)
            }
        } finally {
            executor.shutdownNow()
            dir.deleteRecursively()
        }
    }

    @Test
    @EnabledOnOs(OS.LINUX, OS.MAC)
    fun timeoutAndInterruptStopAnUnresponsiveExecutable() = KContext().use { ctx ->
        val dir = Files.createTempDirectory("ksmt-interrupt-").toFile()
        val started = dir.resolve("started")
        val executor = Executors.newSingleThreadExecutor()
        try {
            val script = """echo running > "$1"; exec /bin/sleep 20"""
            ctx.testSolver("/bin/sh", listOf("-c", script, "sh", started.absolutePath)).use { solver ->
                assertEquals(KSolverStatus.UNKNOWN, solver.check(80.milliseconds))
                assertContains(solver.reasonOfUnknown(), "timeout")
                started.delete()
                val result = executor.submit<KSolverStatus> { solver.check(10.seconds) }
                val start = System.nanoTime()
                while (!started.exists() && System.nanoTime() - start < TimeUnit.SECONDS.toNanos(3)) Thread.sleep(5)
                assertTrue(started.exists())
                solver.interrupt()
                assertEquals(KSolverStatus.UNKNOWN, result.get(2, TimeUnit.SECONDS))
                assertContains(solver.reasonOfUnknown(), "interrupted")
            }
        } finally {
            executor.shutdownNow()
            dir.deleteRecursively()
        }
    }
}
