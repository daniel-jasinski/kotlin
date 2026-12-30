import kotlin.system.exitProcess
import org.jetbrains.kotlin.cli.pipeline.jvm.JvmFrontendPipelineArtifact
import org.jetbrains.kotlin.cli.pipeline.jvm.JvmFrontendPipelinePhase
import org.jetbrains.kotlin.config.JvmTarget
import org.jetbrains.kotlin.platform.jvm.JvmPlatforms
import org.jetbrains.kotlin.test.TestInfrastructureInternals
import org.jetbrains.kotlin.test.backend.BlackBoxCodegenSuppressor
import org.jetbrains.kotlin.test.backend.handlers.JvmBoxRunner
import org.jetbrains.kotlin.test.backend.handlers.NoFirCompilationErrorsHandler
import org.jetbrains.kotlin.test.backend.ir.CodegenCliJvmFacade
import org.jetbrains.kotlin.test.backend.ir.LoweringCliJvmFacade
import org.jetbrains.kotlin.test.builders.TestConfigurationBuilder
import org.jetbrains.kotlin.test.builders.firHandlersStep
import org.jetbrains.kotlin.test.builders.jvmArtifactsHandlersStep
import org.jetbrains.kotlin.test.directives.ConfigurationDirectives.WITH_STDLIB
import org.jetbrains.kotlin.test.directives.JvmEnvironmentConfigurationDirectives.FULL_JDK
import org.jetbrains.kotlin.test.directives.JvmEnvironmentConfigurationDirectives.JVM_TARGET
import org.jetbrains.kotlin.test.frontend.fir.Fir2IrCliJvmFacade
import org.jetbrains.kotlin.test.frontend.fir.FirCliFacade
import org.jetbrains.kotlin.test.model.DependencyKind
import org.jetbrains.kotlin.test.model.FrontendKinds
import org.jetbrains.kotlin.test.model.TestModule
import org.jetbrains.kotlin.test.runners.AbstractKotlinCompilerJvmTest
import org.jetbrains.kotlin.test.services.KotlinStandardLibrariesPathProvider
import org.jetbrains.kotlin.test.services.MetaTestConfigurator
import org.jetbrains.kotlin.test.services.ServiceRegistrationData
import org.jetbrains.kotlin.test.services.SplittingModuleTransformerForBoxTests
import org.jetbrains.kotlin.test.services.SplittingTestConfigurator
import org.jetbrains.kotlin.test.services.TestServices
import org.jetbrains.kotlin.test.services.configuration.CommonEnvironmentConfigurator
import org.jetbrains.kotlin.test.services.configuration.JvmEnvironmentConfigurator
import org.jetbrains.kotlin.test.services.sourceProviders.CoroutineHelpersSourceFilesProvider
import org.jetbrains.kotlin.test.services.moduleStructure
import org.opentest4j.TestAbortedException

/** Which modules of a test the direct compiler gets. K2 compiles the others. */
enum class Share {
    ALL, LIBRARIES, USERS, NONE;

    fun has(module: TestModule, testServices: TestServices): Boolean = when (this) {
        ALL -> true
        LIBRARIES -> testServices.moduleStructure.modules.any { user -> user.allDependencies.any { it.dependencyModule == module } }
        USERS -> !LIBRARIES.has(module, testServices)
        NONE -> false
    }
}

/**
 * The framework gives a facade any earlier artifact of the kind it takes,
 * so without this K2 would compile the sources of every module again and
 * replace the output of the direct compiler.
 */
private class RemainingModules(testServices: TestServices, private val share: Share) :
    FirCliFacade<JvmFrontendPipelinePhase, JvmFrontendPipelineArtifact>(testServices, JvmFrontendPipelinePhase) {
    override fun shouldTransform(module: TestModule): Boolean = !share.has(module, testServices) && super.shouldTransform(module)
}

/** A test of one module has nothing that K2 could compile against. */
@TestInfrastructureInternals
private class OnlyWithLibrary(testServices: TestServices) : MetaTestConfigurator(testServices) {
    override val additionalServices: List<ServiceRegistrationData> get() = SplittingTestConfigurator(testServices).additionalServices

    override fun shouldSkipTest(): Boolean = testServices.moduleStructure.modules.size < 2
}

/**
 * A box test with the direct compiler in place of K2, at least for the
 * modules in its [share]. The stock [JvmBoxRunner] verifies the class files
 * and calls `box()`. With [split], a test of several files becomes one of two
 * modules as upstream does it: the file with `box()` is the second module.
 *
 * `FULL_JDK` is a default because the direct compiler always compiles against
 * the running JDK. The upstream box tests default to a mock JDK instead.
 */
class DirectJvmBoxTest(private val share: Share, private val split: Boolean) : AbstractKotlinCompilerJvmTest() {
    override fun createKotlinStandardLibrariesPathProvider(): KotlinStandardLibrariesPathProvider = DirectStandardLibraries

    @OptIn(TestInfrastructureInternals::class)
    override fun configure(builder: TestConfigurationBuilder): Unit = with(builder) {
        globalDefaults {
            frontend = FrontendKinds.FIR
            targetPlatform = JvmPlatforms.defaultJvmPlatform
            dependencyKind = DependencyKind.Binary
        }
        defaultDirectives {
            +WITH_STDLIB
            +FULL_JDK
            // K2 inlines only bytecode of its own target or an older one.
            if (share != Share.ALL) JVM_TARGET with JvmTarget.JVM_25
        }
        useConfigurators(::CommonEnvironmentConfigurator, ::JvmEnvironmentConfigurator)
        useAdditionalSourceProviders(::CoroutineHelpersSourceFilesProvider)
        facadeStep { DirectJvmFacade(it, share) }
        if (share != Share.ALL) {
            if (split) {
                useModuleStructureTransformers(::SplittingModuleTransformerForBoxTests)
                useMetaTestConfigurators(::OnlyWithLibrary)
            }
            facadeStep { RemainingModules(it, share) }
            firHandlersStep { useHandlers(::NoFirCompilationErrorsHandler) }
            facadeStep(::Fir2IrCliJvmFacade)
            facadeStep(::LoweringCliJvmFacade)
            facadeStep(::CodegenCliJvmFacade)
        }
        jvmArtifactsHandlersStep { useHandlers(::JvmBoxRunner) }
        useFailureSuppressors(::BlackBoxCodegenSuppressor)
    }
}

private enum class Outcome { PASS, FAIL, DIFFERS, DECLINED, SKIPPED }

private class Result(val outcome: Outcome, val detail: String = "")

/**
 * Not every normal return is a pass. The framework returns normally for a
 * test it skipped and for a muted test that failed, so a pass also needs the
 * facade to have compiled a module of a test that is not muted for JVM. A
 * failure before the facade ran cannot be the compiler's and is a skip.
 */
private fun run(path: String, share: Share, split: Boolean): Result {
    val run = DirectRun.start()
    val test = DirectJvmBoxTest(share, split)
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
        run.mutedForJvm -> Result(Outcome.SKIPPED, "muted for the JVM backend")
        declined != null -> Result(Outcome.DECLINED, declined.message.orEmpty())
        problems.any { it is TestAbortedException } -> Result(Outcome.SKIPPED, "not a JVM test")
        // The test data can be newer than the framework, which then rejects a directive it does not know.
        failure != null && !run.reachedFacade -> Result(Outcome.SKIPPED, "framework: ${failure.summary()}")
        failure != null && run.otherShape -> Result(Outcome.DECLINED, "setup: code generation flags")
        failure != null -> Result(Outcome.FAIL, failure.summary())
        run.admittedModules == 0 && share != Share.NONE -> Result(Outcome.SKIPPED, "no module reached the compiler")
        else -> Result(Outcome.PASS)
    }
}

/**
 * Runs every test under the given paths and checks the result against the
 * list of passing tests: a failure, a listed test that no longer passes and
 * an unlisted test that passes all fail the run. `--update` adds the unlisted
 * passing tests and never removes a line. A test in the list of known
 * differences has to fail, and does not count as a failure.
 *
 * With `--consumer` K2 compiles the modules that use others, and with `--user`
 * it compiles the ones they use. A test that fails is run once more by K2
 * alone, and skipped if it fails again: some need libraries of this checkout,
 * and the runner has the released ones.
 */
fun main(args: Array<String>) {
    val arguments = RunnerArguments(args)
    val differs = arguments.differs
    val results = runTests(testFiles(arguments.roots, arguments.only), arguments.workers) { path ->
        val split = arguments.share != Share.ALL
        val result = run(path, arguments.share, split)
        if (result.outcome == Outcome.FAIL && run(path, Share.NONE, split).outcome != Outcome.PASS) Result(Outcome.SKIPPED, "fails with K2 alone: ${result.detail}")
        else if (result.outcome == Outcome.FAIL && path in differs) Result(Outcome.DIFFERS, result.detail)
        else result
    }
    for ((path, result) in results) {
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
    val settled = passed.filter { it in differs }
    if (arguments.update && unlisted.isNotEmpty()) {
        arguments.list.write(listed + unlisted)
        println("Added ${unlisted.size} tests to the list")
    }
    for (path in failed) println("FAILED $path: ${results.getValue(path).detail}")
    for (path in lost) println("LOST $path: ${results.getValue(path).outcome} ${results.getValue(path).detail}".trim())
    for (path in settled) println("SAME $path passes but is in the list of known differences")
    if (!arguments.update) for (path in unlisted) println("UNLISTED $path passes. Run with --update to record it.")
    exitProcess(if (failed.isEmpty() && lost.isEmpty() && settled.isEmpty() && (arguments.update || unlisted.isEmpty())) 0 else 1)
}
