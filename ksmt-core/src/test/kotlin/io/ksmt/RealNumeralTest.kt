package io.ksmt

import io.ksmt.expr.rewrite.simplify.KExprSimplifier
import io.ksmt.expr.rewrite.simplify.simplifyArrayNSelect
import io.ksmt.expr.rewrite.simplify.simplifyArraySelect
import io.ksmt.expr.rewrite.simplify.simplifyDistinct
import io.ksmt.expr.rewrite.simplify.simplifyEq
import io.ksmt.solver.model.KFuncInterpEntryVarsFree
import io.ksmt.solver.model.KFuncInterpVarsFree
import io.ksmt.solver.model.KFuncInterpWithVars
import io.ksmt.solver.model.KModelImpl
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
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
            assertSame(mkRealNum("9223372036854775808"), mkRealNum(Long.MIN_VALUE, -1L))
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

    @ParameterizedTest(name = "{displayName} [{0}]")
    @EnumSource(KContext.SimplificationMode::class)
    fun simplifySelectWithUnreducedStoreIndex(mode: KContext.SimplificationMode) =
        KContext(simplificationMode = mode).use { ctx ->
            with(ctx) {
                val fraction = mkRealNum(2, 4)
                val base = mkArrayConst(mkArraySort(realSort, intSort), 0.expr)
                for (cached in listOf(false, true)) {
                    val stored = mkArrayStoreNoSimplifyNoAnalyze(base, fraction, 42.expr)
                    if (cached) stored.analyzeStore()
                    val chain = (1..32).fold(stored) { array, i ->
                        mkArrayStoreNoSimplifyNoAnalyze(array, mkRealNum(i), i.expr).also {
                            if (cached) it.analyzeStore()
                        }
                    }
                    val half = mkRealNum(1, 2)
                    assertSame(42.expr, simplifyArraySelect(stored, half))
                    assertSame(42.expr, simplifyArraySelect(chain, half))
                    assertSame(17.expr, simplifyArraySelect(chain, mkRealNum(-34, -2)))
                    assertSame(0.expr, simplifyArraySelect(chain, mkRealNum(1, 3)))
                    val updated = mkArrayStoreNoSimplifyNoAnalyze(chain, mkRealNum(-3, -6), 7.expr)
                    if (cached) updated.analyzeStore()
                    assertSame(7.expr, simplifyArraySelect(updated, fraction))
                    val symbolic = mkArrayStoreNoSimplify(updated, mkConst("x", realSort), 8.expr)
                    assertSame(mkArraySelectNoSimplify(symbolic, half), simplifyArraySelect(symbolic, half))

                    val simplifier = KExprSimplifier(ctx)
                    assertSame(42.expr, simplifier.apply(mkArraySelectNoSimplify(stored, fraction)))
                    assertSame(42.expr, simplifier.apply(mkArraySelectNoSimplify(chain, half)))
                    assertSame(17.expr, simplifier.apply(mkArraySelectNoSimplify(chain, mkRealNum(-34, -2))))
                    assertSame(0.expr, simplifier.apply(mkArraySelectNoSimplify(chain, mkRealNum(1, 3))))
                }
            }
        }

    @ParameterizedTest(name = "{displayName} [{0}]")
    @EnumSource(KContext.SimplificationMode::class)
    fun evaluateFunctionsWithUnreducedArguments(mode: KContext.SimplificationMode) {
        KContext(simplificationMode = mode).use { ctx ->
            with(ctx) {
                for (arity in 1..4) {
                    val f = mkFuncDecl("f$arity", intSort, List(arity) { realSort })
                    val args = List(arity) { mkRealNum(2, 4) }
                    val entry = KFuncInterpEntryVarsFree.create(args, 42.expr)
                    val interp = KFuncInterpVarsFree(f, listOf(entry), 0.expr)
                    val model = KModelImpl(ctx, mapOf(f to interp), emptyMap())
                    assertSame(42.expr, model.eval(f.apply(args)))
                    assertSame(42.expr, model.eval(f.apply(List(arity) { mkRealNum(1, 2) })))
                    assertSame(42.expr, model.eval(f.apply(List(arity) { mkRealNum(-3, -6) })))
                    assertSame(0.expr, model.eval(f.apply(List(arity) { mkRealNum(1, 3) })))
                }
            }
        }
    }

    @ParameterizedTest(name = "{displayName} [{0}]")
    @EnumSource(KContext.SimplificationMode::class)
    fun simplifyMultiIndexSelect(mode: KContext.SimplificationMode) = KContext(simplificationMode = mode).use { ctx ->
        with(ctx) {
            val a = mkRealNum(2, -4)
            val b = mkRealNum(-1, 2)
            val different = mkRealNum(1, 2)
            val two = mkArrayConst(mkArraySort(realSort, realSort, intSort), 0.expr)
            val three = mkArrayConst(mkArraySort(realSort, realSort, realSort, intSort), 0.expr)
            val four = mkArrayConst(mkArrayNSort(List(4) { realSort }, intSort), 0.expr)
            val stored2 = mkArrayStoreNoSimplify(two, a, b, 42.expr)
            val stored3 = mkArrayStoreNoSimplify(three, a, b, a, 42.expr)
            val stored4 = mkArrayNStoreNoSimplify(four, listOf(a, b, a, b), 42.expr)
            assertSame(42.expr, simplifyArraySelect(stored2, b, a))
            assertSame(42.expr, simplifyArraySelect(stored3, b, a, b))
            assertSame(42.expr, simplifyArrayNSelect(stored4, listOf(b, a, b, a)))
            assertSame(0.expr, simplifyArraySelect(stored2, b, different))
            assertSame(0.expr, simplifyArraySelect(stored3, b, different, b))
            assertSame(0.expr, simplifyArrayNSelect(stored4, listOf(b, a, b, different)))
        }
    }

    @ParameterizedTest(name = "{displayName} [{0}]")
    @EnumSource(KContext.SimplificationMode::class)
    fun evaluateFractionsThroughFunctionArrays(mode: KContext.SimplificationMode) =
        KContext(simplificationMode = mode).use { ctx ->
            with(ctx) {
                val fraction = mkRealNum(2, 4)
                val g = mkFuncDecl("g", realSort, listOf(intSort))
                val f = mkFuncDecl("f", intSort, listOf(realSort))
                val entry = KFuncInterpEntryVarsFree.create(listOf(fraction), 42.expr)
                val fInterp = KFuncInterpVarsFree(f, listOf(entry), 0.expr)
                val gEntry = KFuncInterpEntryVarsFree.create(listOf(0.expr), fraction)
                val gSort = mkArraySort(intSort, realSort)
                val fSort = mkArraySort(realSort, intSort)
                // An intervening ite forces evaluation of the array instead of a direct function call.
                val gArray = mkIteNoSimplify(trueExpr, mkFunctionAsArray(gSort, g), mkArrayConst(gSort, mkRealNum(0)))
                val fArray = mkIteNoSimplify(trueExpr, mkFunctionAsArray(fSort, f), mkArrayConst(fSort, 0.expr))
                val arg = mkArraySelectNoSimplify(gArray, 0.expr)
                val distinct = mkDistinctNoSimplify(listOf(arg, fraction, mkRealNum(1)))
                for (gInterp in listOf(
                    KFuncInterpVarsFree(g, emptyList(), fraction),
                    KFuncInterpVarsFree(g, listOf(gEntry), mkRealNum(0))
                )) {
                    val model = KModelImpl(ctx, mapOf(g to gInterp, f to fInterp), emptyMap())
                    assertSame(42.expr, model.eval(f.apply(listOf(arg))))
                    assertSame(falseExpr, model.eval(distinct))
                    assertSame(mkRealNum(1, 2), model.eval(arg))
                    assertSame(42.expr, model.eval(mkArraySelectNoSimplify(fArray, fraction)))
                }
            }
        }

    @Test
    fun evaluateFunctionArrayWithBoundVariable() =
        KContext(simplificationMode = KContext.SimplificationMode.NO_SIMPLIFY).use { ctx ->
            with(ctx) {
                val x = mkConst("x", realSort)
                val f = mkFuncDecl("f", realSort, listOf(realSort))
                val interp = KFuncInterpWithVars(f, listOf(x.decl), emptyList(), x + mkRealNum(2, 4))
                val model = KModelImpl(ctx, mapOf(f to interp), emptyMap())
                val sort = mkArraySort(realSort, realSort)
                val array = mkFunctionAsArray(sort, f)
                val evaluated = model.eval(array, isComplete = true)
                val selected = mkArraySelect(evaluated, mkRealNum(3, 6))
                assertSame(mkRealNum(1), model.eval(selected, isComplete = true))
            }
        }

    @Test
    fun simplifyDistinctWithLiteralAndSymbolicPairs() =
        KContext(simplificationMode = KContext.SimplificationMode.NO_SIMPLIFY).use { ctx ->
            with(ctx) {
                val half = mkRealNum(1, 2)
                val fraction = mkRealNum(2, 4)
                val symbolic = listOf(half, mkConst("x", realSort))
                assertSame(falseExpr, simplifyDistinct(listOf(half, fraction)))
                assertSame(trueExpr, simplifyDistinct(listOf(half, mkRealNum(2, -4))))
                assertSame(mkDistinctNoSimplify(symbolic), simplifyDistinct(symbolic, order = false))
                assertSame(falseExpr, simplifyDistinct(symbolic + fraction))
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
                assertSame(trueExpr, simplifyEq(half, fraction))
                assertSame(falseExpr, simplifyEq(half, mkRealNum(2, -4)))
                assertSame(falseExpr, simplifyDistinct(listOf(half, mkRealNum(1), fraction)))
                assertSame(trueExpr, simplifyDistinct(listOf(half, mkRealNum(1), mkRealNum(2, -4))))
                assertSame(falseExpr, simplifyEq(mkRealNum(1, 0), mkRealNum(2, 0)))
                assertSame(trueExpr, simplifyEq(mkRealNum(0, 0), mkRealNum(0, 0)))
                assertSame(fraction, mkRealNum(2, 4))
                val simplifier = KExprSimplifier(ctx)
                val distinct = mkDistinct(listOf(half, mkRealNum(0), fraction))
                assertSame(falseExpr, simplifier.apply(distinct))
                assertSame(half, simplifier.apply(fraction))
                assertSame(mkRealNum(0, 0), simplifier.apply(mkRealNum(0, 0)))
            }
        }
}
