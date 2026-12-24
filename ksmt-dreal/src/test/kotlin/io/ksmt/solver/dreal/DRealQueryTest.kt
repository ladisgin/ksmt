package io.ksmt.solver.dreal

import io.ksmt.KContext
import io.ksmt.expr.KExpr
import io.ksmt.solver.KSolverUnsupportedFeatureException
import io.ksmt.sort.KBoolSort
import io.ksmt.sort.KRealSort
import java.math.BigDecimal
import java.math.BigInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame
import kotlin.test.assertTrue

class DRealQueryTest {
    private fun queryTest(block: KContext.() -> Unit) {
        val ctx = KContext(simplificationMode = KContext.SimplificationMode.NO_SIMPLIFY)
        try {
            ctx.block()
        } finally {
            ctx.close()
        }
    }

    @Test
    fun boundedSquareUsesOnlyLocalNames() = queryTest {
        val x = mkConst("x)\n(exit)\n;(", realSort)
        val y = mkConst("v0", realSort)
        val two = mkRealNum(2)
        val query = buildDRealQuery(this, listOf(mkRealNum(1) le x, x le two, x * x eq two, y eq x))
        assertEquals(
            """
            (set-logic QF_NRA)
            (declare-fun v0 () Real)
            (declare-fun v1 () Real)
            (assert (<= 1.0 v0))
            (assert (<= v0 2.0))
            (assert (= (* v0 v0) 2.0))
            (assert (= v1 v0))
            (check-sat)
            (exit)
            """.trimIndent() + "\n",
            query.smt
        )
        assertEquals(2, query.variables.size)
        assertSame(x.decl, query.variables["v0"])
        assertSame(y.decl, query.variables["v1"])
    }

    @Test
    fun arithmeticAndBooleanOperators() = queryTest {
        val x = mkConst("x", realSort)
        val y = mkConst("y", realSort)
        val half = mkRealNum(2, 4)
        val lhs = mkAnd((x - y) ge mkRealNum(-1), y gt (x / mkRealNum(2)))
        val rhs = mkOr(mkNot(x lt -y), (x + half) eq y)
        val query = buildDRealQuery(this, listOf(mkImplies(lhs, rhs), mkXor(trueExpr, falseExpr)))
        assertTrue("(and (>= (- v0 v1) (- 1.0)) (> v1 (/ v0 2.0)))" in query.smt)
        assertTrue("(or (not (< v0 (- v1))) (= (+ v0 0.5) v1))" in query.smt)
        assertTrue("(assert (=> " in query.smt)
        assertTrue("(assert (xor true false))" in query.smt)
    }

    @Test
    fun emptyAndSingletonOperationsRetainKsmtSemantics() = queryTest {
        val x = mkConst("x", realSort)
        val lhs = mkArithSubNoSimplify(listOf(x))
        val rhs = mkArithMulNoSimplify(listOf(x))
        val query = buildDRealQuery(this, listOf(mkAnd(emptyList()), mkOr(emptyList()), lhs eq rhs))
        assertTrue("(assert true)\n(assert false)\n(assert (= v0 v0))" in query.smt)
    }

    @Test
    fun exactDecimalsSurviveLargeAndFractionalInputs() = queryTest {
        val x = mkConst("x", realSort)
        val binary = BigDecimal(0.1)
        val tenth = mkRealNum(mkIntNum(binary.unscaledValue()), mkIntNum(BigInteger.TEN.pow(binary.scale())))
        val large = BigInteger.ONE.shiftLeft(65)
        val tiny = BigInteger.ONE.shiftLeft(1074)
        val query = buildDRealQuery(this, listOf(
            x le tenth, x ge mkRealNum(mkIntNum(large)), x gt mkRealNum(mkIntNum(1), mkIntNum(tiny))
        ))
        assertTrue("(assert (<= v0 ${binary.toPlainString()}))" in query.smt)
        assertTrue("(assert (>= v0 $large.0))" in query.smt)
        assertTrue("(assert (> v0 ${BigDecimal(Double.MIN_VALUE).toPlainString()}))" in query.smt)
    }

    @Test
    fun rejectInexactDivisionUnsupportedSortsAndOperators() = queryTest {
        val x = mkConst("x", realSort)
        val zero = mkRealNum(0)
        val one = mkRealNum(1)
        val unsupported = listOf(
            x eq mkRealNum(1, 10), x eq mkRealNum(1, 3), x eq mkRealNum(1, 0),
            x eq mkRealNum(9007199254740993L), x eq mkRealNum(mkIntNum(BigInteger.ONE.shiftLeft(1024))),
            x eq mkRealNum(mkIntNum(1), mkIntNum(BigInteger.ONE.shiftLeft(1075))),
            x / zero eq one, one / x eq zero, x / mkRealNum(3) eq zero, x.power(x) eq one,
            mkConst("i", intSort) lt mkIntNum(1), mkConst("p", boolSort)
        )
        for (expr in unsupported) {
            assertFailsWith<KSolverUnsupportedFeatureException> { buildDRealQuery(this, listOf(expr)) }
        }
    }

    @Test
    fun rejectForeignTermsAndBoundExpandedTrees() = queryTest {
        val foreign = KContext()
        try {
            assertFailsWith<KSolverUnsupportedFeatureException> { buildDRealQuery(this, listOf(foreign.trueExpr)) }
        } finally {
            foreign.close()
        }
        var deep: KExpr<KBoolSort> = trueExpr
        repeat(128) { deep = mkNot(deep) }
        assertFailsWith<KSolverUnsupportedFeatureException> { buildDRealQuery(this, listOf(deep)) }
        var shared: KExpr<KRealSort> = mkConst("x", realSort)
        repeat(24) { shared = shared + shared }
        val wide = shared gt mkRealNum(0)
        assertFailsWith<KSolverUnsupportedFeatureException> { buildDRealQuery(this, listOf(wide)) }
        val many = List(257) { mkConst("x$it", realSort) le mkRealNum(1) }
        assertFailsWith<KSolverUnsupportedFeatureException> { buildDRealQuery(this, many) }
    }
}
