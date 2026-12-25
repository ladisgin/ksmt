package io.ksmt.solver.real

import io.ksmt.KContext
import io.ksmt.expr.KExpr
import io.ksmt.solver.KSolverStatus
import io.ksmt.solver.KSolverUnsupportedFeatureException
import io.ksmt.solver.KSolverUnsupportedParameterException
import io.ksmt.solver.KTheory
import io.ksmt.sort.KRealSort
import java.math.BigInteger
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.time.Duration

internal fun KContext.testSolver(
    executable: String = "/missing/ksmt-real",
    arguments: List<String> = emptyList(),
    trustSat: Boolean = true
) = KRealSmtSolver(this, executable, KRealTrig(this), RealDialect("ALL", "pi", arguments, trustTranscendentalSat = trustSat))

class RealQueryTest {
    private fun queryTest(block: KContext.() -> Unit) {
        KContext(simplificationMode = KContext.SimplificationMode.NO_SIMPLIFY).use { it.block() }
    }

    @Test
    fun exactDegreesNonBinaryFractionsAndVariableNames() = queryTest {
        val x = mkConst("pi)\n(check-sat)", realSort)
        testSolver().use { solver ->
            val trig = solver.trig
            assertSame(trig.sin(x), trig.sin(x))
            val tiny = mkRealNum(mkIntNum(1), mkIntNum(BigInteger.ONE.shiftLeft(1074)))
            solver.assert(listOf(
                trig.sinDegrees(x) ge mkRealNum(2, -6),
                trig.cosDegrees(x) le mkRealNum(-8, -8),
                x + mkRealNum(9007199254740993L) gt tiny
            ))
            val script = solver.toSmtLib()
            assertContains(script, "(assert (>= (sin (/ (* v0 pi) 180)) (- (/ 1 3))))")
            assertContains(script, "(assert (<= (cos (/ (* v0 pi) 180)) 1))")
            assertContains(script, "(+ v0 9007199254740993) (/ 1 ${BigInteger.ONE.shiftLeft(1074)})")
            assertEquals(1, script.lines().count { it == "(check-sat)" })
            assertFalse(x.decl.name in script)
        }
    }

    @Test
    fun interningFollowsTheContextModes() {
        for (mode in KContext.AstManagementMode.values()) {
            for (operation in KContext.OperationMode.values()) {
                KContext(astManagementMode = mode, operationMode = operation).use { ctx ->
                    val trig = KRealTrig(ctx)
                    val other = KRealTrig(ctx)
                    val x = ctx.mkConst("x", ctx.realSort)
                    assertSame(trig.cos(x), trig.cos(x))
                    assertSame(trig.pi, other.pi)
                    assertSame(trig.sin(x), other.sin(x))
                    assertSame(trig.cosDegrees(x), other.cosDegrees(x))
                    assertFalse(trig.cos(x) === trig.sin(x))
                }
            }
        }
    }

    @Test
    fun numeralBudgetCountsMagnitudeForBothSigns() = queryTest {
        val x = mkConst("x", realSort)
        val limit = BigInteger.ONE.shiftLeft(4096)
        fun encode(n: BigInteger, d: BigInteger) = testSolver().use { solver ->
            solver.assert(x eq mkRealNum(mkIntNum(n), mkIntNum(d)))
            solver.toSmtLib()
        }
        for (sign in listOf(BigInteger.ONE, -BigInteger.ONE)) {
            val fits = sign * (limit - BigInteger.ONE)
            val oversized = sign * limit
            encode(fits, BigInteger.ONE)
            encode(BigInteger.ONE, fits)
            assertFailsWith<KSolverUnsupportedFeatureException> { encode(oversized, BigInteger.ONE) }
            assertFailsWith<KSolverUnsupportedFeatureException> { encode(BigInteger.ONE, oversized) }
        }
    }

    @Test
    fun scopesAndBooleanTerms() = queryTest {
        val p = mkConst("flag", boolSort)
        val x = mkConst("x", realSort)
        testSolver().use { solver ->
            solver.assert(mkImplies(p, mkIte(p, x, -x) eq mkRealNum(1)))
            val base = solver.toSmtLib()
            assertContains(base, "(declare-fun v0 () Bool)")
            assertContains(base, "(assert (=> v0 (= (ite v0 v1 (- v1)) 1)))")
            solver.push()
            solver.assert(mkAnd(emptyList()))
            solver.push()
            solver.assert(mkArithSubNoSimplify(listOf(x)) gt mkRealNum(0))
            assertContains(solver.toSmtLib(), "(assert true)\n(assert (> v1 0))")
            solver.pop(2u)
            assertEquals(base, solver.toSmtLib())
            assertFailsWith<IllegalArgumentException> { solver.pop() }
        }
    }

    @Test
    fun unsupportedOperationsAreNeverSilentlyReinterpreted() = queryTest {
        val x = mkConst("x", realSort)
        val fakeSin = mkFuncDecl("sin", realSort, listOf(realSort)).apply(listOf(x))
        val zero = mkRealNum(0)
        val bad = listOf(
            fakeSin eq x, (x / zero) gt x, (x / x) gt x, x eq mkRealNum(1, 0),
            x.power(x) gt x, mkConst("n", intSort) eq mkIntNum(1)
        )
        testSolver().use { solver ->
            for (formula in bad) {
                solver.push()
                solver.assert(formula)
                assertFailsWith<KSolverUnsupportedFeatureException> { solver.toSmtLib() }
                assertEquals(KSolverStatus.UNKNOWN, solver.check())
                solver.pop()
            }
            assertFailsWith<KSolverUnsupportedFeatureException> { solver.model() }
            assertFailsWith<KSolverUnsupportedFeatureException> { solver.unsatCore() }
            assertFailsWith<KSolverUnsupportedFeatureException> { solver.assertAndTrack(trueExpr) }
        }
    }

    @Test
    fun foreignContextsClosedSolversAndUnsupportedConfiguration() = queryTest {
        val solver = testSolver()
        KContext().use { other ->
            assertFalse(solver.trig.pi === KRealTrig(other).pi)
            assertFailsWith<IllegalArgumentException> { solver.trig.cos(other.mkRealNum(1)) }
            assertFailsWith<IllegalArgumentException> { solver.assert(other.trueExpr) }
            assertFailsWith<IllegalArgumentException> { solver.checkWithAssumptions(listOf(other.trueExpr)) }
        }
        solver.configure { optimizeForTheories(setOf(KTheory.NRA)) }
        assertFailsWith<KSolverUnsupportedParameterException> { solver.configure { setIntParameter("x", 1) } }
        assertFailsWith<KSolverUnsupportedParameterException> { solver.configure { optimizeForTheories(null, true) } }
        assertEquals(KSolverStatus.UNKNOWN, solver.check(Duration.ZERO))
        assertContains(solver.reasonOfUnknown(), "timeout")
        solver.push()
        assertNull(solver.rawStatus)
        assertFailsWith<IllegalStateException> { solver.reasonOfUnknown() }
        assertEquals(KSolverStatus.UNKNOWN, solver.check())
        solver.close()
        assertFailsWith<IllegalStateException> { solver.check() }
    }

    @Test
    fun rejectDeepAndExponentiallyExpandedTerms() = queryTest {
        val x = mkConst("x", realSort)
        testSolver().use { solver ->
            var deep: KExpr<KRealSort> = x
            repeat(140) { deep = solver.trig.cos(deep) }
            solver.push()
            solver.assert(deep gt x)
            assertFailsWith<KSolverUnsupportedFeatureException> { solver.toSmtLib() }
            solver.pop()
            var shared: KExpr<KRealSort> = x
            repeat(30) { shared += shared }
            solver.assert(shared gt x)
            assertFailsWith<KSolverUnsupportedFeatureException> { solver.toSmtLib() }
        }
    }
}
