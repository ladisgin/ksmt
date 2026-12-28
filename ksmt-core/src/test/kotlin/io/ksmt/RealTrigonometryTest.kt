package io.ksmt

import io.ksmt.expr.KExpr
import io.ksmt.expr.KRealCosExpr
import io.ksmt.expr.KRealSinExpr
import io.ksmt.expr.KRealUnaryExpr
import io.ksmt.expr.rewrite.KExprSubstitutor
import io.ksmt.expr.rewrite.KExprUninterpretedDeclCollector.Companion.collectUninterpretedDeclarations
import io.ksmt.expr.rewrite.simplify.KExprSimplifier
import io.ksmt.expr.transformer.KNonRecursiveVisitor
import io.ksmt.expr.transformer.KTransformer
import io.ksmt.solver.KTheory
import io.ksmt.solver.model.KModelImpl
import io.ksmt.solver.smtLib2String
import io.ksmt.sort.KRealSort
import io.ksmt.sort.KSort
import io.ksmt.utils.KExprTheoryRequirement
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNotSame
import kotlin.test.assertSame
import kotlin.test.assertTrue

class RealTrigonometryTest {
    private fun KContext.functions(x: KExpr<KRealSort>): List<KRealUnaryExpr> = listOf(
        mkRealSinNoSimplify(x),
        mkRealCosNoSimplify(x),
        mkRealTanNoSimplify(x),
        mkRealCotNoSimplify(x),
        mkRealSecNoSimplify(x),
        mkRealCscNoSimplify(x),
        mkRealAsinNoSimplify(x),
        mkRealAcosNoSimplify(x),
        mkRealAtanNoSimplify(x),
        mkRealAcotNoSimplify(x),
        mkRealAsecNoSimplify(x),
        mkRealAcscNoSimplify(x),
        mkRealExpNoSimplify(x)
    )

    private fun KContext.simplified(x: KExpr<KRealSort>) = listOf(
        mkRealSin(x), mkRealCos(x), mkRealTan(x), mkRealCot(x), mkRealSec(x), mkRealCsc(x),
        mkRealAsin(x), mkRealAcos(x), mkRealAtan(x), mkRealAcot(x), mkRealAsec(x), mkRealAcsc(x), mkRealExp(x)
    )

    @Test
    fun builtinsShareTheContextInterner() {
        for (mode in KContext.AstManagementMode.values()) {
            for (operation in KContext.OperationMode.values()) {
                KContext(astManagementMode = mode, operationMode = operation).use { ctx ->
                    with(ctx) {
                        val x = mkConst("x", realSort)
                        val pi = mkRealPi()
                        assertSame(pi, mkApp(pi.decl, emptyList()))
                        val terms = functions(x)
                        assertEquals(terms.size, terms.toSet().size)
                        assertEquals(terms, simplified(x))
                        for (term in terms) {
                            assertSame(term, mkApp(term.decl, listOf(x)))
                            assertSame(x, term.arg)
                            assertEquals("(${term.decl.name} x)", term.toString())
                        }
                        assertSame(x * pi / mkRealNum(180), x.toRadians())
                        assertEquals("(cos (sin x))", mkRealCos(mkRealSin(x)).toString())
                    }
                }
            }
        }
    }

    @Test
    fun declarationsAreDistinctFromUserSymbols(): Unit = KContext().use { ctx ->
        with(ctx) {
            val pi = mkRealPi()
            val x = mkConst(pi.decl.name, realSort)
            val sin = mkFuncDecl("sin", realSort, listOf(realSort))
            val application = sin.apply(listOf(x))
            assertNotSame<KExpr<KRealSort>>(x, pi)
            assertNotSame(mkRealSin(x), application)
            val requirements = KExprTheoryRequirement(ctx)
            requirements.apply(application)
            assertEquals(setOf(KTheory.UF, KTheory.LRA), requirements.usedTheories)
            assertEquals(setOf(x.decl, sin), collectUninterpretedDeclarations(mkRealCos(pi + application)))
            assertFailsWith<IllegalStateException> { mkApp(pi.decl, listOf(x)) }
            assertFailsWith<IllegalStateException> { mkApp(mkRealSinDecl(), listOf(trueExpr)) }
            KContext().use { other ->
                assertFailsWith<IllegalArgumentException> { mkConstApp(other.mkRealPiDecl()) }
                assertFailsWith<IllegalArgumentException> { mkArrayLambda(other.mkRealPiDecl(), x) }
                assertFailsWith<IllegalArgumentException> {
                    mkUniversalQuantifier(x eq pi, listOf(other.mkRealPiDecl()))
                }
                assertFailsWith<IllegalArgumentException> {
                    mkFunctionAsArray(mkArraySort(realSort, realSort), other.mkRealSinDecl())
                }
            }
        }
    }

    @Test
    fun builtinsKeepTheirMeaningUnderBindersAndModelCompletion() = KContext().use { ctx ->
        with(ctx) {
            val x = mkFreshConst("x", realSort)
            val pi = mkApp(mkRealPiDecl(), emptyList())
            val cos = mkApp(mkRealCosDecl(), listOf(x))
            val array = mkArrayLambda(x.decl, cos)
            val atZero = mkArraySelectNoSimplify(array, mkRealNum(0))
            val bound = mkUniversalQuantifier(cos le pi, listOf(x.decl))
            for (term in listOf(atZero, bound)) {
                assertTrue(collectUninterpretedDeclarations(term).isEmpty())
                val requirements = KExprTheoryRequirement(ctx)
                requirements.apply(term)
                assertTrue(KTheory.NRAT in requirements.usedTheories)
            }
            val model = KModelImpl(ctx, emptyMap(), emptyMap())
            for (complete in listOf(false, true)) {
                assertSame(mkRealPi(), model.eval(pi, complete))
                assertSame(mkRealNum(1), model.eval(atZero, complete))
            }
        }
    }

    @Test
    fun simplifyOnlyExactIdentities() = KContext().use { ctx ->
        with(ctx) {
            val zero = mkRealNum(0)
            val one = mkRealNum(1)
            val pi = mkRealPi()
            assertSame(zero, mkRealSin(mkRealNum(0, -3)))
            assertSame(one, mkRealCos(zero))
            assertSame(zero, mkRealSin(pi))
            assertSame(mkRealNum(-1), mkRealCos(pi))
            assertIs<KRealSinExpr>(mkRealSin(one))
            assertIs<KRealCosExpr>(mkRealCos(mkRealNum(0, 0)))
            assertSame(one, KExprSimplifier(ctx).apply(mkRealCosNoSimplify(mkRealSinNoSimplify(pi))))
        }
    }

    @Test
    fun exactValuesAndPoles() = KContext().use { ctx ->
        with(ctx) {
            val zero = mkRealNum(0)
            val one = mkRealNum(1)
            val pi = mkRealPi()
            val half = pi / mkRealNum(2)
            val quarter = pi / mkRealNum(4)
            assertSame(one, mkRealSin(half))
            assertSame(zero, mkRealCos(half))
            assertSame(zero, mkRealTan(pi))
            assertSame(one, mkRealTan(quarter))
            assertSame(one, mkRealCot(quarter))
            assertSame(zero, mkRealCot(half))
            assertSame(mkRealNum(-1), mkRealSec(pi))
            assertSame(one, mkRealCsc(half))
            assertSame(one, mkRealExp(zero))
            assertSame(half, mkRealAsin(one))
            assertSame(-half, mkRealAsin(-one))
            assertSame(pi, mkRealAcos(-one))
            assertSame(quarter, mkRealAtan(one))
            assertSame(pi - quarter, mkRealAcot(-one))
            assertSame(half, mkRealAcot(zero))
            assertSame(pi, mkRealAsec(-one))
            assertSame(-half, mkRealAcsc(-one))
            assertSame(mkRealTanNoSimplify(half), mkRealTan(half))
            assertSame(mkRealSecNoSimplify(half), mkRealSec(half))
            assertSame(mkRealCotNoSimplify(zero), mkRealCot(zero))
            assertSame(mkRealCscNoSimplify(pi), mkRealCsc(pi))
            assertSame(mkRealAcscNoSimplify(zero), mkRealAcsc(zero))
            assertSame(mkRealAsecNoSimplify(zero), mkRealAsec(zero))
            assertSame(mkRealAsinNoSimplify(pi), mkRealAsin(pi))
            assertSame(mkRealAcosNoSimplify(pi), mkRealAcos(pi))
            assertEquals(functions(mkRealNum(0, 0)), simplified(mkRealNum(0, 0)))
        }
    }

    @Test
    fun compareFoldedTrigonometricValues() = KContext().use { ctx ->
        with(ctx) {
            val pi = mkRealPi()
            val sin = mkRealSin(pi)
            val cos = mkRealCos(pi)
            val tan = mkRealTan(pi)
            assertSame(trueExpr, sin eq tan)
            assertSame(trueExpr, cos eq mkRealSec(pi))
            assertSame(trueExpr, mkDistinct(listOf(sin, cos)))
            assertSame(falseExpr, mkDistinct(listOf(sin, tan)))
            assertSame(falseExpr, mkDistinct(listOf(sin, cos, tan)))
        }
    }

    @Test
    fun substituteFunctionAndArgumentBeforeFolding() = KContext().use { ctx ->
        with(ctx) {
            val x = mkConst("x", realSort)
            val sin = mkRealSin(x)
            val zero = mkRealNum(0)
            val replaceArg = KExprSubstitutor(ctx).apply { substitute(x, zero) }
            assertSame(zero, replaceArg.apply(sin))

            val replaceBoth = KExprSubstitutor(ctx).apply {
                substitute(x, zero)
                substitute(mkRealSinDecl(), mkRealCosDecl())
            }
            val result = replaceBoth.apply(sin)
            assertSame(mkRealCosNoSimplify(zero), result)
            assertSame(mkRealNum(1), KExprSimplifier(ctx).apply(result))
        }
    }

    @Test
    fun preserveUnsimplifiedTermsAndTraverseTheirArguments() {
        KContext(simplificationMode = KContext.SimplificationMode.NO_SIMPLIFY).use { ctx ->
            with(ctx) {
                val x = mkConst("x", realSort)
                val pi = mkRealPi()
                val expr = mkRealCos(mkRealSin(x))
                val subst = KExprSubstitutor(ctx).apply { substitute(x, pi) }
                val expected = mkRealCos(mkRealSin(pi))
                assertIs<KRealSinExpr>(mkRealSin(pi))
                assertEquals(functions(pi), simplified(pi))
                assertEquals(functions(pi), functions(x).map { subst.apply(it) })
                assertSame(expected, subst.apply(expr))
                assertSame(expected, expected.accept(object : KTransformer {
                    override val ctx = this@with
                }))
                val leaves = object : KNonRecursiveVisitor<Set<KExpr<*>>>(ctx) {
                    override fun <T : KSort> defaultValue(expr: KExpr<T>) = setOf<KExpr<*>>(expr)
                    override fun mergeResults(left: Set<KExpr<*>>, right: Set<KExpr<*>>) = left + right
                }
                assertEquals(setOf<KExpr<*>>(x, pi), leaves.applyVisitor(expr + expected))
                val simplifier = KExprSimplifier(ctx)
                assertSame(mkRealNum(1), simplifier.apply(expected))
                val zero = mkRealNum(0)
                val one = mkRealNum(1)
                val half = pi / mkRealNum(2)
                val quarter = pi / mkRealNum(4)
                val values = listOf(
                    mkRealSin(pi), mkRealCos(zero), mkRealTan(pi), mkRealCot(half), mkRealSec(zero), mkRealCsc(half),
                    mkRealAsin(one), mkRealAcos(one), mkRealAtan(one), mkRealAcot(zero), mkRealAsec(one),
                    mkRealAcsc(one), mkRealExp(zero)
                )
                val results = listOf(zero, one, zero, zero, one, one, half, zero, quarter, half, zero, half, one)
                assertEquals(results, values.map { simplifier.apply(it) })
            }
        }
    }

    @Test
    fun requireTranscendentalArithmetic() = KContext().use { ctx ->
        with(ctx) {
            val x = mkConst("x", realSort)
            for (expr in functions(x) + mkRealPi()) {
                val collector = KExprTheoryRequirement(ctx)
                collector.apply(expr)
                assertEquals("QF_NRAT", collector.usedTheories.smtLib2String())
            }
            assertEquals("NIRAT", setOf(KTheory.NRAT, KTheory.LIA).smtLib2String(quantifiersAllowed = true))
            assertEquals("QF_NRA", setOf(KTheory.NRA).smtLib2String())
        }
    }

    @Test
    fun rejectForeignArgumentsAndClosedContexts() {
        val ctx = KContext()
        val pi = ctx.mkRealPi()
        KContext().use { other ->
            assertNotSame(pi, other.mkRealPi())
            assertFailsWith<IllegalArgumentException> { ctx.mkRealSin(other.mkRealNum(0)) }
            assertFailsWith<IllegalArgumentException> { ctx.mkRealCos(other.mkRealPi()) }
            assertFailsWith<IllegalArgumentException> { ctx.mkRealSinNoSimplify(other.mkRealPi()) }
            assertFailsWith<IllegalArgumentException> { with(ctx) { other.mkRealNum(0).toRadians() } }
        }
        ctx.close()
        assertFailsWith<IllegalStateException> { ctx.mkRealPi() }
        assertFailsWith<IllegalStateException> { ctx.mkRealSin(pi) }
        assertFailsWith<IllegalStateException> { ctx.mkRealCosNoSimplify(pi) }
    }
}
