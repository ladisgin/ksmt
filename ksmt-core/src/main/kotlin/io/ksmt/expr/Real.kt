package io.ksmt.expr

import io.ksmt.KContext
import io.ksmt.cache.hash
import io.ksmt.cache.structurallyEqual
import io.ksmt.decl.KRealAcosDecl
import io.ksmt.decl.KRealAcotDecl
import io.ksmt.decl.KRealAcscDecl
import io.ksmt.decl.KRealAsecDecl
import io.ksmt.decl.KRealAsinDecl
import io.ksmt.decl.KRealAtanDecl
import io.ksmt.decl.KRealCosDecl
import io.ksmt.decl.KRealCotDecl
import io.ksmt.decl.KRealCscDecl
import io.ksmt.decl.KRealExpDecl
import io.ksmt.decl.KRealIsIntDecl
import io.ksmt.decl.KRealNumDecl
import io.ksmt.decl.KRealPiDecl
import io.ksmt.decl.KRealSecDecl
import io.ksmt.decl.KRealSinDecl
import io.ksmt.decl.KRealTanDecl
import io.ksmt.decl.KRealToIntDecl
import io.ksmt.expr.transformer.KTransformerBase
import io.ksmt.sort.KBoolSort
import io.ksmt.sort.KIntSort
import io.ksmt.sort.KRealSort

class KRealPiExpr internal constructor(ctx: KContext) : KApp<KRealSort, KRealSort>(ctx) {
    override val sort: KRealSort get() = ctx.realSort
    override val decl: KRealPiDecl get() = ctx.mkRealPiDecl()
    override val args: List<KExpr<KRealSort>> get() = emptyList()

    override fun accept(transformer: KTransformerBase): KExpr<KRealSort> = transformer.transform(this)

    override fun internHashCode(): Int = hash()
    override fun internEquals(other: Any): Boolean = structurallyEqual(other)
}

sealed class KRealUnaryExpr(ctx: KContext, val arg: KExpr<KRealSort>) : KApp<KRealSort, KRealSort>(ctx) {
    final override val sort: KRealSort get() = ctx.realSort
    final override val args: List<KExpr<KRealSort>> get() = listOf(arg)

    final override fun internHashCode(): Int = hash(javaClass, arg)
    final override fun internEquals(other: Any): Boolean =
        other is KRealUnaryExpr && javaClass == other.javaClass && arg == other.arg
}

class KRealSinExpr internal constructor(ctx: KContext, arg: KExpr<KRealSort>) : KRealUnaryExpr(ctx, arg) {
    override val decl: KRealSinDecl get() = ctx.mkRealSinDecl()
    override fun accept(transformer: KTransformerBase): KExpr<KRealSort> = transformer.transform(this)
}
class KRealCosExpr internal constructor(ctx: KContext, arg: KExpr<KRealSort>) : KRealUnaryExpr(ctx, arg) {
    override val decl: KRealCosDecl get() = ctx.mkRealCosDecl()
    override fun accept(transformer: KTransformerBase): KExpr<KRealSort> = transformer.transform(this)
}
class KRealTanExpr internal constructor(ctx: KContext, arg: KExpr<KRealSort>) : KRealUnaryExpr(ctx, arg) {
    override val decl: KRealTanDecl get() = ctx.mkRealTanDecl()
    override fun accept(transformer: KTransformerBase): KExpr<KRealSort> = transformer.transform(this)
}
class KRealCotExpr internal constructor(ctx: KContext, arg: KExpr<KRealSort>) : KRealUnaryExpr(ctx, arg) {
    override val decl: KRealCotDecl get() = ctx.mkRealCotDecl()
    override fun accept(transformer: KTransformerBase): KExpr<KRealSort> = transformer.transform(this)
}
class KRealSecExpr internal constructor(ctx: KContext, arg: KExpr<KRealSort>) : KRealUnaryExpr(ctx, arg) {
    override val decl: KRealSecDecl get() = ctx.mkRealSecDecl()
    override fun accept(transformer: KTransformerBase): KExpr<KRealSort> = transformer.transform(this)
}
class KRealCscExpr internal constructor(ctx: KContext, arg: KExpr<KRealSort>) : KRealUnaryExpr(ctx, arg) {
    override val decl: KRealCscDecl get() = ctx.mkRealCscDecl()
    override fun accept(transformer: KTransformerBase): KExpr<KRealSort> = transformer.transform(this)
}
class KRealAsinExpr internal constructor(ctx: KContext, arg: KExpr<KRealSort>) : KRealUnaryExpr(ctx, arg) {
    override val decl: KRealAsinDecl get() = ctx.mkRealAsinDecl()
    override fun accept(transformer: KTransformerBase): KExpr<KRealSort> = transformer.transform(this)
}
class KRealAcosExpr internal constructor(ctx: KContext, arg: KExpr<KRealSort>) : KRealUnaryExpr(ctx, arg) {
    override val decl: KRealAcosDecl get() = ctx.mkRealAcosDecl()
    override fun accept(transformer: KTransformerBase): KExpr<KRealSort> = transformer.transform(this)
}
class KRealAtanExpr internal constructor(ctx: KContext, arg: KExpr<KRealSort>) : KRealUnaryExpr(ctx, arg) {
    override val decl: KRealAtanDecl get() = ctx.mkRealAtanDecl()
    override fun accept(transformer: KTransformerBase): KExpr<KRealSort> = transformer.transform(this)
}
class KRealAcotExpr internal constructor(ctx: KContext, arg: KExpr<KRealSort>) : KRealUnaryExpr(ctx, arg) {
    override val decl: KRealAcotDecl get() = ctx.mkRealAcotDecl()
    override fun accept(transformer: KTransformerBase): KExpr<KRealSort> = transformer.transform(this)
}
class KRealAsecExpr internal constructor(ctx: KContext, arg: KExpr<KRealSort>) : KRealUnaryExpr(ctx, arg) {
    override val decl: KRealAsecDecl get() = ctx.mkRealAsecDecl()
    override fun accept(transformer: KTransformerBase): KExpr<KRealSort> = transformer.transform(this)
}
class KRealAcscExpr internal constructor(ctx: KContext, arg: KExpr<KRealSort>) : KRealUnaryExpr(ctx, arg) {
    override val decl: KRealAcscDecl get() = ctx.mkRealAcscDecl()
    override fun accept(transformer: KTransformerBase): KExpr<KRealSort> = transformer.transform(this)
}
class KRealExpExpr internal constructor(ctx: KContext, arg: KExpr<KRealSort>) : KRealUnaryExpr(ctx, arg) {
    override val decl: KRealExpDecl get() = ctx.mkRealExpDecl()
    override fun accept(transformer: KTransformerBase): KExpr<KRealSort> = transformer.transform(this)
}

class KToIntRealExpr internal constructor(
    ctx: KContext,
    val arg: KExpr<KRealSort>
) : KApp<KIntSort, KRealSort>(ctx) {
    override val sort: KIntSort
        get() = ctx.intSort

    override val decl: KRealToIntDecl
        get() = ctx.mkRealToIntDecl()

    override val args: List<KExpr<KRealSort>>
        get() = listOf(arg)

    override fun accept(transformer: KTransformerBase): KExpr<KIntSort> = transformer.transform(this)

    override fun internHashCode(): Int = hash(arg)
    override fun internEquals(other: Any): Boolean = structurallyEqual(other) { arg }
}

class KIsIntRealExpr internal constructor(
    ctx: KContext,
    val arg: KExpr<KRealSort>
) : KApp<KBoolSort, KRealSort>(ctx) {
    override val sort: KBoolSort
        get() = ctx.boolSort

    override val decl: KRealIsIntDecl
        get() = ctx.mkRealIsIntDecl()

    override val args: List<KExpr<KRealSort>>
        get() = listOf(arg)

    override fun accept(transformer: KTransformerBase): KExpr<KBoolSort> = transformer.transform(this)

    override fun internHashCode(): Int = hash(arg)
    override fun internEquals(other: Any): Boolean = structurallyEqual(other) { arg }
}

class KRealNumExpr internal constructor(
    ctx: KContext,
    val numerator: KIntNumExpr,
    val denominator: KIntNumExpr
) : KInterpretedValue<KRealSort>(ctx) {
    override val sort: KRealSort
        get() = ctx.realSort

    override val decl: KRealNumDecl
        get() = ctx.mkRealNumDecl("$numerator/$denominator")

    override fun accept(transformer: KTransformerBase): KExpr<KRealSort> = transformer.transform(this)

    override fun internHashCode(): Int = hash(numerator, denominator)
    override fun internEquals(other: Any): Boolean = structurallyEqual(other, { numerator }, { denominator })
}
