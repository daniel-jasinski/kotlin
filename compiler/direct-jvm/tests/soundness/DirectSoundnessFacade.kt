import java.io.ByteArrayOutputStream
import java.io.File
import java.io.PrintStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import org.jetbrains.kotlin.cli.common.ExitCode
import org.jetbrains.kotlin.cli.jvm.K2JVMCompiler
import org.jetbrains.kotlin.test.model.AbstractTestFacade
import org.jetbrains.kotlin.test.model.ArtifactKinds
import org.jetbrains.kotlin.test.model.BinaryArtifacts
import org.jetbrains.kotlin.test.model.DependencyRelation
import org.jetbrains.kotlin.test.model.ResultingArtifact
import org.jetbrains.kotlin.test.model.SourcesKind
import org.jetbrains.kotlin.test.model.TestArtifactKind
import org.jetbrains.kotlin.test.model.TestModule
import org.jetbrains.kotlin.test.services.TestServices
import org.jetbrains.kotlin.test.services.isLeafModuleInMppGraph
import org.jetbrains.kotlin.test.services.javaFiles
import org.jetbrains.kotlin.test.services.moduleStructure

/** What the facade saw during a test. The runner takes a new one for each test, which runs on one thread. */
class SoundnessRun {
    var reachedFacade = false
    var acceptedModules = 0
    val declines = ArrayList<String>()
    val rejections = ArrayList<String>()

    companion object {
        private val runs = ThreadLocal.withInitial { SoundnessRun() }
        val current: SoundnessRun get() = runs.get()
        fun start(): SoundnessRun = SoundnessRun().also { runs.set(it) }
    }
}

/**
 * The stock compiler as the judge of a module the direct compiler accepted.
 * It gets the same sources and classpath. `direct.jvm.k2.flags` holds the
 * flags the local check compares under.
 *
 * Its answer depends only on what it is given, so `direct.jvm.k2.verdicts`
 * keeps each one under a hash of the compiler, the flags, the classpath and
 * the sources, contents included.
 */
internal object K2Reference {
    private val flags = System.getProperty("direct.jvm.k2.flags").split(' ').filter { it.isNotEmpty() }
    private val verdicts = File(System.getProperty("direct.jvm.k2.verdicts")).also { it.mkdirs() }
    private val compiler = File(K2JVMCompiler::class.java.protectionDomain.codeSource.location.toURI())
    private val jars = ConcurrentHashMap<File, ByteArray>()
    private const val BY_NAME = "-XXLanguage:+EnableNameBasedDestructuringShortForm"

    /** The options for K2, which takes no option for some features even when it has them anyway. */
    private fun options(input: DirectInput) = input.options.mapNotNull { if (it == BY_NAME) "-Xname-based-destructuring=complete" else if (it.startsWith("-XXLanguage:")) null else it }

    /** The first error K2 reports, or null when it compiles the module. */
    fun rejection(input: DirectInput): String? {
        val known = File(verdicts, key(input))
        if (known.isFile) return known.readText().ifEmpty { null }
        val verdict = compile(input)
        val written = Files.createTempFile(verdicts.toPath(), "new", null)
        Files.write(written, verdict.orEmpty().toByteArray())
        Files.move(written, known.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        return verdict
    }

    private fun key(input: DirectInput): String {
        val hash = MessageDigest.getInstance("SHA-256")
        fun add(name: String, content: ByteArray) {
            hash.update("$name ${content.size}\n".toByteArray())
            hash.update(content)
        }
        fun add(file: File) {
            if (file.isDirectory) file.walkTopDown().filter { it.isFile }.sortedBy { it.path }.forEach { add(it.relativeTo(file).path, it.readBytes()) }
            else if (file.isFile) add(file.name, jars.computeIfAbsent(file) { MessageDigest.getInstance("SHA-256").digest(it.readBytes()) })
        }
        add(compiler)
        // The files of source sets are in directories of this run alone.
        add("flags", (flags + options(input).map { if (it.startsWith("-Xfragment-sources=")) it.substringBefore(':') + ":" + File(it.substringAfter(':')).name else it } + input.module.name).joinToString(" ").toByteArray())
        input.classpath.forEach(::add)
        for (source in input.sources) add(source.name, source.readBytes())
        return hash.digest().joinToString("") { "%02x".format(it) }
    }

    /** The classes of a module that another one of the same test uses, kept like a verdict. An empty file stands for an invalid module. */
    fun library(input: DirectInput): File {
        val known = File(verdicts, key(input) + ".library")
        if (!known.exists()) {
            val output = Files.createTempDirectory(verdicts.toPath(), "new").toFile()
            if (compile(input, output) == null) output.renameTo(known) else known.createNewFile()
            if (output.exists()) output.deleteRecursively()
        }
        if (!known.isDirectory) throw DirectDeclined("setup", "invalid module dependency")
        return known
    }

    private fun compile(input: DirectInput): String? {
        val output = Files.createTempDirectory("k2-reference").toFile()
        try {
            return compile(input, output)
        } finally {
            output.deleteRecursively()
        }
    }

    private fun compile(input: DirectInput, output: File): String? {
        val arguments = flags + options(input) + listOf(
            "-module-name", input.module.name,
            "-classpath", input.classpath.joinToString(File.pathSeparator) { it.absolutePath },
            "-d", output.path,
        ) + input.sources.map { it.absolutePath }
        val messages = ByteArrayOutputStream()
        val code = PrintStream(messages).use { K2JVMCompiler().exec(it, *arguments.toTypedArray()) }
        if (code == ExitCode.OK) return null
        val error = messages.toString().lineSequence().firstOrNull { "error: " in it }
        return "K2 reports: " + (error?.substringAfter("error: ")?.take(200) ?: code.toString())
    }
}

/**
 * Gives each test module to the direct compiler and, when it accepts one,
 * asks K2 whether the module is valid. Nothing runs afterwards, so there is
 * no artifact. A refusal is recorded and never thrown, so the remaining
 * modules of the test are still tried.
 *
 * A module can use others that depend on nothing and have no Java files.
 */
class DirectSoundnessFacade(private val testServices: TestServices) : AbstractTestFacade<ResultingArtifact.Source, BinaryArtifacts.Jvm>() {
    override val inputKind: TestArtifactKind<ResultingArtifact.Source> get() = SourcesKind
    override val outputKind: TestArtifactKind<BinaryArtifacts.Jvm> get() = ArtifactKinds.Jvm

    override fun shouldTransform(module: TestModule): Boolean = true

    /** Tries every module. The framework stops at the first one without an artifact, so it asks for no other. */
    override fun transform(module: TestModule, inputArtifact: ResultingArtifact.Source): BinaryArtifacts.Jvm? {
        testServices.moduleStructure.modules.filter { it.isLeafModuleInMppGraph(testServices) }.forEach(::judge)
        return null
    }

    private fun judge(module: TestModule) {
        val run = SoundnessRun.current
        run.reachedFacade = true
        try {
            val input = input(module)
            DirectCompiler.compile(input)
            run.acceptedModules++
            K2Reference.rejection(input)?.let { run.rejections.add(it) }
        } catch (e: DirectDeclined) {
            run.declines.add(e.message.orEmpty())
        }
    }

    /** The module with its libraries, which the upstream tests resolve from source, as classes of K2. */
    private fun input(module: TestModule): DirectInput {
        val input = directInput(testServices, module)
        val dependencies = module.regularDependencies + module.friendDependencies
        if (dependencies.isEmpty()) return input
        val libraries = dependencies.associateWith { dependency ->
            val library = dependency.dependencyModule
            if (library.regularDependencies.isNotEmpty() || library.friendDependencies.isNotEmpty()) throw DirectDeclined("setup", "module dependencies of a dependency")
            if (library.javaFiles.isNotEmpty()) throw DirectDeclined("setup", "Java module dependency")
            K2Reference.library(directInput(testServices, library))
        }
        return DirectInput(input.module, input.kotlinFiles, input.sources, libraries.values + input.classpath, input.configuration, input.fragments,
            libraries.filterKeys { it.relation == DependencyRelation.FriendDependency }.values.toList())
    }
}
