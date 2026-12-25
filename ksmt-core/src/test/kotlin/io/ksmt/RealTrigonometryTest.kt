package io.ksmt

import io.ksmt.expr.KExpr
import io.ksmt.expr.KRealCosExpr
import io.ksmt.expr.KRealSinExpr
import io.ksmt.expr.rewrite.KExprSubstitutor
import io.ksmt.expr.rewrite.KExprUninterpretedDeclCollector.Companion.collectUninterpretedDeclarations
import io.ksmt.expr.rewrite.simplify.KExprSimplifier
import io.ksmt.expr.transformer.KNonRecursiveVisitor
import io.ksmt.expr.transformer.KTransformer
import io.ksmt.solver.KTheory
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

class RealTrigonometryTest {
    @Test
    fun builtinsShareTheContextInterner() {
        for (mode in KContext.AstManagementMode.values()) {
            for (operation in KContext.OperationMode.values()) {
                KContext(astManagementMode = mode, operationMode = operation).use { ctx ->
                    with(ctx) {
                        val x = mkConst("x", realSort)
                        val pi = mkRealPi()
                        val sin = mkRealSinNoSimplify(x)
                        val cos = mkRealCosNoSimplify(x)
                        assertSame(pi, mkApp(pi.decl, emptyList()))
                        assertSame(sin, mkApp(sin.decl, listOf(x)))
                        assertSame(cos, mkApp(cos.decl, listOf(x)))
                        assertSame(sin, mkRealSin(x))
                        assertSame(cos, mkRealCos(x))
                        assertSame(x * pi / mkRealNum(180), x.toRadians())
                        assertEquals("(cos (sin x))", mkRealCos(sin).toString())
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
            assertEquals(setOf(x.decl, sin), collectUninterpretedDeclarations(mkRealCos(pi + application)))
            assertFailsWith<IllegalStateException> { mkApp(pi.decl, listOf(x)) }
            assertFailsWith<IllegalStateException> { mkApp(mkRealSinDecl(), listOf(trueExpr)) }
            assertFailsWith<IllegalArgumentException> { mkConstApp(pi.decl) }
            assertFailsWith<IllegalArgumentException> { mkArrayLambda(pi.decl, x) }
            assertFailsWith<IllegalArgumentException> { mkUniversalQuantifier(x eq pi, listOf(pi.decl)) }
            assertFailsWith<IllegalArgumentException> {
                mkFunctionAsArray(mkArraySort(realSort, realSort), mkRealSinDecl())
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
    fun compareFoldedValuesWithUnreducedFractions() = KContext().use { ctx ->
        with(ctx) {
            val sin = mkRealSin(mkRealPi())
            val cos = mkRealCos(mkRealPi())
            val zero = mkRealNum(0, 2)
            assertSame(trueExpr, sin eq zero)
            assertSame(trueExpr, cos eq mkRealNum(-2, 2))
            assertSame(falseExpr, mkDistinct(listOf(sin, zero)))
            assertSame(falseExpr, mkDistinct(listOf(sin, cos, zero)))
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
                assertSame(expected, subst.apply(expr))
                assertSame(expected, expected.accept(object : KTransformer {
                    override val ctx = this@with
                }))
                val leaves = object : KNonRecursiveVisitor<Set<KExpr<*>>>(ctx) {
                    override fun <T : KSort> defaultValue(expr: KExpr<T>) = setOf<KExpr<*>>(expr)
                    override fun mergeResults(left: Set<KExpr<*>>, right: Set<KExpr<*>>) = left + right
                }
                assertEquals(setOf<KExpr<*>>(x, pi), leaves.applyVisitor(expr + expected))
                assertSame(mkRealNum(1), KExprSimplifier(ctx).apply(expected))
            }
        }
    }

    @Test
    fun requireTranscendentalArithmetic() = KContext().use { ctx ->
        with(ctx) {
            val x = mkConst("x", realSort)
            for (expr in listOf(mkRealPi(), mkRealSin(x), mkRealCos(x))) {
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
