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
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

class KCvc5RealSolverTest {
    @Test
    fun exportKeepsAUserVariableDistinctFromPi() =
        KContext(simplificationMode = KContext.SimplificationMode.NO_SIMPLIFY).use { ctx ->
            with(ctx) {
                val x = mkConst("real.pi", realSort)
                KCvc5RealSolver(ctx).use { solver ->
                    solver.assert(solver.trig.sin(x) lt solver.trig.pi)
                    val query = solver.toSmtLib()
                    assertContains(query, "(set-logic QF_NRAT)")
                    assertContains(query, "(declare-fun v0 () Real)")
                    assertContains(query, "(assert (< (sin v0) real.pi))")
                    assertFalse("(declare-fun real.pi " in query)
                }
            }
        }

    @Test
    @EnabledIfEnvironmentVariable(named = "KSMT_CVC5_EXECUTABLE", matches = ".+")
    fun readNegativeRationalNumerator() = KContext().use { ctx ->
        with(ctx) {
            val x = mkConst("x", realSort)
            val expected = mkRealNum(-3, 5)
            KCvc5RealSolver(ctx, System.getenv("KSMT_CVC5_EXECUTABLE")).use { solver ->
                solver.assert(x eq expected)
                assertEquals(KSolverStatus.SAT, solver.check(2.seconds))
                assertEquals(expected.toRealValue(), assertNotNull(solver.getRationalValue(x, 2.seconds)).toRealValue())
            }
        }
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "KSMT_CVC5_EXECUTABLE", matches = ".+")
    fun extractRationalAngleForStrictSineInequality() = KContext().use { ctx ->
        with(ctx) {
            val x = mkConst("angle in radians", realSort)
            KCvc5RealSolver(ctx, System.getenv("KSMT_CVC5_EXECUTABLE")).use { solver ->
                val half = mkRealNum(1, 2)
                val one = mkRealNum(1)
                solver.assert(listOf(x gt mkRealNum(0), x lt one, solver.trig.sin(x) gt half))
                assertEquals(KSolverStatus.SAT, solver.check(2.seconds))
                val angle = assertNotNull(solver.getRationalValue(x, 2.seconds)).toRealValue()
                // On the positive axis sin(x) <= x. The specific rational witness may vary.
                assertTrue(half.toRealValue() < angle && angle < one.toRealValue())
            }
        }
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "KSMT_CVC5_EXECUTABLE", matches = ".+")
    fun symbolicPiIsExactAndHasNoRationalModelValue() = KContext().use { ctx ->
        with(ctx) {
            val x = mkConst("x", realSort)
            KCvc5RealSolver(ctx, System.getenv("KSMT_CVC5_EXECUTABLE")).use { solver ->
                val trig = solver.trig
                solver.assert(x eq trig.pi)
                assertEquals(KSolverStatus.SAT, solver.check(2.seconds))
                assertNull(solver.getRationalValue(x, 2.seconds))
                val wrongSine = trig.sin(x / mkRealNum(2)) neq mkRealNum(1)
                val wrongCosine = trig.cos(x) neq mkRealNum(-1)
                val result = solver.checkWithAssumptions(listOf(wrongSine or wrongCosine), 2.seconds)
                assertEquals(KSolverStatus.UNSAT, result)
            }
        }
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "KSMT_CVC5_EXECUTABLE", matches = ".+")
    fun rotatingHeightCanTouchButCannotExceedTheUpperFace() = KContext().use { ctx ->
        with(ctx) {
            val degrees = mkConst("a", realSort)
            KCvc5RealSolver(ctx, System.getenv("KSMT_CVC5_EXECUTABLE")).use { solver ->
                val two = mkRealNum(2)
                val height = two + solver.trig.cosDegrees(degrees * two)
                val upperFace = mkRealNum(3)
                solver.assert(listOf(mkRealNum(-45) le degrees, degrees le mkRealNum(45)))
                solver.push()
                solver.assert(height gt upperFace)
                assertEquals(KSolverStatus.UNSAT, solver.check(2.seconds))
                solver.pop()
                solver.assert(degrees eq mkRealNum(0))
                solver.assert(height eq upperFace)
                assertEquals(KSolverStatus.SAT, solver.check(2.seconds))
            }
        }
    }
}
