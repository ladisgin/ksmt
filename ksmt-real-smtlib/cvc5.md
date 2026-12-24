# Real trigonometry with cvc5

`KCvc5RealSolver` calls an external [cvc5](https://github.com/cvc5/cvc5/releases)
executable with `--lang=smt2`. Install cvc5 separately and put it on `PATH`
or pass its path as the second constructor argument. Tested with cvc5 1.4.0.
This adapter uses `QF_NRAT` and the exact constant `real.pi`. It works
independently of the JNI bindings in `ksmt-cvc5`.

```kotlin
import io.ksmt.KContext
import io.ksmt.solver.KSolverStatus
import io.ksmt.solver.real.KCvc5RealSolver
import kotlin.time.Duration.Companion.seconds

fun main() = KContext().use { ctx ->
    with(ctx) {
        val x = mkConst("x", realSort)
        KCvc5RealSolver(ctx).use { solver ->
            solver.assert(listOf(x gt mkRealNum(0), x lt mkRealNum(1)))
            solver.assert(solver.trig.sin(x) gt mkRealNum(1, 2))
            when (solver.check(2.seconds)) {
                KSolverStatus.SAT -> println(solver.getRationalValue(x, 2.seconds))
                KSolverStatus.UNSAT -> println("No solution")
                KSolverStatus.UNKNOWN -> println(solver.reasonOfUnknown())
            }
        }
    }
}
```

`sin` and `cos` use radians. Use `sinDegrees` and `cosDegrees` for degrees.
Transcendental queries can return `UNKNOWN`. After `SAT`, `getRationalValue`
runs a fresh query and can return `null` for symbolic answers such as
`real.pi`. Separate calls can choose different models.

To include the native tests, run the following from the repository root.

```sh
KSMT_CVC5_EXECUTABLE="$(command -v cvc5)" ./gradlew :ksmt-real-smtlib:test --rerun-tasks
```
