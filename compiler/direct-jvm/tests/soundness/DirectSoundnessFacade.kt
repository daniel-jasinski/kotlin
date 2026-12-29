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
import org.jetbrains.kotlin.test.model.ResultingArtifact
import org.jetbrains.kotlin.test.model.SourcesKind
import org.jetbrains.kotlin.test.model.TestArtifactKind
import org.jetbrains.kotlin.test.model.TestModule
import org.jetbrains.kotlin.test.services.TestServices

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

    /** The options for K2, which takes no option for some features even when it has them anyway. */
    private fun options(input: DirectInput) = input.options.filter { !it.startsWith("-XXLanguage:") }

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
        add("flags", (flags + options(input) + input.module.name).joinToString(" ").toByteArray())
        input.classpath.forEach(::add)
        for (source in input.sources) add(source.name, source.readBytes())
        return hash.digest().joinToString("") { "%02x".format(it) }
    }

    private fun compile(input: DirectInput): String? {
        val output = Files.createTempDirectory("k2-reference").toFile()
        try {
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
        } finally {
            output.deleteRecursively()
        }
    }
}

/**
 * Gives each test module to the direct compiler and, when it accepts one,
 * asks K2 whether the module is valid. Nothing runs afterwards, so there is
 * no artifact. A refusal is recorded and never thrown, so the remaining
 * modules of the test are still tried.
 *
 * A module that depends on another test module is not tried: the upstream
 * diagnostics tests resolve such a dependency from source, which the direct
 * compiler cannot do.
 */
class DirectSoundnessFacade(private val testServices: TestServices) : AbstractTestFacade<ResultingArtifact.Source, BinaryArtifacts.Jvm>() {
    override val inputKind: TestArtifactKind<ResultingArtifact.Source> get() = SourcesKind
    override val outputKind: TestArtifactKind<BinaryArtifacts.Jvm> get() = ArtifactKinds.Jvm

    override fun shouldTransform(module: TestModule): Boolean = true

    override fun transform(module: TestModule, inputArtifact: ResultingArtifact.Source): BinaryArtifacts.Jvm? {
        val run = SoundnessRun.current
        run.reachedFacade = true
        try {
            if (module.allDependencies.isNotEmpty()) throw DirectDeclined("setup", "module dependencies")
            val input = directInput(testServices, module)
            DirectCompiler.compile(input)
            run.acceptedModules++
            K2Reference.rejection(input)?.let { run.rejections.add(it) }
        } catch (e: DirectDeclined) {
            run.declines.add(e.message.orEmpty())
        }
        return null
    }
}
