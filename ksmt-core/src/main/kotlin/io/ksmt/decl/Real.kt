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

sealed class KRealUnaryDecl(ctx: KContext, name: String) :
    KFuncDecl1<KRealSort, KRealSort>(ctx, name, ctx.realSort, ctx.realSort)

class KRealSinDecl internal constructor(ctx: KContext) : KRealUnaryDecl(ctx, "sin") {
    override fun KContext.apply(arg: KExpr<KRealSort>): KApp<KRealSort, KRealSort> = mkRealSinNoSimplify(arg)
    override fun <R> accept(visitor: KDeclVisitor<R>): R = visitor.visit(this)
}
class KRealCosDecl internal constructor(ctx: KContext) : KRealUnaryDecl(ctx, "cos") {
    override fun KContext.apply(arg: KExpr<KRealSort>): KApp<KRealSort, KRealSort> = mkRealCosNoSimplify(arg)
    override fun <R> accept(visitor: KDeclVisitor<R>): R = visitor.visit(this)
}
class KRealTanDecl internal constructor(ctx: KContext) : KRealUnaryDecl(ctx, "tan") {
    override fun KContext.apply(arg: KExpr<KRealSort>): KApp<KRealSort, KRealSort> = mkRealTanNoSimplify(arg)
    override fun <R> accept(visitor: KDeclVisitor<R>): R = visitor.visit(this)
}
class KRealCotDecl internal constructor(ctx: KContext) : KRealUnaryDecl(ctx, "cot") {
    override fun KContext.apply(arg: KExpr<KRealSort>): KApp<KRealSort, KRealSort> = mkRealCotNoSimplify(arg)
    override fun <R> accept(visitor: KDeclVisitor<R>): R = visitor.visit(this)
}
class KRealSecDecl internal constructor(ctx: KContext) : KRealUnaryDecl(ctx, "sec") {
    override fun KContext.apply(arg: KExpr<KRealSort>): KApp<KRealSort, KRealSort> = mkRealSecNoSimplify(arg)
    override fun <R> accept(visitor: KDeclVisitor<R>): R = visitor.visit(this)
}
class KRealCscDecl internal constructor(ctx: KContext) : KRealUnaryDecl(ctx, "csc") {
    override fun KContext.apply(arg: KExpr<KRealSort>): KApp<KRealSort, KRealSort> = mkRealCscNoSimplify(arg)
    override fun <R> accept(visitor: KDeclVisitor<R>): R = visitor.visit(this)
}
class KRealAsinDecl internal constructor(ctx: KContext) : KRealUnaryDecl(ctx, "asin") {
    override fun KContext.apply(arg: KExpr<KRealSort>): KApp<KRealSort, KRealSort> = mkRealAsinNoSimplify(arg)
    override fun <R> accept(visitor: KDeclVisitor<R>): R = visitor.visit(this)
}
class KRealAcosDecl internal constructor(ctx: KContext) : KRealUnaryDecl(ctx, "acos") {
    override fun KContext.apply(arg: KExpr<KRealSort>): KApp<KRealSort, KRealSort> = mkRealAcosNoSimplify(arg)
    override fun <R> accept(visitor: KDeclVisitor<R>): R = visitor.visit(this)
}
class KRealAtanDecl internal constructor(ctx: KContext) : KRealUnaryDecl(ctx, "atan") {
    override fun KContext.apply(arg: KExpr<KRealSort>): KApp<KRealSort, KRealSort> = mkRealAtanNoSimplify(arg)
    override fun <R> accept(visitor: KDeclVisitor<R>): R = visitor.visit(this)
}
class KRealAcotDecl internal constructor(ctx: KContext) : KRealUnaryDecl(ctx, "acot") {
    override fun KContext.apply(arg: KExpr<KRealSort>): KApp<KRealSort, KRealSort> = mkRealAcotNoSimplify(arg)
    override fun <R> accept(visitor: KDeclVisitor<R>): R = visitor.visit(this)
}
class KRealAsecDecl internal constructor(ctx: KContext) : KRealUnaryDecl(ctx, "asec") {
    override fun KContext.apply(arg: KExpr<KRealSort>): KApp<KRealSort, KRealSort> = mkRealAsecNoSimplify(arg)
    override fun <R> accept(visitor: KDeclVisitor<R>): R = visitor.visit(this)
}
class KRealAcscDecl internal constructor(ctx: KContext) : KRealUnaryDecl(ctx, "acsc") {
    override fun KContext.apply(arg: KExpr<KRealSort>): KApp<KRealSort, KRealSort> = mkRealAcscNoSimplify(arg)
    override fun <R> accept(visitor: KDeclVisitor<R>): R = visitor.visit(this)
}
class KRealExpDecl internal constructor(ctx: KContext) : KRealUnaryDecl(ctx, "exp") {
    override fun KContext.apply(arg: KExpr<KRealSort>): KApp<KRealSort, KRealSort> = mkRealExpNoSimplify(arg)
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
