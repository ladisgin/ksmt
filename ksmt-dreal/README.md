# dReal 4 for KSMT

This module runs the dReal 4 command-line solver on a quantifier-free real
arithmetic query. Install the executable separately. A bounded example with
the interval API follows.

```kotlin
import io.ksmt.KContext
import io.ksmt.solver.dreal.KDRealResult
import io.ksmt.solver.dreal.KDRealSolver
import kotlin.time.Duration.Companion.seconds

fun main() = KContext().use { ctx ->
    with(ctx) {
        val x = mkConst("x", realSort)
        KDRealSolver(ctx, "dreal").use { solver ->
            solver.configure { precision = 1e-6 }
            solver.assert(listOf(mkRealNum(1) le x, x le mkRealNum(2), x * x eq mkRealNum(2)))
            when (val result = solver.checkInterval(10.seconds)) {
                is KDRealResult.DeltaSat -> println(result.intervals.getValue(x.decl))
                is KDRealResult.Unknown -> println(result.reason)
                KDRealResult.Unsat -> println("unsat")
                KDRealResult.UnverifiedUnsat -> println("unchecked unsat")
            }
        }
    }
}
```

A box reports the solver's candidate for the weakened formula. Rounding
can invalidate even that weaker condition on the original inputs. Check
candidates in the application before using them as witnesses. The ordinary `KSolver.check`
and `checkWithAssumptions` methods map delta-sat to `UNKNOWN`.

dReal 4.21.06.2 can round intermediate constant sums even when all given
literals are exact. Use `KDRealSolver(ctx, "dreal", ::KZ3Solver)` with
`io.ksmt.solver.z3.KZ3Solver` to independently check a negative answer on
the original KSMT expressions within the remaining timeout. The verifier
receives fresh names to keep distinct declarations separate even when
their input names coincide. Only agreement
produces `UNSAT`. Without confirmation, `checkInterval` returns
`UnverifiedUnsat` and `check` returns `UNKNOWN`.

Exact models, tracked assertions and cores are unsupported.
Scopes and temporary assumptions are applied to a fresh process per query.

The encoder supports real variables, exact finite binary64 numerals,
addition, subtraction, multiplication, division by a constant with an
exact finite binary64 reciprocal, comparisons, equality and Boolean
connectives. Other terms, incomplete or unbounded interval boxes, missing
executables, errors and timeouts give `Unknown`. Keep formulas bounded.
A query is limited to 256 variables, depth 96, 32,768 term occurrences and
1 MiB. Solver responses are limited to 1 MiB. The process uses
`--precision DELTA --model FILE` and the dReal 4.21.06.2 text protocol.

Run `./gradlew :ksmt-dreal:test`. Set `KSMT_DREAL_TEST_EXECUTABLE` to the
absolute executable path to include the native tests. Use `--rerun-tasks`
after changing the executable.
