# Direct Kotlin/JVM experiment

This is a standalone research compiler for a subset of Kotlin/JVM. Keep
the standard Kotlin compiler for builds. The experiment has no fallback
and can reject valid programs or accept invalid ones. It does not implement
general compiler plugins, diagnostics or incremental compilation.

The front end in `src` builds an index over an immutable classpath and resolves
fresh sources on one worker. The JVM backend in `backend` writes classes
and metadata with ASM. The worker publishes the complete directory in one
atomic move. The output path must be unused and exclusively owned.
The experiment reuses Kotlin's parser, metadata utilities and shaded ASM.
It does not run FIR or load reference output during direct compilation.

## Local check

From this directory with JDK 25 on PATH run `bash check.sh`. The script
looks for Kotlin 2.5.0 compiler-embeddable, stdlib, reflect, script-runtime, annotations 26.0.2
and kotlinx-coroutines-core-jvm 1.11.0 in the local Gradle cache. To use
an existing compiler classpath, set `KOTLIN_CP` and `KOTLIN_STDLIB` to
absolute paths. It does not download dependencies or change the Gradle build.

Each run builds both halves under a fresh `build/check.*` directory,
compiles the same fixtures independently with stock K2 and the direct
worker, compares every output byte, and checks rejection leaves no files.
The target uses JVM 25 and disables parameter, receiver and call assertions.
The experimental companion block and collection literal flags match the
metadata pre-release bit produced by the worker. These checks cover only the included fixtures.
