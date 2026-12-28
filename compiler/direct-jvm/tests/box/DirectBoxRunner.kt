import kotlin.system.exitProcess
import org.jetbrains.kotlin.platform.jvm.JvmPlatforms
import org.jetbrains.kotlin.test.backend.BlackBoxCodegenSuppressor
import org.jetbrains.kotlin.test.backend.handlers.JvmBoxRunner
import org.jetbrains.kotlin.test.builders.TestConfigurationBuilder
import org.jetbrains.kotlin.test.builders.jvmArtifactsHandlersStep
import org.jetbrains.kotlin.test.directives.ConfigurationDirectives.WITH_STDLIB
import org.jetbrains.kotlin.test.directives.JvmEnvironmentConfigurationDirectives.FULL_JDK
import org.jetbrains.kotlin.test.model.DependencyKind
import org.jetbrains.kotlin.test.model.FrontendKinds
import org.jetbrains.kotlin.test.runners.AbstractKotlinCompilerJvmTest
import org.jetbrains.kotlin.test.services.KotlinStandardLibrariesPathProvider
import org.jetbrains.kotlin.test.services.configuration.CommonEnvironmentConfigurator
import org.jetbrains.kotlin.test.services.configuration.JvmEnvironmentConfigurator
import org.jetbrains.kotlin.test.services.sourceProviders.CoroutineHelpersSourceFilesProvider
import org.opentest4j.TestAbortedException

/**
 * A box test whose only compilation step is the direct compiler. The stock
 * [JvmBoxRunner] verifies the class files and calls `box()`.
 *
 * `FULL_JDK` is a default because the direct compiler always compiles against
 * the running JDK. The upstream box tests default to a mock JDK instead.
 */
class DirectJvmBoxTest : AbstractKotlinCompilerJvmTest() {
    override fun createKotlinStandardLibrariesPathProvider(): KotlinStandardLibrariesPathProvider = DirectStandardLibraries

    override fun configure(builder: TestConfigurationBuilder): Unit = with(builder) {
        globalDefaults {
            frontend = FrontendKinds.FIR
            targetPlatform = JvmPlatforms.defaultJvmPlatform
            dependencyKind = DependencyKind.Binary
        }
        defaultDirectives {
            +WITH_STDLIB
            +FULL_JDK
        }
        useConfigurators(::CommonEnvironmentConfigurator, ::JvmEnvironmentConfigurator)
        useAdditionalSourceProviders(::CoroutineHelpersSourceFilesProvider)
        facadeStep(::DirectJvmFacade)
        jvmArtifactsHandlersStep { useHandlers(::JvmBoxRunner) }
        useFailureSuppressors(::BlackBoxCodegenSuppressor)
    }
}

private enum class Outcome { PASS, FAIL, DECLINED, SKIPPED }

private class Result(val outcome: Outcome, val detail: String = "")

/**
 * Not every normal return is a pass. The framework returns normally for a
 * test it skipped and for a muted test that failed, so a pass also needs the
 * facade to have compiled a module of a test that is not muted for JVM. A
 * failure before the facade ran cannot be the compiler's and is a skip.
 */
private fun run(path: String): Result {
    DirectRun.reset()
    val test = DirectJvmBoxTest()
    test.initTestInfo(testInfo("DirectJvmBoxTest", path))
    val failure = try {
        test.runTest(path)
        null
    } catch (e: Throwable) {
        e
    }
    val problems = failure?.unfold()?.toList().orEmpty()
    val declined = problems.filterIsInstance<DirectDeclined>().firstOrNull()
    return when {
        DirectRun.mutedForJvm -> Result(Outcome.SKIPPED, "muted for the JVM backend")
        declined != null -> Result(Outcome.DECLINED, declined.message.orEmpty())
        problems.any { it is TestAbortedException } -> Result(Outcome.SKIPPED, "not a JVM test")
        // The test data can be newer than the framework, which then rejects a directive it does not know.
        failure != null && !DirectRun.reachedFacade -> Result(Outcome.SKIPPED, "framework: ${failure.summary()}")
        failure != null -> Result(Outcome.FAIL, failure.summary())
        DirectRun.admittedModules == 0 -> Result(Outcome.SKIPPED, "no module reached the compiler")
        else -> Result(Outcome.PASS)
    }
}

/**
 * Runs every test under the given paths and checks the result against the
 * list of passing tests: a failure, a listed test that no longer passes and
 * an unlisted test that passes all fail the run. `--update` adds the unlisted
 * passing tests and never removes a line.
 */
fun main(args: Array<String>) {
    val arguments = RunnerArguments(args)
    val results = LinkedHashMap<String, Result>()
    for (path in testFiles(arguments.roots, arguments.only)) {
        val result = run(path)
        results[path] = result
        if (result.outcome == Outcome.PASS || result.outcome == Outcome.FAIL) println("${result.outcome} $path ${result.detail}".trim())
    }
    arguments.report?.writeText(results.entries.joinToString("") { (path, result) -> "${result.outcome}\t$path\t${result.detail}\n" })

    val counts = Outcome.entries.associateWith { outcome -> results.values.count { it.outcome == outcome } }
    println(counts.entries.joinToString(" ", "tests=${results.size} ") { "${it.key.name.lowercase()}=${it.value}" })
    val stages = results.values.filter { it.outcome == Outcome.DECLINED }.groupingBy { it.detail.substringBefore(": ") }.eachCount()
    println(stages.entries.sortedByDescending { it.value }.joinToString(" ", "declined by stage: ") { "${it.key}=${it.value}" })

    val listed = arguments.list.tests
    val passed = results.filterValues { it.outcome == Outcome.PASS }.keys
    val failed = results.filterValues { it.outcome == Outcome.FAIL }.keys
    // A listed test outside this run's selection is not judged.
    val lost = listed.filter { it in results && it !in passed }
    val unlisted = passed - listed
    if (arguments.update && unlisted.isNotEmpty()) {
        arguments.list.write(listed + unlisted)
        println("Added ${unlisted.size} tests to the list")
    }
    for (path in failed) println("FAILED $path: ${results.getValue(path).detail}")
    for (path in lost) println("LOST $path: ${results.getValue(path).outcome} ${results.getValue(path).detail}".trim())
    if (!arguments.update) for (path in unlisted) println("UNLISTED $path passes. Run with --update to record it.")
    exitProcess(if (failed.isEmpty() && lost.isEmpty() && (arguments.update || unlisted.isEmpty())) 0 else 1)
}
