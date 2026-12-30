import java.io.ByteArrayOutputStream
import java.io.File
import java.io.PrintStream
import java.nio.file.Files
import java.nio.file.Path
import kotlin.system.exitProcess
import org.jetbrains.kotlin.cli.common.ExitCode
import org.jetbrains.kotlin.cli.jvm.K2JVMCompiler
import org.jetbrains.kotlin.direct.Decline
import org.jetbrains.kotlin.direct.DirectCompiler
import org.jetbrains.kotlin.direct.Options

/**
 * Compiles programs under options with K2 and with the direct compiler. The
 * first line of a file has the options. `ACCEPTED` or `REFUSED` starts each
 * program and tells what both have to do. The direct compiler has to accept a
 * refused one without the options, so that these are what decides.
 *
 * Arguments: a class path, a directory for the output and the files.
 */
fun main(args: Array<String>) {
    val out = File(args[1]).also { it.mkdirs() }
    val direct = DirectCompiler()
    var failed = 0
    var count = 0
    fun accepts(source: Path, options: List<String>): String? = try {
        direct.compile(args[0].split(File.pathSeparator).map(Path::of), "main", listOf(source), Options(options))
        null
    } catch (e: Decline) {
        e.message
    }
    for (path in args.drop(2)) {
        val text = File(path).readText()
        val options = text.lineSequence().first().removePrefix("// OPTIONS: ").split(' ')
        for (program in text.split(Regex("(?m)^// (?=ACCEPTED: |REFUSED: )")).drop(1)) {
            val title = program.lineSequence().first()
            val source = out.toPath().resolve("Program${count++}.kt")
            Files.writeString(source, program.substringAfter('\n'))
            val messages = ByteArrayOutputStream()
            val stock = PrintStream(messages).use {
                K2JVMCompiler().exec(it, "-no-stdlib", "-no-reflect", "-nowarn", "-jvm-target", "25", *options.toTypedArray(), "-classpath", args[0], "-d", "$out/k2", "$source")
            }
            val wanted = title.startsWith("ACCEPTED")
            val own = accepts(source, options)
            val problem = when {
                (stock == ExitCode.OK) != wanted -> "K2 ends with $stock: $messages"
                (own == null) != wanted -> "the direct compiler says ${own ?: "nothing"}"
                // A process sees the API of one JDK only.
                else -> if (wanted) null else accepts(source, emptyList())?.takeIf { it != "another JDK" }?.let { "refused without the options too: $it" }
            }
            if (problem != null) { println("FAIL ${File(path).name}, $title: $problem"); failed++ }
        }
    }
    println("$count programs, $failed failures")
    if (failed > 0 || count == 0) exitProcess(1)
}
