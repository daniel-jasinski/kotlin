import java.io.File
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Method
import java.net.URLClassLoader
import java.util.concurrent.Executors
import org.jetbrains.kotlin.cli.jvm.config.jvmClasspathRoots
import org.jetbrains.kotlin.cli.jvm.config.jvmModularRoots
import org.jetbrains.kotlin.config.AnalysisFlags
import org.jetbrains.kotlin.config.ApiVersion
import org.jetbrains.kotlin.config.CompilerConfiguration
import org.jetbrains.kotlin.config.JVMConfigurationKeys
import org.jetbrains.kotlin.config.JvmDefaultMode
import org.jetbrains.kotlin.config.languageVersionSettings
import org.jetbrains.kotlin.platform.jvm.isJvm
import org.jetbrains.kotlin.test.directives.JvmEnvironmentConfigurationDirectives.ASSERTIONS_MODE
import org.jetbrains.kotlin.test.directives.JvmEnvironmentConfigurationDirectives.JDK_KIND
import org.jetbrains.kotlin.test.directives.JvmEnvironmentConfigurationDirectives.LAMBDAS
import org.jetbrains.kotlin.test.directives.JvmEnvironmentConfigurationDirectives.SAM_CONVERSIONS
import org.jetbrains.kotlin.test.directives.LanguageSettingsDirectives
import org.jetbrains.kotlin.test.model.TestFile
import org.jetbrains.kotlin.test.model.TestModule
import org.jetbrains.kotlin.test.services.CompilationStage
import org.jetbrains.kotlin.test.services.EnvironmentBasedStandardLibrariesPathProvider
import org.jetbrains.kotlin.test.services.KotlinStandardLibrariesPathProvider
import org.jetbrains.kotlin.test.services.KotlinTestInfo
import org.jetbrains.kotlin.test.services.TestServices
import org.jetbrains.kotlin.test.services.compilerConfigurationProvider
import org.jetbrains.kotlin.test.services.isKtFile
import org.jetbrains.kotlin.test.services.isKtsFile
import org.jetbrains.kotlin.test.services.javaFiles
import org.jetbrains.kotlin.test.services.sourceFileProvider
import org.jetbrains.kotlin.test.services.targetPlatform
import org.opentest4j.MultipleFailuresError

/** The direct compiler, or this harness, refused the module. [stage] groups refusals in the report. */
class DirectDeclined(val stage: String, reason: String) : RuntimeException("$stage: $reason")

/**
 * Loads the direct compiler in a class loader that shares only the JDK with
 * the test framework. `direct.jvm.classpath` names the bridge, the compiler
 * and its libraries.
 */
internal object DirectCompiler {
    private const val DECLINED = "direct-jvm declined: "

    private val bridge: Any by lazy {
        val urls = System.getProperty("direct.jvm.classpath").split(File.pathSeparator).map { File(it).toURI().toURL() }
        val loader = URLClassLoader(urls.toTypedArray(), ClassLoader.getPlatformClassLoader())
        loader.loadClass("DirectBridge").getConstructor().newInstance()
    }
    private val entry: Method by lazy { bridge.javaClass.getMethod("compile", Array<String>::class.java) }

    fun compile(input: DirectInput): Map<String, ByteArray> {
        val request = listOf(input.classpath.joinToString(File.pathSeparator) { it.absolutePath }, input.module.name, input.options.joinToString("\n")) +
            input.sources.map { it.absolutePath }
        val result = try {
            entry.invoke(bridge, request.toTypedArray())
        } catch (e: InvocationTargetException) {
            val cause = e.targetException
            val message = cause.message
            if (cause !is UnsupportedOperationException || message == null || !message.startsWith(DECLINED)) throw cause
            throw DirectDeclined("compiler", message.removePrefix(DECLINED))
        }
        return (result as Map<*, *>).entries.associate { (path, bytes) -> path as String to bytes as ByteArray }
    }
}

private const val MULTIPLATFORM = "+MultiPlatformProjects"

/** What the direct compiler is given for one test module: the same sources, Java ones included, and classpath K2 would get. */
internal class DirectInput(
    val module: TestModule,
    val kotlinFiles: List<TestFile>,
    val sources: List<File>,
    val classpath: List<File>,
    val configuration: CompilerConfiguration,
    /** The source sets of a multiplatform module with their files, each after those it refines. */
    val fragments: List<Pair<TestModule, List<File>>> = emptyList(),
    /** Whose internal declarations the module sees. */
    val friends: List<File> = configuration.getList(JVMConfigurationKeys.FRIEND_PATHS).map { File(it) },
) {
    /** What the module asks for, as options on the K2 command line. */
    val options: List<String> = buildList {
        val directives = module.directives
        for (marker in configuration.languageVersionSettings.getFlag(AnalysisFlags.optIn)) add("-opt-in=$marker")
        if (friends.isNotEmpty()) add("-Xfriend-paths=${friends.joinToString(",")}")
        for (flags in directives[LanguageSettingsDirectives.LANGUAGE]) for (flag in flags.split(' ', ',')) if (flag.isNotEmpty() && !(flag == MULTIPLATFORM && fragments.isNotEmpty())) add("-XXLanguage:$flag")
        if (fragments.isNotEmpty()) {
            add("-Xmulti-platform")
            add("-Xfragments=${fragments.joinToString(",") { it.first.name }}")
            for ((fragment, files) in fragments) for (file in files) add("-Xfragment-sources=${fragment.name}:${file.absolutePath}")
            val refines = fragments.flatMap { (fragment, _) -> fragment.dependsOnDependencies.map { "${fragment.name}:${it.dependencyModule.name}" } }
            add("-Xfragment-refines=${refines.joinToString(",")}")
        }
        for (mode in directives[ASSERTIONS_MODE]) add("-Xassertions=${mode.description}")
        for (scheme in directives[LAMBDAS]) add("-Xlambdas=${scheme.description}")
        for (scheme in directives[SAM_CONVERSIONS]) add("-Xsam-conversions=${scheme.description}")
        for (mode in directives[LanguageSettingsDirectives.JVM_DEFAULT_MODE]) if (mode != JvmDefaultMode.DISABLE) add("-jvm-default=${mode.description}")
        for (mode in directives[LanguageSettingsDirectives.EXPLICIT_API_MODE]) add("-Xexplicit-api=${mode.state}")
        for (mode in directives[LanguageSettingsDirectives.RETURN_VALUE_CHECKER_MODE]) add("-Xreturn-value-checker=${mode.state}")
        if (LanguageSettingsDirectives.PROGRESSIVE_MODE in directives) add("-progressive")
        if (LanguageSettingsDirectives.INHERIT_MULTIFILE_PARTS in directives) add("-Xmultifile-parts-inherit")
        if (LanguageSettingsDirectives.DISABLE_PARAM_ASSERTIONS in directives) add("-Xno-param-assertions")
        if (LanguageSettingsDirectives.DISABLE_CALL_ASSERTIONS in directives) add("-Xno-call-assertions")
        addAll(System.getProperty("direct.jvm.options", "").split(' ').filter { it.isNotEmpty() })
    }
}

/**
 * Whether the module asks for class files that differ a little from the ones
 * the direct compiler writes. Most tests cannot tell, and still test the rest.
 */
internal fun wantsOtherShape(module: TestModule): Boolean =
    module.directives[LanguageSettingsDirectives.JVM_DEFAULT_MODE].any { it == JvmDefaultMode.DISABLE } ||
        LanguageSettingsDirectives.PARAMETERS_METADATA in module.directives ||
        LanguageSettingsDirectives.NO_UNIFIED_NULL_CHECKS in module.directives

/**
 * The direct compiler compiles the default language only and always compiles
 * against the running JDK. A module that needs anything else is declined
 * here, before the compiler sees it.
 */
internal fun directInput(testServices: TestServices, module: TestModule): DirectInput {
    val directives = module.directives
    if (module.files.any { it.isKtsFile }) throw DirectDeclined("setup", "script")
    if (directives[JDK_KIND].isNotEmpty()) throw DirectDeclined("setup", "specific JDK")
    val versions = directives[LanguageSettingsDirectives.API_VERSION].any { it != ApiVersion.LATEST } || directives[LanguageSettingsDirectives.LANGUAGE_VERSION].isNotEmpty()
    if (versions) throw DirectDeclined("setup", "language or API version")
    if (LanguageSettingsDirectives.JVM_EXPOSE_BOXED in directives || LanguageSettingsDirectives.EMIT_JVM_TYPE_ANNOTATIONS in directives || LanguageSettingsDirectives.NO_NEW_JAVA_ANNOTATION_TARGETS in directives) throw DirectDeclined("setup", "code generation flags")
    val configuration = try {
        testServices.compilerConfigurationProvider.getCompilerConfiguration(module, CompilationStage.FIRST)
    } catch (e: Exception) {
        throw DirectDeclined("harness", "${e.javaClass.simpleName}: ${e.message.orEmpty().lineSequence().firstOrNull().orEmpty()}")
    }
    val fragments = LinkedHashSet<TestModule>()
    fun add(fragment: TestModule) { fragment.dependsOnDependencies.forEach { add(it.dependencyModule) }; fragments.add(fragment) }
    add(module)
    if (fragments.size > 1 && !module.targetPlatform(testServices).isJvm()) throw DirectDeclined("setup", "other platform")
    val kotlin = fragments.flatMap { it.files }.filter { it.isKtFile }
    if (kotlin.isEmpty()) throw DirectDeclined("setup", "no Kotlin sources")
    fun files(list: List<TestFile>) = list.map { testServices.sourceFileProvider.getOrCreateRealFileForSourceFile(it) }
    val sources = files(kotlin + fragments.flatMap { it.javaFiles })
    // With a modular JDK the framework registers the standard library as a module root, not a classpath root.
    val classpath = (configuration.jvmModularRoots + configuration.jvmClasspathRoots).distinct().filter { it.exists() }
    val sets = if (fragments.size == 1) emptyList() else fragments.map { f -> f to files(f.files.filter { it.isKtFile }) }
    return DirectInput(module, kotlin, sources, classpath, configuration, sets)
}

/**
 * Library jars come from system properties. As in the Kotlin build, the
 * annotations jar every JVM test compiles against is JetBrains annotations.
 */
internal object DirectStandardLibraries : KotlinStandardLibrariesPathProvider by EnvironmentBasedStandardLibrariesPathProvider {
    override fun getAnnotationsJar(): File = File(System.getProperty("direct.jvm.annotations"))
}

/** The framework names the test's temporary directory after the method name. */
internal fun testInfo(owner: String, path: String) =
    KotlinTestInfo(owner, "test" + File(path).nameWithoutExtension.replace(Regex("[^A-Za-z0-9]"), "_"), emptySet())

// Files such as `name.ll.kt` hold other expectations for `name.kt` and are not tests of their own.
private val variant = Regex("""\.(ll|disabled|latestLV|reversed|partialBody|noAliasExpansion|fir)\.kt$""")

internal fun testFiles(roots: List<String>, only: String?): List<String> =
    roots.flatMap { root -> File(root).walkTopDown().filter { it.isFile && it.extension == "kt" }.map { it.invariantSeparatorsPath } }
        .filter { !variant.containsMatchIn(it) && (only == null || only in it) }.sorted()

internal fun Throwable.unfold(): Sequence<Throwable> = sequence {
    yield(this@unfold)
    if (this@unfold is MultipleFailuresError) for (failure in failures) yieldAll(failure.unfold())
    cause?.takeIf { it !== this@unfold }?.let { yieldAll(it.unfold()) }
    for (other in suppressed) yieldAll(other.unfold())
}

internal fun Throwable.summary(): String {
    val root = generateSequence(this) { it.cause?.takeIf { cause -> cause !== it } }.last()
    val at = root.stackTrace.firstOrNull()?.let { " at ${it.className}.${it.methodName}:${it.lineNumber}" }.orEmpty()
    return "${root.javaClass.simpleName}: ${root.message.orEmpty().lineSequence().firstOrNull().orEmpty().take(200)}$at"
}

/** Runs the tests on a few threads and returns the results in the order of [paths]. */
internal fun <R> runTests(paths: List<String>, workers: Int, test: (String) -> R): Map<String, R> {
    val pool = Executors.newFixedThreadPool(workers)
    try {
        return paths.map { path -> path to pool.submit<R> { test(path) } }.associate { (path, result) -> path to result.get() }
    } finally {
        pool.shutdown()
    }
}

/** A list of recorded tests: one checkout-relative path a line, with `#` comments. */
internal class TestList(private val file: File) {
    val tests: Set<String> =
        if (!file.exists()) emptySet()
        else file.readLines().map { it.substringBefore('#').trim() }.filter { it.isNotEmpty() }.toSet()

    fun write(updated: Set<String>) {
        val header = if (file.exists()) file.readLines().takeWhile { it.startsWith("#") } else emptyList()
        file.writeText((header + updated.sorted()).joinToString("\n", postfix = "\n"))
    }
}

/** The options both runners take. [roots] are test data paths relative to the checkout. */
internal class RunnerArguments(args: Array<String>) {
    lateinit var list: TestList
        private set
    var differs: Set<String> = emptySet()
        private set
    var report: File? = null
        private set
    var update = false
        private set
    var only: String? = null
        private set
    var workers = 4
        private set
    var share = Share.ALL
        private set
    val roots = ArrayList<String>()

    init {
        val rest = args.iterator()
        while (rest.hasNext()) {
            when (val arg = rest.next()) {
                "--list" -> list = TestList(File(rest.next()))
                "--differs" -> differs = TestList(File(rest.next())).tests
                "--report" -> report = File(rest.next())
                "--update" -> update = true
                "--consumer" -> share = Share.LIBRARIES
                "--user" -> share = Share.USERS
                "--only" -> only = rest.next()
                "--workers" -> workers = rest.next().toInt()
                else -> roots.add(arg)
            }
        }
        require(::list.isInitialized && roots.isNotEmpty()) {
            "Usage: --list <file> [--differs <file>] [--report <file>] [--update] [--consumer | --user] [--only <substring>] [--workers <count>] <test data directory or file>..."
        }
    }
}
