# Advanced usage

For basic KSMT usage, please refer to [Getting started](/docs/getting-started.md) guide.

Having tried the essential scenarios, find the [advanced example](/examples/src/main/kotlin/AdvancedExamples.kt) and proceed to advanced usage:

<!-- TOC -->
  * [Working with SMT formulas](#working-with-smt-formulas)
    * [Parsing formulas in SMT-LIB2 format](#parsing-formulas-in-smt-lib2-format)
    * [Real trigonometry](#real-trigonometry)
    * [Default simplification](#default-simplification)
    * [Manual simplification](#manual-simplification)
    * [Expression substitution](#expression-substitution)
  * [Working with SMT solvers](#working-with-smt-solvers)
    * [Solver configuration](#solver-configuration)
    * [Solver-independent models](#solver-independent-models)
    * [Solver runner](#solver-runner)
    * [Using custom solvers in a runner](#using-custom-solvers-in-a-runner)
    * [Solver portfolio](#solver-portfolio)
<!-- TOC -->

## Working with SMT formulas

Learn how to parse, simplify, and substitute expressions.

### Parsing formulas in SMT-LIB2 format

KSMT provides an API for parsing formulas in the SMT-LIB2 format.
Currently, KSMT provides a parser implemented on top of the Z3 solver API, and therefore `ksmt-z3` module is 
required for parsing.

```kotlin
val formula = """
    (declare-fun x () Int)
    (declare-fun y () Int)
    (assert (>= x y))
    (assert (>= y x))
"""
with(ctx) {
   val assertions = KZ3SMTLibParser().parse(formula)
}
```

### Real trigonometry

Use `mkRealPi()` for exact π. The following `KContext` methods take a real
expression and return a real expression. Angles are in radians. For degrees,
`toRadians()` builds the exact expression `x * π / 180`.

| Function | Builder | Inverse | Principal range of the inverse |
| --- | --- | --- | --- |
| Sine | `mkRealSin(x)` | `mkRealAsin(x)` | [−π/2, π/2] |
| Cosine | `mkRealCos(x)` | `mkRealAcos(x)` | [0, π] |
| Tangent | `mkRealTan(x)` | `mkRealAtan(x)` | (−π/2, π/2) |
| Cotangent | `mkRealCot(x)` | `mkRealAcot(x)` | (0, π) |
| Secant | `mkRealSec(x)` | `mkRealAsec(x)` | [0, π] excluding π/2 |
| Cosecant | `mkRealCsc(x)` | `mkRealAcsc(x)` | [−π/2, π/2] excluding 0 |

`mkRealExp(x)` builds the natural exponential eˣ. All these operations belong
to nonlinear real arithmetic with transcendental functions (`KTheory.NRAT`).

```kotlin
import io.ksmt.KContext
import io.ksmt.solver.KTheory
import io.ksmt.utils.KExprTheoryRequirement

fun main() = KContext().use { ctx ->
    with(ctx) {
        val angle = mkConst("angle", realSort)
        val height = mkRealNum(2) + mkRealCos(angle.toRadians())
        val aboveLimit = height gt mkRealNum(3)
        val requirements = KExprTheoryRequirement(ctx)
        requirements.apply(aboveLimit)
        check(KTheory.NRAT in requirements.usedTheories)
    }
}
```

The default simplifier uses [exact identities](../ksmt-core/src/main/kotlin/io/ksmt/expr/rewrite/simplify/Rules.md)
such as `exp(0) = 1` and `asin(−1) = −π/2`. Use the `NoSimplify` variant of
each builder, for example `mkRealAcosNoSimplify(x)`, to preserve the original
operation. A user-defined function named `sin` remains a separate symbol.

When rebuilding a term from its declaration, use `mkApp(mkRealPiDecl(), emptyList())`
or `mkApp(mkRealCosDecl(), listOf(x))`. To index cosine as an array, use
`mkArrayLambda(x.decl, mkRealCos(x))` with a fresh real constant `x`.
`mkConstApp` and `mkFunctionAsArray` treat their declarations as uninterpreted
symbols, so model completion may replace a built-in with a default value.

Add domain constraints explicitly when your formula requires a defined value.
For asin and acos, require −1 ≤ x ≤ 1. For asec and acsc, require x ≤ −1 or
x ≥ 1. Tangent and secant require a nonzero cosine, cotangent and cosecant a
nonzero sine. Outside these domains, the solver may assign an unspecified value.

`KTheory.NRAT` describes what a formula requires. A solver may support only
some of these operations. Accepting `optimizeForTheories` does not guarantee
support for every term in the formula. A supported query can still
return `UNKNOWN`. An unsupported operation raises
`KSolverUnsupportedFeatureException`. Use matching versions of the core and
runner on both ends when sending these expressions to a worker.

### Default simplification

By default, `KContext` attempts to apply lightweight simplifications when you create an expression. If you do not 
need simplifications, disable them using the `KContext.simplificationMode` parameter.

```kotlin
// Simplification is enabled by default
val simplifyingContext = KContext()

// Disable simplifications on a context level
val nonSimplifyingContext = KContext(simplificationMode = KContext.SimplificationMode.NO_SIMPLIFY)

val simplifiedExpr = with(simplifyingContext) {
   val a by boolSort
   !(a and falseExpr)
}

val nonSimplifiedExpr = with(nonSimplifyingContext) {
   val a by boolSort
   !(a and falseExpr)
}

println(nonSimplifiedExpr) // (not (and a false))
println(simplifiedExpr) // true
```

### Manual simplification

KSMT provides `KExprSimplifier`, so you can manually simplify an arbitrary expression.

```kotlin
// Context does not simplify expressions during creation
val ctx = KContext(simplificationMode = KContext.SimplificationMode.NO_SIMPLIFY)

with(ctx) {
   val a by boolSort
   val nonSimplifiedExpr = !(a and falseExpr)

   val simplifier = KExprSimplifier(ctx)
   val simplifiedExpr = simplifier.apply(nonSimplifiedExpr)

   println(nonSimplifiedExpr) // (not (and a false))
   println(simplifiedExpr) // true
}
```

### Expression substitution

KSMT provides `KExprSubstitutor`, so you can replace all the expression occurrences with another
expression.

```kotlin
val a by boolSort
val b by boolSort
val expr = !(a and b)

val substitutor = KExprSubstitutor(this).apply {
   // Substitute all occurrences of `b` with `false`
   substitute(b, falseExpr)
}

val exprAfterSubstitution = substitutor.apply(expr)

println(expr) // (not (and a b))
println(exprAfterSubstitution) // true
```

## Working with SMT solvers

Learn how to configure and run solvers, get models, and switch to portfolio mode. 

### Solver configuration

KSMT provides an API for modifying solver-specific parameters.
Since the parameters and their correct values are solver-specific,
KSMT does not perform any checks.
See corresponding solver documentation for a list of available options.

```kotlin
with(ctx) {
   KZ3Solver(this).use { solver ->
      solver.configure {
         // set Z3 solver `random_seed` parameter to 42 
         setZ3Option("random_seed", 42)
      }
   }
}
```

### Solver-independent models

By default, SMT solver models are lazily initialized.
The values of the declared variables are loaded from the underlying solver native model on demand.
Therefore, models become invalid as soon as the solver closes. Moreover, solvers like Bitwuzla invalidate their models 
each time `check-sat` is called.
To overcome these problems, KSMT provides the `KModel.detach` function that allows you to make the model independent of
the underlying native representation.

```kotlin
val a by boolSort
val b by boolSort
val expr = a and b

val (model, detachedModel) = KZ3Solver(this).use { solver ->
   solver.assert(expr)
   println(solver.check()) // SAT
   val model = solver.model()

   // Detach model from solver
   val detachedModel = model.detach()

   model to detachedModel
}

try {
   model.eval(expr)
} catch (ex: Exception) {
   println("Model no longer valid after solver close")
}

println(detachedModel.eval(expr)) // true
```

Note: it is recommended to use `KModel.detach` when you need to keep the model in a `List`, for example.

### Solver runner

SMT solvers may ignore timeouts, or they suddenly crash, thus interrupting the entire application process.
KSMT provides a process-based solver runner: it runs each solver in a separate process.

```kotlin
// Create a long-lived solver manager that manages a pool of solver workers
KSolverRunnerManager().use { solverManager ->

   // Use solver API as usual
   with(ctx) {
      val a by boolSort
      val b by boolSort
      val expr = a and b

      // Create solver using manager instead of direct constructor invocation
      solverManager.createSolver(this, KZ3Solver::class).use { solver ->
         solver.assert(expr)
         println(solver.check()) // SAT
      }
   }
}
```

### Using custom solvers in a runner

Solver runner also supports user-defined solvers. Custom solvers must be registered via `registerSolver` before being used in the runner.

```kotlin
// Create a long-lived solver manager that manages a pool of solver workers
KSolverRunnerManager().use { solverManager ->
   // Register the user-defined solver in a current manager
   solverManager.registerSolver(CustomZ3BasedSolver::class, KZ3SolverUniversalConfiguration::class)

   // Use solver API as usual
   with(ctx) {
      val a by boolSort
      val b by boolSort
      val expr = a and b

      // Create solver using manager instead of direct constructor invocation
      solverManager.createSolver(this, CustomZ3BasedSolver::class).use { solver ->
         solver.assert(expr)
         println(solver.check()) // SAT
      }
   }
}
```

### Solver portfolio

To run solvers in portfolio mode, i.e., to run them in parallel until you get the first result, try the following 
workflow, which is similar to using the solver runner:

```kotlin
// Create a long-lived portfolio solver manager that manages a pool of solver workers
KPortfolioSolverManager(
   // Solvers to include in portfolio
   listOf(KZ3Solver::class, CustomZ3BasedSolver::class)
).use { solverManager ->
   // Since we use the user-defined solver in our portfolio, we must register it in the current manager
   solverManager.registerSolver(CustomZ3BasedSolver::class, KZ3SolverUniversalConfiguration::class)

   // Use solver API as usual
   with(ctx) {
      val a by boolSort
      val b by boolSort
      val expr = a and b

      // Create portfolio solver using manager
      solverManager.createPortfolioSolver(this).use { solver ->
         solver.assert(expr)
         println(solver.check()) // SAT
      }
   }
}
```
