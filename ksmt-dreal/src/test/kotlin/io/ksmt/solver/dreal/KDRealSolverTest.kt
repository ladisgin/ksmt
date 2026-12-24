package io.ksmt.solver.dreal

import io.ksmt.KContext
import io.ksmt.expr.KExpr
import io.ksmt.sort.KBoolSort
import io.ksmt.solver.KSolver
import io.ksmt.solver.KSolverStatus
import io.ksmt.solver.KSolverUnsupportedFeatureException
import io.ksmt.solver.KSolverUnsupportedParameterException
import io.ksmt.solver.z3.KZ3Solver
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable
import java.nio.file.Files
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

class KDRealSolverTest {
    private val header = "delta-sat with delta = 1e-06"

    @Test
    fun interruptWhileCheckingAssumptionsIsPreserved() = KContext().use { ctx ->
        KDRealSolver(ctx, "/missing/dreal").use { solver ->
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
    fun onlyCompleteFiniteBoxesAreAccepted() = KContext().use { ctx ->
        val x = ctx.mkConst("original name", ctx.realSort)
        val y = ctx.mkConst("other", ctx.realSort)
        val query = DRealQuery("", mapOf("v0" to x.decl, "v1" to y.decl))
        fun read(text: String) = readDRealResult(query, 1e-6, text)
        val valid = "v1 : [-1e-05, 0]\nv0 : [1.25, 1.25]"
        val parsed = assertIs<KDRealResult.DeltaSat>(read("$header\n$valid\n"))
        assertEquals(1e-6, parsed.precision)
        assertEquals(KDRealInterval(1.25, 1.25), parsed.intervals[x.decl])
        assertEquals(KDRealInterval(-1e-5, 0.0), parsed.intervals[y.decl])
        assertEquals(KDRealResult.UnverifiedUnsat, read("unsat\n"))
        for (bad in listOf(
            "", "sat", "unknown", "delta-sat", "unsat\n$valid", "$header\n", "$header\nv0 : [0, 1]",
            "$header\n$valid\nv1 : [0,1]", "$header\n$valid\nunsat", "delta-sat with delta = 1\n$valid",
            "$header\n" + valid.replace("v1", "v2"), "$header\n" + valid.replace("v1", "v0")
        )) assertIs<KDRealResult.Unknown>(read(bad))
        for (bounds in listOf("2, 1", "1.0000000000000001, 1", "1e500, 1e501", "NaN, 1",
            "1e-600, 1", "1, +inf", "0, 1, 2", "")) {
            assertIs<KDRealResult.Unknown>(read("$header\nv0 : [$bounds]\nv1 : [1,2]"))
        }
        val rounded = readDRealResult(query, 1.234567891e-6, "delta-sat with delta = 1.23457e-06\n$valid")
        assertEquals(1.234567891e-6, assertIs<KDRealResult.DeltaSat>(rounded).precision)
    }

    @Test
    fun noModelOnTransportOrTranslationFailure() = KContext().use { ctx ->
        val solver = KDRealSolver(ctx, "/missing/ksmt-dreal")
        solver.use {
            assertEquals(KSolverStatus.UNKNOWN, it.check())
            assertTrue(it.reasonOfUnknown().contains("Cannot"))
            assertEquals(KDRealResult.Unknown("dReal timeout"), it.checkInterval(Duration.ZERO))
            it.assert(ctx.mkConst("bool", ctx.boolSort))
            assertIs<KDRealResult.Unknown>(it.checkInterval())
            assertTrue(it.reasonOfUnknown().contains("real variables"))
            assertFailsWith<KSolverUnsupportedFeatureException> { it.model() }
            assertFailsWith<KSolverUnsupportedFeatureException> { it.unsatCore() }
            assertFailsWith<KSolverUnsupportedFeatureException> { it.assertAndTrack(ctx.trueExpr) }
            assertFailsWith<IllegalArgumentException> { it.pop() }
            assertFailsWith<KSolverUnsupportedParameterException> { it.configure { setIntParameter("a", 1) } }
            for (delta in listOf(0.0, Double.NaN, Double.POSITIVE_INFINITY, -1.0)) {
                assertFailsWith<IllegalArgumentException> { it.configure { precision = delta } }
            }
        }
        assertFailsWith<IllegalStateException> { solver.checkInterval() }
        Unit
    }

    @Test
    fun nonzeroExitDiagnosticsAndTimeoutOverrideStdout() {
        if (java.io.File.separator != "/") return
        val script = Files.createTempFile("dreal process ", ".sh").toFile()
        try {
            assertTrue(script.setExecutable(true))
            KContext().use { ctx ->
                KDRealSolver(ctx, script.path).use { solver ->
                    for (command in listOf("exit 1", "echo warning >&2", "exec sleep 5")) {
                        script.writeText("#!/bin/sh\necho unsat\n$command\n")
                        assertIs<KDRealResult.Unknown>(solver.checkInterval(1.seconds))
                    }
                    assertEquals("dReal timeout", solver.reasonOfUnknown())
                }
            }
        } finally {
            script.delete()
        }
    }

    @Test
    fun verifierKeepsTheFormulaAndDistinguishesSameNameDeclarations() {
        if (java.io.File.separator != "/") return
        val script = Files.createTempFile("dreal unsat ", ".sh").toFile()
        try {
            script.writeText("#!/bin/sh\necho unsat\n")
            assertTrue(script.setExecutable(true))
            KContext().use { ctx ->
                with(ctx) {
                    val x = mkConst("x", realSort)
                    val product = mkArithMulNoSimplify(listOf(x, mkRealNum(0)))
                    KDRealSolver(ctx, script.path, ::KZ3Solver).use { solver ->
                        // Rebuilding with simplification would compare two representations
                        // of zero by object identity and turn this tautology into false.
                        solver.assert(product eq mkRealNum(0, 2))
                        assertEquals(KDRealResult.UnverifiedUnsat, solver.checkInterval(5.seconds))
                    }
                }
            }
            KContext(simplificationMode = KContext.SimplificationMode.NO_SIMPLIFY).use { ctx ->
                with(ctx) {
                    val x = mkFreshConst("x", realSort)
                    val y = mkConst(x.decl.name, realSort)
                    assertTrue(x.decl !== y.decl)
                    KDRealSolver(ctx, script.path, ::KZ3Solver).use { solver ->
                        solver.assert(x eq mkRealNum(1))
                        val feasible = listOf(y eq mkRealNum(2))
                        assertEquals(KDRealResult.UnverifiedUnsat, solver.checkInterval(5.seconds, feasible))
                        val impossible = listOf(x eq mkRealNum(2))
                        assertEquals(KDRealResult.Unsat, solver.checkInterval(5.seconds, impossible))
                    }
                }
            }
        } finally {
            script.delete()
        }
    }

    @Test
    fun verifierMustFinishWithinTheOriginalBudget() {
        if (java.io.File.separator != "/") return
        val script = Files.createTempFile("dreal verifier ", ".sh").toFile()
        try {
            script.writeText("#!/bin/sh\necho unsat\n")
            assertTrue(script.setExecutable(true))
            KContext().use { ctx ->
                var verifierRan = false
                val lateVerifier = object : KSolver<KDRealConfiguration> by KDRealSolver(ctx) {
                    override fun check(timeout: Duration): KSolverStatus {
                        verifierRan = true
                        Thread.sleep(timeout.inWholeMilliseconds + 20)
                        return KSolverStatus.UNSAT
                    }
                }
                KDRealSolver(ctx, script.path) { lateVerifier }.use { solver ->
                    solver.assert(ctx.falseExpr)
                    assertEquals(KSolverStatus.UNKNOWN, solver.check(1.seconds))
                    assertTrue(verifierRan)
                    assertEquals("dReal timeout", solver.reasonOfUnknown())
                }
            }
        } finally {
            script.delete()
        }
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "KSMT_DREAL_TEST_EXECUTABLE", matches = ".+")
    fun nativeSquareAndScopes() = KContext().use { ctx ->
        with(ctx) {
            val x = mkConst("input with spaces", realSort)
            KDRealSolver(ctx, System.getenv("KSMT_DREAL_TEST_EXECUTABLE"), ::KZ3Solver).use { solver ->
                solver.configure { setDoubleParameter("precision", 1e-6) }
                solver.assert(listOf(mkRealNum(1) le x, x le mkRealNum(2)))
                val possible = x * x eq mkRealNum(2)
                val impossible = x * x eq mkRealNum(5)
                val result = solver.checkInterval(5.seconds, listOf(possible))
                val box = assertIs<KDRealResult.DeltaSat>(result).intervals.getValue(x.decl)
                assertTrue(box.lower <= sqrt(2.0) && sqrt(2.0) <= box.upper)
                println("x*x=2 $box")
                assertEquals(KSolverStatus.UNKNOWN, solver.checkWithAssumptions(listOf(possible), 5.seconds))
                assertTrue(solver.reasonOfUnknown().startsWith("delta-sat"))
                solver.push()
                solver.assert(impossible)
                assertEquals(KDRealResult.Unsat, solver.checkInterval(5.seconds))
                assertEquals(KSolverStatus.UNSAT, solver.check(5.seconds))
                solver.pop()
                solver.assert(x eq mkRealNum(1))
                val point = assertIs<KDRealResult.DeltaSat>(solver.checkInterval(5.seconds))
                assertEquals(KDRealInterval(1.0, 1.0), point.intervals.getValue(x.decl))
                assertEquals(KSolverStatus.UNSAT, solver.checkWithAssumptions(listOf(possible), 5.seconds))
            }
        }
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "KSMT_DREAL_TEST_EXECUTABLE", matches = ".+")
    fun roundingInsideDRealMustNotRefuteAnExactSolution() {
        val executable = System.getenv("KSMT_DREAL_TEST_EXECUTABLE")
        KContext(simplificationMode = KContext.SimplificationMode.NO_SIMPLIFY).use { ctx ->
            with(ctx) {
                val x = mkConst("x", realSort)
                val big = mkRealNum(9007199254740992L)
                val one = mkRealNum(1)
                val feasible = listOf(x eq one, ((x + big) + one) eq mkRealNum(9007199254740994L))
                KZ3Solver(ctx).use { exact ->
                    exact.assert(feasible)
                    assertEquals(KSolverStatus.SAT, exact.check(5.seconds))
                }
                KDRealSolver(ctx, executable, ::KZ3Solver).use { solver ->
                    solver.assert(feasible)
                    // dReal 4.21.06.2 folds the constant part and prints unsat.
                    assertEquals(KSolverStatus.UNKNOWN, solver.check(5.seconds))
                }
                // The opposite rounding error can produce a spurious candidate at x = 2.
                KDRealSolver(ctx, executable, ::KZ3Solver).use { solver ->
                    solver.assert(listOf(x eq mkRealNum(2), feasible.last()))
                    val result = solver.check(5.seconds)
                    assertTrue(result == KSolverStatus.UNKNOWN || result == KSolverStatus.UNSAT)
                }
                KDRealSolver(ctx, executable).use { solver ->
                    solver.assert(listOf(one le x, x le mkRealNum(2), x * x eq mkRealNum(5)))
                    assertEquals(KDRealResult.UnverifiedUnsat, solver.checkInterval(5.seconds))
                    assertEquals(KSolverStatus.UNKNOWN, solver.check(5.seconds))
                }
            }
        }
    }
}
