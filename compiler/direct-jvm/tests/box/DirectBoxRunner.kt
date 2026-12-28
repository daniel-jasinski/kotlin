import java.io.File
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
import org.jetbrains.kotlin.test.services.EnvironmentBasedStandardLibrariesPathProvider
import org.jetbrains.kotlin.test.services.KotlinStandardLibrariesPathProvider
import org.jetbrains.kotlin.test.services.KotlinTestInfo
import org.jetbrains.kotlin.test.services.configuration.CommonEnvironmentConfigurator
import org.jetbrains.kotlin.test.services.configuration.JvmEnvironmentConfigurator
import org.jetbrains.kotlin.test.services.sourceProviders.CoroutineHelpersSourceFilesProvider
import org.opentest4j.MultipleFailuresError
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

/**
 * Library jars come from system properties. As in the Kotlin build, the
 * annotations jar every JVM test compiles against is JetBrains annotations.
 */
private object DirectStandardLibraries : KotlinStandardLibrariesPathProvider by EnvironmentBasedStandardLibrariesPathProvider {
    override fun getAnnotationsJar(): File = File(System.getProperty("direct.jvm.annotations"))
}

private enum class Outcome { PASS, FAIL, DECLINED, SKIPPED }

private class Result(val outcome: Outcome, val detail: String = "")

private fun Throwable.unfold(): Sequence<Throwable> = sequence {
    yield(this@unfold)
    if (this@unfold is MultipleFailuresError) for (failure in failures) yieldAll(failure.unfold())
    cause?.takeIf { it !== this@unfold }?.let { yieldAll(it.unfold()) }
    for (other in suppressed) yieldAll(other.unfold())
}

private fun Throwable.summary(): String {
    val root = generateSequence(this) { it.cause?.takeIf { cause -> cause !== it } }.last()
    val at = root.stackTrace.firstOrNull()?.let { " at ${it.className}.${it.methodName}:${it.lineNumber}" }.orEmpty()
    return "${root.javaClass.simpleName}: ${root.message.orEmpty().lineSequence().firstOrNull().orEmpty().take(200)}$at"
}

/**
 * Not every normal return is a pass. The framework returns normally for a
 * test it skipped and for a muted test that failed, so a pass also needs the
 * facade to have compiled a module of a test that is not muted for JVM. A
 * failure before the facade ran cannot be the compiler's and is a skip.
 */
private fun run(path: String): Result {
    DirectRun.reset()
    val test = DirectJvmBoxTest()
    // The framework names the test's temporary directory after the method name.
    val method = "test" + File(path).nameWithoutExtension.replace(Regex("[^A-Za-z0-9]"), "_")
    test.initTestInfo(KotlinTestInfo("DirectJvmBoxTest", method, emptySet()))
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

private fun readList(file: File): Set<String> =
    if (!file.exists()) emptySet()
    else file.readLines().map { it.substringBefore('#').trim() }.filter { it.isNotEmpty() }.toSet()

private const val USAGE =
    "Usage: --passing <file> [--report <file>] [--update] [--only <substring>] <test data directory or file>..."

/**
 * Runs every `.kt` file under the given paths, which are relative to the
 * repository root, and checks the result against the list of passing tests:
 * a failure, a listed test that no longer passes and an unlisted test that
 * passes all fail the run. `--update` adds the unlisted passing tests and
 * never removes a line.
 */
fun main(args: Array<String>) {
    var passing: File? = null
    var report: File? = null
    var update = false
    var only: String? = null
    val roots = ArrayList<String>()
    val rest = args.iterator()
    while (rest.hasNext()) {
        when (val arg = rest.next()) {
            "--passing" -> passing = File(rest.next())
            "--report" -> report = File(rest.next())
            "--update" -> update = true
            "--only" -> only = rest.next()
            else -> roots.add(arg)
        }
    }
    if (passing == null || roots.isEmpty()) {
        System.err.println(USAGE)
        exitProcess(2)
    }
    val tests = roots.flatMap { root -> File(root).walkTopDown().filter { it.isFile && it.extension == "kt" }.map { it.invariantSeparatorsPath } }
        .filter { only == null || only in it }.sorted()
    val results = LinkedHashMap<String, Result>()
    for (path in tests) {
        val result = run(path)
        results[path] = result
        if (result.outcome == Outcome.PASS || result.outcome == Outcome.FAIL) println("${result.outcome} $path ${result.detail}".trim())
    }
    report?.writeText(results.entries.joinToString("") { (path, result) -> "${result.outcome}\t$path\t${result.detail}\n" })

    val counts = Outcome.entries.associateWith { outcome -> results.values.count { it.outcome == outcome } }
    println(counts.entries.joinToString(" ", "tests=${tests.size} ") { "${it.key.name.lowercase()}=${it.value}" })
    val stages = results.values.filter { it.outcome == Outcome.DECLINED }.groupingBy { it.detail.substringBefore(": ") }.eachCount()
    println(stages.entries.sortedByDescending { it.value }.joinToString(" ", "declined by stage: ") { "${it.key}=${it.value}" })

    val listed = readList(passing)
    val passed = results.filterValues { it.outcome == Outcome.PASS }.keys
    val failed = results.filterValues { it.outcome == Outcome.FAIL }.keys
    // A listed test outside this run's selection is not judged.
    val lost = listed.filter { it in results && it !in passed }
    val unlisted = passed - listed
    if (update && unlisted.isNotEmpty()) {
        val header = passing.takeIf { it.exists() }?.readLines()?.takeWhile { it.startsWith("#") }.orEmpty()
        passing.writeText((header + (listed + unlisted).sorted()).joinToString("\n", postfix = "\n"))
        println("Added ${unlisted.size} tests to ${passing.path}")
    }
    for (path in failed) println("FAILED $path: ${results.getValue(path).detail}")
    for (path in lost) println("LOST $path: ${results.getValue(path).outcome} ${results.getValue(path).detail}".trim())
    if (!update) for (path in unlisted) println("UNLISTED $path passes. Run with --update to record it.")
    exitProcess(if (failed.isEmpty() && lost.isEmpty() && (update || unlisted.isEmpty())) 0 else 1)
}
