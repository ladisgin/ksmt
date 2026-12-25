# Quantifier-free real SMT-LIB queries

This optional JVM module provides a shared query encoder and process runner for
standalone solvers. Use a backend adapter to create a solver. The shared
`KRealSmtSolver` constructor is internal. Each adapter supplies the SMT-LIB
logic, spelling of π, command-line arguments, and policy for transcendental
SAT answers. The shared module builds and runs its tests without solver binaries.

## Formula support

Use a single `KContext` for the solver, its variables and assumptions.
Instances of `KRealTrig` in the same context share identical terms.
`KRealTrig` provides `pi`, `sin` and `cos` in radians, plus `radians`, `sinDegrees`
and `cosDegrees`. The conversion multiplies by the solver's π and divides by
180. The KSMT custom terms reject unrelated transformers so an unaware backend
cannot silently replace a trigonometric function with an uninterpreted one.

The encoder accepts real and Boolean variables, exact rational literals,
addition, subtraction, negation, multiplication, division by a nonzero
numeral, comparisons, equality, distinct, Boolean connectives and ite.
Unsupported terms produce `UNKNOWN` on `check` and an exception on `toSmtLib`.
The limits are 96 levels, 32,768 expanded term occurrences, 4,096 bits
for the magnitude of each numerator and denominator and 1 MiB per script.

The encoder receives the expressions after KContext simplification. For
literal comparisons such as 2/4 = 1/2, use reduced fractions or construct
the query in `KContext.SimplificationMode.NO_SIMPLIFY` to avoid folding
different representations before they reach the encoder.

## Results and limits

Each check starts a fresh process with the current assertion stack and any
one-shot assumptions. Supply a finite timeout to bound the wait. A missing
executable, timeout, nonzero exit, diagnostics on stderr, or an unexpected
response yields UNKNOWN. The output limit is 16 KiB. Run trusted executables
only. These limits do not sandbox processes or cap their disk or memory use.

After a raw SAT reply, `getRationalValue` repeats the query with the same
assumptions and requests one real variable. It returns an exact rational
candidate or null. Calls can select different models. Check candidates in the
application, especially when check returned UNKNOWN. The module does not
provide `KModel`, tracked assertions, unsat cores, or runner serialization.
Use `toSmtLib` to inspect the active assertions without temporary assumptions.

Run the shared tests from the repository root with JDK 17.

```sh
./gradlew :ksmt-real-smtlib:test
```
