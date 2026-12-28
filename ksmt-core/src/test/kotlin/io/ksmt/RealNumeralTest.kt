package io.ksmt

import io.ksmt.solver.model.KFuncInterpEntryVarsFree
import io.ksmt.solver.model.KFuncInterpVarsFree
import io.ksmt.solver.model.KModelImpl
import kotlin.test.Test
import kotlin.test.assertSame

class RealNumeralTest {
    @Test
    fun compareEquivalentFractions() = KContext().use { ctx ->
        with(ctx) {
            val half = mkRealNum(1, 2)
            val twoQuarters = mkRealNum(2, 4)
            assertSame(trueExpr, half eq twoQuarters)
            assertSame(falseExpr, mkDistinct(listOf(half, twoQuarters)))
            assertSame(half, twoQuarters)
        }
    }

    @Test
    fun normalizeSignsAndReduceToIntegers() = KContext().use { ctx ->
        with(ctx) {
            assertSame(mkRealNum(-1, 2), mkRealNum(2, -4))
            assertSame(mkRealNum(1, 2), mkRealNum("-3/-6"))
            assertSame(mkRealNum(0), mkRealNum(0, 2))
            assertSame(mkRealNum(-1), mkRealNum(-2, 2))
            assertSame(mkRealNum("9223372036854775808"), mkRealNum(Long.MIN_VALUE, -1L))
        }
    }

    @Test
    fun selectAtEquivalentIndex() = KContext().use { ctx ->
        with(ctx) {
            val array = mkArrayConst(mkArraySort(realSort, intSort), 0.expr)
            val stored = mkArrayStore(array, mkRealNum(2, 4), 42.expr)
            assertSame(42.expr, mkArraySelect(stored, mkRealNum(1, 2)))
            assertSame(0.expr, mkArraySelect(stored, mkRealNum(1, 3)))
        }
    }

    @Test
    fun evaluateFunctionAtEquivalentArgument() = KContext().use { ctx ->
        with(ctx) {
            val f = mkFuncDecl("f", intSort, listOf(realSort))
            val entry = KFuncInterpEntryVarsFree.create(listOf(mkRealNum(2, 4)), 42.expr)
            val interp = KFuncInterpVarsFree(f, listOf(entry), 0.expr)
            val model = KModelImpl(ctx, mapOf(f to interp), emptyMap())
            assertSame(42.expr, model.eval(f.apply(listOf(mkRealNum(1, 2)))))
        }
    }

    @Test
    fun preserveZeroDenominator() = KContext().use { ctx ->
        val fraction = ctx.mkRealNum(2, 0)
        assertSame(ctx.mkIntNum(2), fraction.numerator)
        assertSame(ctx.mkIntNum(0), fraction.denominator)
        assertSame(ctx.mkIntNum(0), ctx.mkRealNum(0, 0).denominator)
    }

    @Test
    fun preserveFractionWithoutSimplification() =
        KContext(simplificationMode = KContext.SimplificationMode.NO_SIMPLIFY).use { ctx ->
            val fraction = ctx.mkRealNum(2, -4)
            assertSame(ctx.mkIntNum(2), fraction.numerator)
            assertSame(ctx.mkIntNum(-4), fraction.denominator)
        }
}
