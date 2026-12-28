import kotlin.system.exitProcess
import org.jetbrains.kotlin.platform.jvm.JvmPlatforms
import org.jetbrains.kotlin.test.builders.TestConfigurationBuilder
import org.jetbrains.kotlin.test.directives.ConfigurationDirectives.WITH_STDLIB
import org.jetbrains.kotlin.test.directives.JvmEnvironmentConfigurationDirectives.FULL_JDK
import org.jetbrains.kotlin.test.model.DependencyKind
import org.jetbrains.kotlin.test.model.FrontendKinds
import org.jetbrains.kotlin.test.runners.AbstractKotlinCompilerJvmTest
import org.jetbrains.kotlin.test.services.KotlinStandardLibrariesPathProvider
import org.jetbrains.kotlin.test.services.configuration.CommonEnvironmentConfigurator
import org.jetbrains.kotlin.test.services.configuration.JvmEnvironmentConfigurator
import org.jetbrains.kotlin.test.services.sourceProviders.AdditionalDiagnosticsSourceFilesProvider
import org.jetbrains.kotlin.test.services.sourceProviders.CoroutineHelpersSourceFilesProvider
import org.opentest4j.TestAbortedException

/**
 * A diagnostics test with the direct compiler as its only step. The standard
 * library and the running JDK are defaults, so that both compilers always
 * get a classpath they can use, as in the box run.
 */
class DirectSoundnessTest : AbstractKotlinCompilerJvmTest() {
    override fun createKotlinStandardLibrariesPathProvider(): KotlinStandardLibrariesPathProvider = DirectStandardLibraries

    override fun configure(builder: TestConfigurationBuilder): Unit = with(builder) {
        globalDefaults {
            frontend = FrontendKinds.FIR
            targetPlatform = JvmPlatforms.defaultJvmPlatform
            dependencyKind = DependencyKind.Source
        }
        defaultDirectives {
            +WITH_STDLIB
            +FULL_JDK
        }
        useConfigurators(::CommonEnvironmentConfigurator, ::JvmEnvironmentConfigurator)
        useAdditionalSourceProviders(::AdditionalDiagnosticsSourceFilesProvider, ::CoroutineHelpersSourceFilesProvider)
        facadeStep(::DirectSoundnessFacade)
    }
}

private enum class Verdict { UNSOUND, CRASH, ACCEPTED, DECLINED, SKIPPED }

private class Finding(val verdict: Verdict, val detail: String = "")

private fun judge(path: String): Finding {
    SoundnessRun.reset()
    val test = DirectSoundnessTest()
    test.initTestInfo(testInfo("DirectSoundnessTest", path))
    val failure = try {
        test.runTest(path)
        null
    } catch (e: Throwable) {
        e
    }
    return when {
        SoundnessRun.rejections.isNotEmpty() -> Finding(Verdict.UNSOUND, SoundnessRun.rejections.first())
        failure != null && failure.unfold().any { it is TestAbortedException } -> Finding(Verdict.SKIPPED, "not a JVM test")
        // The test data can be newer than the framework, which then rejects a directive it does not know.
        failure != null && !SoundnessRun.reachedFacade -> Finding(Verdict.SKIPPED, "framework: ${failure.summary()}")
        failure != null -> Finding(Verdict.CRASH, failure.summary())
        SoundnessRun.acceptedModules > 0 -> Finding(Verdict.ACCEPTED)
        SoundnessRun.declines.isNotEmpty() -> Finding(Verdict.DECLINED, SoundnessRun.declines.first())
        else -> Finding(Verdict.SKIPPED, "no module reached the compiler")
    }
}

/**
 * Runs every test under the given paths. A test is unsound when the direct
 * compiler accepts a module that K2 rejects, and a crash when the compiler
 * fails with anything but a refusal. The list names the tests known to do
 * either: an unlisted one fails the run, and so does a listed test that now
 * does neither. `--update` removes those repaired tests and never adds a line.
 */
fun main(args: Array<String>) {
    val arguments = RunnerArguments(args)
    val findings = LinkedHashMap<String, Finding>()
    for (path in testFiles(arguments.roots, arguments.only)) {
        val finding = judge(path)
        findings[path] = finding
        if (finding.verdict == Verdict.UNSOUND || finding.verdict == Verdict.CRASH) println("${finding.verdict} $path ${finding.detail}")
    }
    arguments.report?.writeText(findings.entries.joinToString("") { (path, finding) -> "${finding.verdict}\t$path\t${finding.detail}\n" })

    val counts = Verdict.entries.associateWith { verdict -> findings.values.count { it.verdict == verdict } }
    println(counts.entries.joinToString(" ", "tests=${findings.size} ") { "${it.key.name.lowercase()}=${it.value}" })
    val stages = findings.values.filter { it.verdict == Verdict.DECLINED }.groupingBy { it.detail.substringBefore(": ") }.eachCount()
    println(stages.entries.sortedByDescending { it.value }.joinToString(" ", "declined by stage: ") { "${it.key}=${it.value}" })

    val listed = arguments.list.tests
    val defects = findings.filterValues { it.verdict == Verdict.UNSOUND || it.verdict == Verdict.CRASH }.keys
    val unlisted = defects - listed
    // A listed test outside this run's selection is not judged.
    val repaired = listed.filter { it in findings && it !in defects }
    if (arguments.update && repaired.isNotEmpty()) {
        arguments.list.write(listed - repaired.toSet())
        println("Removed ${repaired.size} tests from the list")
    }
    for (path in unlisted) println("NEW ${findings.getValue(path).verdict} $path: ${findings.getValue(path).detail}")
    if (!arguments.update) for (path in repaired) println("REPAIRED $path is no longer a defect. Run with --update to remove it.")
    exitProcess(if (unlisted.isEmpty() && (arguments.update || repaired.isEmpty())) 0 else 1)
}
