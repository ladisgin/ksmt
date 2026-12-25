package io.ksmt.solver.real

import io.ksmt.KContext
import io.ksmt.cache.KInternedObject
import io.ksmt.cache.hash
import io.ksmt.cache.mkAstInterner
import io.ksmt.cache.weak.ConcurrentWeakInterner
import io.ksmt.expr.KExpr
import io.ksmt.expr.printer.ExpressionPrinter
import io.ksmt.expr.transformer.KTransformerBase
import io.ksmt.solver.KSolverUnsupportedFeatureException
import io.ksmt.sort.KRealSort

private const val HALF_TURN_DEGREES = 180

/** Real SMT-LIB terms. All angles are in radians unless explicitly marked as degrees. */
class KRealTrig(internal val ctx: KContext) {
    private val terms = contextTerms.intern(TrigTerms(ctx))
    val pi: KExpr<KRealSort> get() = terms.pi

    fun sin(x: KExpr<KRealSort>): KExpr<KRealSort> = apply(TrigOp.SIN, x)
    fun cos(x: KExpr<KRealSort>): KExpr<KRealSort> = apply(TrigOp.COS, x)
    fun radians(degrees: KExpr<KRealSort>): KExpr<KRealSort> = with(ctx) {
        ensureContextMatch(degrees)
        degrees * pi / mkRealNum(HALF_TURN_DEGREES)
    }

    fun sinDegrees(x: KExpr<KRealSort>): KExpr<KRealSort> = sin(radians(x))
    fun cosDegrees(x: KExpr<KRealSort>): KExpr<KRealSort> = cos(radians(x))

    private fun apply(op: TrigOp, x: KExpr<KRealSort>): TrigTerm {
        check(ctx.isActive) { "KContext is closed" }
        ctx.ensureContextMatch(x)
        return terms.applications.intern(TrigTerm(terms, op, x))
    }

    private companion object {
        // Only live factories and terms keep their context's interner alive.
        val contextTerms = ConcurrentWeakInterner<TrigTerms>()
    }
}

internal class TrigTerms(val ctx: KContext) : KInternedObject {
    val applications = mkAstInterner<TrigTerm>(ctx.operationMode, ctx.astManagementMode)
    val pi = TrigTerm(this, TrigOp.PI, null)

    override fun internHashCode(): Int = System.identityHashCode(ctx)
    override fun internEquals(other: Any): Boolean = other is TrigTerms && other.ctx === ctx
}

internal enum class TrigOp { PI, SIN, COS }

// A solver unaware of this extension must never treat a sine as an unconstrained function.
internal class TrigTerm(
    private val terms: TrigTerms,
    val op: TrigOp,
    val argument: KExpr<KRealSort>?
) : KExpr<KRealSort>(terms.ctx) {
    override val sort: KRealSort get() = ctx.realSort

    override fun print(printer: ExpressionPrinter) {
        if (argument == null) {
            printer.append("pi")
        } else {
            printer.append("(${op.name.lowercase()} ")
            printer.append(argument)
            printer.append(")")
        }
    }

    override fun internHashCode(): Int = hash(op, argument)
    override fun internEquals(other: Any): Boolean =
        other is TrigTerm && other.terms === terms && other.op == op && other.argument === argument

    override fun accept(transformer: KTransformerBase): KExpr<KRealSort> =
        throw KSolverUnsupportedFeatureException("Real trigonometric terms require the real SMT-LIB encoder")
}
