package io.ksmt.solver.cvc5

import io.ksmt.KContext
import io.ksmt.solver.KSolverStatus
import io.ksmt.solver.KSolverUnsupportedFeatureException
import io.ksmt.solver.KTheory
import io.ksmt.solver.smtLib2String
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class LogicTest {
    private val ctx = KContext()
    private val solver = KCvc5Solver(ctx)

    @Test
    fun rejectedBuiltinDoesNotEnterTheNextModel() = with(ctx) {
        val invalid = mkConstApp(mkRealPiDecl())
        assertFailsWith<KSolverUnsupportedFeatureException> { solver.assert(invalid eq mkRealNum(3)) }

        val x = mkConst("x", realSort)
        solver.assert(x eq mkRealNum(1))
        assertEquals(KSolverStatus.SAT, solver.check())
        val model = solver.model().detach()
        assertEquals(setOf(x.decl), model.declarations)
        assertEquals(mkRealNum(1), model.eval(x))
    }

    @Test
    fun testSetAllLogic() {
        solver.configure {
            optimizeForTheories(theories = null, quantifiersAllowed = false)
        }

        assertEquals("QF_ALL", solver.nativeSolver().getLogic())
    }

    @Test
    fun testSetPropLogic() {
        solver.configure {
            optimizeForTheories(theories = emptySet(), quantifiersAllowed = false)
        }

        assertEquals("QF_SAT", solver.nativeSolver().getLogic())
    }

    @Test
    fun testSetSpecificLogic() {
        solver.configure {
            optimizeForTheories(theories = setOf(KTheory.BV, KTheory.UF, KTheory.Array), quantifiersAllowed = false)
        }

        assertEquals("QF_AUFBV", solver.nativeSolver().getLogic())
    }

    @Test
    fun testSetSupportedLogic() {
        solver.configure {
            optimizeForTheories(theories = KTheory.values().toSet(), quantifiersAllowed = false)
        }

        val expected = KTheory.values().toSet().smtLib2String(quantifiersAllowed = false)
        assertEquals(expected, solver.nativeSolver().getLogic())
    }
}
