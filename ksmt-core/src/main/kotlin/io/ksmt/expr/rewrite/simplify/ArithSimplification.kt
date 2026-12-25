package io.ksmt.expr.rewrite.simplify

import io.ksmt.KContext
import io.ksmt.expr.KDivArithExpr
import io.ksmt.expr.KExpr
import io.ksmt.expr.KRealNumExpr
import io.ksmt.expr.KRealPiExpr
import io.ksmt.sort.KArithSort
import io.ksmt.sort.KBoolSort
import io.ksmt.sort.KIntSort
import io.ksmt.sort.KRealSort
import io.ksmt.utils.ArithUtils.bigIntegerValue
import io.ksmt.utils.ArithUtils.toRealValue

fun <T : KArithSort> KContext.simplifyArithUnaryMinus(arg: KExpr<T>): KExpr<T> =
    simplifyArithUnaryMinusLight(arg, ::mkArithUnaryMinusNoSimplify)

fun <T : KArithSort> KContext.simplifyArithAdd(args: List<KExpr<T>>): KExpr<T> =
    simplifyArithAddLight(args, ::mkArithAddNoSimplify)

fun <T : KArithSort> KContext.simplifyArithSub(args: List<KExpr<T>>): KExpr<T> =
    rewriteArithSub(args, KContext::simplifyArithAdd, KContext::simplifyArithUnaryMinus)

fun <T : KArithSort> KContext.simplifyArithMul(args: List<KExpr<T>>): KExpr<T> =
    simplifyArithMulLight(args, ::mkArithMulNoSimplify)

fun <T : KArithSort> KContext.simplifyArithDiv(lhs: KExpr<T>, rhs: KExpr<T>): KExpr<T> =
    simplifyArithDivLight(lhs, rhs, KContext::simplifyArithUnaryMinus, ::mkArithDivNoSimplify)

fun <T : KArithSort> KContext.simplifyArithPower(lhs: KExpr<T>, rhs: KExpr<T>): KExpr<T> =
    simplifyArithPowerLight(lhs, rhs, ::mkArithPowerNoSimplify)

fun <T : KArithSort> KContext.simplifyArithLe(lhs: KExpr<T>, rhs: KExpr<T>): KExpr<KBoolSort> =
    simplifyArithLeLight(lhs, rhs, ::mkArithLeNoSimplify)

fun <T : KArithSort> KContext.simplifyArithLt(lhs: KExpr<T>, rhs: KExpr<T>): KExpr<KBoolSort> =
    simplifyArithLtLight(lhs, rhs, ::mkArithLtNoSimplify)

fun <T : KArithSort> KContext.simplifyArithGe(lhs: KExpr<T>, rhs: KExpr<T>): KExpr<KBoolSort> =
    rewriteArithGe(lhs, rhs, KContext::simplifyArithLe)

fun <T : KArithSort> KContext.simplifyArithGt(lhs: KExpr<T>, rhs: KExpr<T>): KExpr<KBoolSort> =
    rewriteArithGt(lhs, rhs, KContext::simplifyArithLt)

fun KContext.simplifyIntMod(lhs: KExpr<KIntSort>, rhs: KExpr<KIntSort>): KExpr<KIntSort> =
    simplifyIntModLight(lhs, rhs, ::mkIntModNoSimplify)

fun KContext.simplifyIntRem(lhs: KExpr<KIntSort>, rhs: KExpr<KIntSort>): KExpr<KIntSort> =
    simplifyIntRemLight(lhs, rhs, ::mkIntRemNoSimplify)

fun KContext.simplifyIntToReal(arg: KExpr<KIntSort>): KExpr<KRealSort> =
    simplifyIntToRealLight(arg, ::mkIntToRealNoSimplify)

fun KContext.simplifyRealIsInt(arg: KExpr<KRealSort>): KExpr<KBoolSort> =
    simplifyRealIsIntLight(arg, ::mkRealIsIntNoSimplify)

fun KContext.simplifyRealToInt(arg: KExpr<KRealSort>): KExpr<KIntSort> =
    simplifyRealToIntLight(arg, ::mkRealToIntNoSimplify)

private fun KExpr<KRealSort>.isRealZero(): Boolean =
    this is KRealNumExpr && numerator.bigIntegerValue.signum() == 0 && denominator.bigIntegerValue.signum() != 0

private const val QUARTERS_PER_PI = 4

private fun KContext.halfPi() = mkRealPi() / mkRealNum(2)
private fun KContext.quarterPi() = mkRealPi() / mkRealNum(QUARTERS_PER_PI)

private fun KExpr<*>.integerLiteral(): Int? =
    if (this is KRealNumExpr && denominator.bigIntegerValue.signum() != 0) toRealValue().smallIntValue() else null

private fun KExpr<KRealSort>.isHalfPi(): Boolean =
    this is KDivArithExpr<*> && lhs is KRealPiExpr && rhs.integerLiteral() == 2

private fun KExpr<KRealSort>.isQuarterPi(): Boolean =
    this is KDivArithExpr<*> && lhs is KRealPiExpr && rhs.integerLiteral() == QUARTERS_PER_PI

fun KContext.simplifyRealSin(arg: KExpr<KRealSort>): KExpr<KRealSort> {
    ensureContextMatch(arg)
    return when {
        arg is KRealPiExpr || arg.isRealZero() -> mkRealNum(0)
        arg.isHalfPi() -> mkRealNum(1)
        else -> mkRealSinNoSimplify(arg)
    }
}

fun KContext.simplifyRealCos(arg: KExpr<KRealSort>): KExpr<KRealSort> {
    ensureContextMatch(arg)
    return when {
        arg is KRealPiExpr -> mkRealNum(-1)
        arg.isRealZero() -> mkRealNum(1)
        arg.isHalfPi() -> mkRealNum(0)
        else -> mkRealCosNoSimplify(arg)
    }
}

fun KContext.simplifyRealTan(arg: KExpr<KRealSort>): KExpr<KRealSort> {
    ensureContextMatch(arg)
    return when {
        arg is KRealPiExpr || arg.isRealZero() -> mkRealNum(0)
        arg.isQuarterPi() -> mkRealNum(1)
        else -> mkRealTanNoSimplify(arg)
    }
}

fun KContext.simplifyRealCot(arg: KExpr<KRealSort>): KExpr<KRealSort> {
    ensureContextMatch(arg)
    return when {
        arg.isHalfPi() -> mkRealNum(0)
        arg.isQuarterPi() -> mkRealNum(1)
        else -> mkRealCotNoSimplify(arg)
    }
}

fun KContext.simplifyRealSec(arg: KExpr<KRealSort>): KExpr<KRealSort> {
    ensureContextMatch(arg)
    return when {
        arg is KRealPiExpr -> mkRealNum(-1)
        arg.isRealZero() -> mkRealNum(1)
        else -> mkRealSecNoSimplify(arg)
    }
}

fun KContext.simplifyRealCsc(arg: KExpr<KRealSort>): KExpr<KRealSort> {
    ensureContextMatch(arg)
    return if (arg.isHalfPi()) mkRealNum(1) else mkRealCscNoSimplify(arg)
}

fun KContext.simplifyRealAsin(arg: KExpr<KRealSort>): KExpr<KRealSort> {
    ensureContextMatch(arg)
    return when (arg.integerLiteral()) {
        0 -> mkRealNum(0)
        1 -> halfPi()
        -1 -> -halfPi()
        else -> mkRealAsinNoSimplify(arg)
    }
}

fun KContext.simplifyRealAcos(arg: KExpr<KRealSort>): KExpr<KRealSort> {
    ensureContextMatch(arg)
    return when (arg.integerLiteral()) {
        0 -> halfPi()
        1 -> mkRealNum(0)
        -1 -> mkRealPi()
        else -> mkRealAcosNoSimplify(arg)
    }
}

fun KContext.simplifyRealAtan(arg: KExpr<KRealSort>): KExpr<KRealSort> {
    ensureContextMatch(arg)
    return when (arg.integerLiteral()) {
        0 -> mkRealNum(0)
        1 -> quarterPi()
        -1 -> -quarterPi()
        else -> mkRealAtanNoSimplify(arg)
    }
}

fun KContext.simplifyRealAcot(arg: KExpr<KRealSort>): KExpr<KRealSort> {
    ensureContextMatch(arg)
    return when (arg.integerLiteral()) {
        0 -> halfPi()
        1 -> quarterPi()
        -1 -> mkRealPi() - quarterPi()
        else -> mkRealAcotNoSimplify(arg)
    }
}

fun KContext.simplifyRealAsec(arg: KExpr<KRealSort>): KExpr<KRealSort> {
    ensureContextMatch(arg)
    return when (arg.integerLiteral()) {
        1 -> mkRealNum(0)
        -1 -> mkRealPi()
        else -> mkRealAsecNoSimplify(arg)
    }
}

fun KContext.simplifyRealAcsc(arg: KExpr<KRealSort>): KExpr<KRealSort> {
    ensureContextMatch(arg)
    return when (arg.integerLiteral()) {
        1 -> halfPi()
        -1 -> -halfPi()
        else -> mkRealAcscNoSimplify(arg)
    }
}

fun KContext.simplifyRealExp(arg: KExpr<KRealSort>): KExpr<KRealSort> {
    ensureContextMatch(arg)
    return if (arg.isRealZero()) mkRealNum(1) else mkRealExpNoSimplify(arg)
}
