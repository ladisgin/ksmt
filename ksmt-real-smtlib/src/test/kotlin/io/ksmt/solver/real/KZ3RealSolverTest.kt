package io.ksmt.solver.real

import io.ksmt.KContext
import io.ksmt.solver.KSolverStatus
import io.ksmt.utils.ArithUtils.toRealValue
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

class KZ3RealSolverTest {
    @Test
    fun exportRequestsTranscendentalSupportAndReservesPi() =
        KContext(simplificationMode = KContext.SimplificationMode.NO_SIMPLIFY).use { ctx ->
            with(ctx) {
                val x = mkConst("pi", realSort)
                KZ3RealSolver(ctx).use { solver ->
                    solver.assert(solver.trig.sin(x) lt solver.trig.pi)
                    val query = solver.toSmtLib()
                    assertContains(query, "(set-logic ALL)")
                    assertContains(query, "(set-option :smt.arith.nl.transcendental true)")
                    assertContains(query, "(declare-fun v0 () Real)")
                    assertContains(query, "(assert (< (sin v0) pi))")
                    assertFalse("(declare-fun pi " in query)
                }
            }
        }

    @Test
    @EnabledIfEnvironmentVariable(named = "KSMT_Z3_EXECUTABLE", matches = ".+")
    fun symbolicSineAndCosineCannotExceedOne() = KContext().use { ctx ->
        with(ctx) {
            val x = mkConst("radians", realSort)
            KZ3RealSolver(ctx, System.getenv("KSMT_Z3_EXECUTABLE")).use { solver ->
                val one = mkRealNum(1)
                solver.assert((solver.trig.sin(x) gt one) or (solver.trig.cos(x) gt one))
                assertEquals(KSolverStatus.UNSAT, solver.check(2.seconds))
                assertEquals(KSolverStatus.UNSAT, solver.rawStatus)
            }
        }
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "KSMT_Z3_EXECUTABLE", matches = ".+")
    fun readCandidateAndKeepOrdinarySatAfterPop() = KContext().use { ctx ->
        with(ctx) {
            val angle = mkConst("angle", realSort)
            KZ3RealSolver(ctx, System.getenv("KSMT_Z3_EXECUTABLE")).use { solver ->
                val ninety = mkRealNum(90)
                solver.assert(angle eq ninety)
                solver.push()
                solver.assert(solver.trig.sinDegrees(angle) gt mkRealNum(1, 2))
                assertEquals(KSolverStatus.UNKNOWN, solver.check(2.seconds))
                assertEquals(KSolverStatus.SAT, solver.rawStatus)
                val candidate = assertNotNull(solver.getRationalValue(angle, 2.seconds))
                assertEquals(ninety.toRealValue(), candidate.toRealValue())
                solver.pop()
                assertEquals(KSolverStatus.SAT, solver.check(2.seconds))
                val assumption = solver.trig.pi gt mkRealNum(3)
                assertEquals(KSolverStatus.UNKNOWN, solver.checkWithAssumptions(listOf(assumption), 2.seconds))
                assertEquals(KSolverStatus.SAT, solver.rawStatus)
                assertEquals(KSolverStatus.SAT, solver.check(2.seconds))
            }
        }
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "KSMT_Z3_EXECUTABLE", matches = ".+")
    fun roundingSineToAFiniteDecimalCannotEstablishEquality() = KContext().use { ctx ->
        with(ctx) {
            val x = mkConst("x", realSort)
            val rounded = mkRealNum(1682941969615793L, 2000000000000000L)
            // Alternating series through -1/19! gives a strict lower bound for sin(1).
            val lower = mkRealNum(102360822438075317L, 121645100408832000L)
            assertTrue(rounded.toRealValue() < lower.toRealValue())
            KZ3RealSolver(ctx, System.getenv("KSMT_Z3_EXECUTABLE")).use { solver ->
                solver.assert(listOf(x eq mkRealNum(1), solver.trig.sin(x) eq rounded))
                val status = solver.check(2.seconds)
                // Z3 5.3.2 returns SAT. A newer engine may refute this query or decline it.
                when (assertNotNull(solver.rawStatus)) {
                    KSolverStatus.SAT, KSolverStatus.UNKNOWN -> assertEquals(KSolverStatus.UNKNOWN, status)
                    KSolverStatus.UNSAT -> assertEquals(KSolverStatus.UNSAT, status)
                }
            }
        }
    }
}
