package io.ksmt.decl

import io.ksmt.KContext
import io.ksmt.expr.KApp
import io.ksmt.expr.KExpr
import io.ksmt.expr.KRealPiExpr
import io.ksmt.sort.KBoolSort
import io.ksmt.sort.KIntSort
import io.ksmt.sort.KRealSort

class KRealPiDecl internal constructor(ctx: KContext) : KConstDecl<KRealSort>(ctx, "real.pi", ctx.realSort) {
    override fun apply(args: List<KExpr<*>>): KRealPiExpr {
        checkArgSorts(args)
        return ctx.mkRealPi()
    }

    override fun <R> accept(visitor: KDeclVisitor<R>): R = visitor.visit(this)
}

class KRealSinDecl internal constructor(ctx: KContext) :
    KFuncDecl1<KRealSort, KRealSort>(ctx, "sin", ctx.realSort, ctx.realSort) {
    override fun KContext.apply(arg: KExpr<KRealSort>): KApp<KRealSort, KRealSort> = mkRealSinNoSimplify(arg)

    override fun <R> accept(visitor: KDeclVisitor<R>): R = visitor.visit(this)
}

class KRealCosDecl internal constructor(ctx: KContext) :
    KFuncDecl1<KRealSort, KRealSort>(ctx, "cos", ctx.realSort, ctx.realSort) {
    override fun KContext.apply(arg: KExpr<KRealSort>): KApp<KRealSort, KRealSort> = mkRealCosNoSimplify(arg)

    override fun <R> accept(visitor: KDeclVisitor<R>): R = visitor.visit(this)
}

class KRealToIntDecl internal constructor(
    ctx: KContext
) : KFuncDecl1<KIntSort, KRealSort>(
    ctx,
    "realToInt",
    ctx.mkIntSort(),
    ctx.mkRealSort()
) {
    override fun KContext.apply(arg: KExpr<KRealSort>): KApp<KIntSort, KRealSort> = mkRealToIntNoSimplify(arg)

    override fun <R> accept(visitor: KDeclVisitor<R>): R = visitor.visit(this)
}

class KRealIsIntDecl internal constructor(
    ctx: KContext
) : KFuncDecl1<KBoolSort, KRealSort>(
    ctx,
    "realIsInt",
    ctx.mkBoolSort(),
    ctx.mkRealSort()
) {
    override fun KContext.apply(arg: KExpr<KRealSort>): KApp<KBoolSort, KRealSort> = mkRealIsIntNoSimplify(arg)

    override fun <R> accept(visitor: KDeclVisitor<R>): R = visitor.visit(this)
}

class KRealNumDecl internal constructor(
    ctx: KContext,
    val value: String
) : KConstDecl<KRealSort>(ctx, value, ctx.mkRealSort()) {
    override fun apply(args: List<KExpr<*>>): KApp<KRealSort, *> = ctx.mkRealNum(value)

    override fun <R> accept(visitor: KDeclVisitor<R>): R = visitor.visit(this)
}
