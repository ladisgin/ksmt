package io.ksmt.solver.util

import io.ksmt.decl.KDeclVisitor
import io.ksmt.decl.KRealPiDecl
import io.ksmt.decl.KRealUnaryDecl
import io.ksmt.solver.KSolverUnsupportedFeatureException

/**
 * Converts declarations to solver symbols. Transcendental operators have their own
 * expression translations and must never be declared as uninterpreted symbols.
 */
interface KSolverDeclInternalizer<T> : KDeclVisitor<T> {
    override fun visit(decl: KRealPiDecl): T =
        throw KSolverUnsupportedFeatureException("Cannot declare π as a variable")

    override fun visit(decl: KRealUnaryDecl): T =
        throw KSolverUnsupportedFeatureException("Cannot declare ${decl.name} as an uninterpreted function")
}
