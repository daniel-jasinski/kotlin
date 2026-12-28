import java.io.ByteArrayOutputStream
import java.io.File
import java.io.PrintStream
import java.nio.file.Files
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

/** What the facade saw during the current test. The runner resets it before each test. */
object SoundnessRun {
    var reachedFacade = false
    var acceptedModules = 0
    val declines = ArrayList<String>()
    val rejections = ArrayList<String>()

    fun reset() {
        reachedFacade = false
        acceptedModules = 0
        declines.clear()
        rejections.clear()
    }
}

/**
 * The stock compiler as the judge of a module the direct compiler accepted.
 * It gets the same sources and classpath. `direct.jvm.k2.flags` holds the
 * flags the local check compares under.
 */
internal object K2Reference {
    private val flags = System.getProperty("direct.jvm.k2.flags").split(' ').filter { it.isNotEmpty() }

    /** The first error K2 reports, or null when it compiles the module. */
    fun rejection(input: DirectInput): String? {
        val output = Files.createTempDirectory("k2-reference").toFile()
        try {
            val arguments = flags + listOf(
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
        SoundnessRun.reachedFacade = true
        try {
            if (module.allDependencies.isNotEmpty()) throw DirectDeclined("setup", "module dependencies")
            val input = directInput(testServices, module)
            DirectCompiler.compile(input)
            SoundnessRun.acceptedModules++
            K2Reference.rejection(input)?.let { SoundnessRun.rejections.add(it) }
        } catch (e: DirectDeclined) {
            SoundnessRun.declines.add(e.message.orEmpty())
        }
        return null
    }
}
