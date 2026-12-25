package io.ksmt

import io.ksmt.expr.rewrite.simplify.KExprSimplifier
import io.ksmt.solver.model.KFuncInterpEntryVarsFree
import io.ksmt.solver.model.KFuncInterpVarsFree
import io.ksmt.solver.model.KModelImpl
import kotlin.test.Test
import kotlin.test.assertNotSame
import kotlin.test.assertSame

class RealNumeralTest {
    @Test
    fun reduceNumeralsBeforeInterning() = KContext().use { ctx ->
        with(ctx) {
            val half = mkRealNum(1, 2)
            assertSame(half, mkRealNum(2, 4))
            assertSame(half, mkRealNum("-3/-6"))
            assertSame(mkRealNum(-1, 2), mkRealNum(2, -4))
            assertSame(mkRealNum(0), mkRealNum(0, -2))
            assertSame(mkIntNum(0), mkRealNum(0, 0).denominator)
            assertSame(trueExpr, half eq mkRealNum(2, 4))
            assertSame(falseExpr, mkDistinct(listOf(half, mkRealNum(2, 4), mkRealNum(1))))
            val array = mkConst("a", mkArraySort(realSort, intSort))
            assertSame(42.expr, mkArraySelect(mkArrayStore(array, half, 42.expr), mkRealNum(2, 4)))
        }
    }

    @Test
    fun compareIntegersWithUnreducedFractions() = KContext().use { ctx ->
        with(ctx) {
            val zero = mkRealNum(0)
            val minusOne = mkRealNum(-1)
            val zeroHalves = mkRealNum(0, 2)
            assertSame(trueExpr, zero eq zeroHalves)
            assertSame(trueExpr, minusOne eq mkRealNum(-2, 2))
            assertSame(falseExpr, mkDistinct(listOf(zero, zeroHalves)))
            assertSame(falseExpr, mkDistinct(listOf(zero, minusOne, zeroHalves)))
        }
    }

    @Test
    fun simplifySelectWithUnreducedStoreIndex() =
        KContext(simplificationMode = KContext.SimplificationMode.NO_SIMPLIFY).use { ctx ->
            with(ctx) {
                val fraction = mkRealNum(2, 4)
                val base = mkArrayConst(mkArraySort(realSort, intSort), 0.expr)
                for (cached in listOf(false, true)) {
                    val stored = mkArrayStoreNoSimplify(base, fraction, 42.expr)
                    if (cached) stored.analyzeStore()
                    val chain = (1..32).fold(stored) { array, i ->
                        mkArrayStoreNoSimplify(array, mkRealNum(i), i.expr).also {
                            if (cached) it.analyzeStore()
                        }
                    }
                    val simplifier = KExprSimplifier(ctx)
                    assertSame(42.expr, simplifier.apply(mkArraySelect(stored, fraction)))
                    assertSame(42.expr, simplifier.apply(mkArraySelect(chain, mkRealNum(1, 2))))
                    assertSame(17.expr, simplifier.apply(mkArraySelect(chain, mkRealNum(-34, -2))))
                    assertSame(0.expr, simplifier.apply(mkArraySelect(chain, mkRealNum(1, 3))))
                }
            }
        }

    @Test
    fun evaluateFunctionsWithUnreducedArguments() {
        KContext(simplificationMode = KContext.SimplificationMode.NO_SIMPLIFY).use { ctx ->
            with(ctx) {
                for (arity in 1..4) {
                    val f = mkFuncDecl("f$arity", intSort, List(arity) { realSort })
                    val args = List(arity) { mkRealNum(2, 4) }
                    val entry = KFuncInterpEntryVarsFree.create(args, 42.expr)
                    val interp = KFuncInterpVarsFree(f, listOf(entry), 0.expr)
                    val model = KModelImpl(ctx, mapOf(f to interp), emptyMap())
                    assertSame(42.expr, model.eval(f.apply(args)))
                    assertSame(42.expr, model.eval(f.apply(List(arity) { mkRealNum(1, 2) })))
                    assertSame(0.expr, model.eval(f.apply(List(arity) { mkRealNum(1, 3) })))
                }
            }
        }
    }

    @Test
    fun preserveFractionsUntilExplicitSimplification() =
        KContext(simplificationMode = KContext.SimplificationMode.NO_SIMPLIFY).use { ctx ->
            with(ctx) {
                val half = mkRealNum(1, 2)
                val fraction = mkRealNum(2, 4)
                assertNotSame(half, fraction)
                assertSame(2.expr, fraction.numerator)
                assertSame(4.expr, fraction.denominator)
                val simplifier = KExprSimplifier(ctx)
                val distinct = mkDistinct(listOf(half, mkRealNum(0), fraction))
                assertSame(falseExpr, simplifier.apply(distinct))
                assertSame(half, simplifier.apply(fraction))
                assertSame(mkRealNum(0, 0), simplifier.apply(mkRealNum(0, 0)))
            }
        }
}
