import java.io.ByteArrayOutputStream
import java.io.File
import java.io.PrintStream
import java.nio.file.Files
import java.nio.file.Path
import org.jetbrains.kotlin.cli.common.ExitCode
import org.jetbrains.kotlin.cli.jvm.K2JVMCompiler
import org.jetbrains.kotlin.parsing.DirectParser

private val directives = Regex("""(?m)^\s*//\s*(FILE|MODULE|LANGUAGE|API_VERSION|TARGET_BACKEND|IGNORE_BACKEND|JVM_TARGET)\s*:""")

private fun compare(file: File, output: Map<String, ByteArray>, flags: List<String>): String? {
    val directory = Files.createTempDirectory(Path.of("."), "reference-").toFile()
    val messages = ByteArrayOutputStream()
    val args = flags + listOf("-d", directory.absolutePath, file.absolutePath)
    val status = PrintStream(messages).use { K2JVMCompiler().exec(it, *args.toTypedArray()) }
    if (status != ExitCode.OK) return "Stock compiler returned $status. ${messages.toString().take(400)}"
    val files = directory.walkTopDown().filter { it.isFile }.associateBy { it.relativeTo(directory).invariantSeparatorsPath }
    if (output.keys != files.keys) return "Different output set. Expected ${files.keys}, got ${output.keys}"
    for ((name, bytes) in output) {
        if (!bytes.contentEquals(files.getValue(name).readBytes())) return "Different bytes in $name"
    }
    return null
}

/** Compare accepted single-file inputs independently. The upstream runner
 * owns executable tests, multi-module projects and directive semantics. */
fun main(args: Array<String>) {
    val root = File(args[1]).canonicalFile
    require(root.isDirectory)
    val library = ResidentLibraries().acquire(BuildSnapshot.capture(args[0]))
    val parser = DirectParser()
    val flags = args.drop(2) + listOf("-no-stdlib", "-no-reflect", "-jvm-target", "25",
        "-classpath", args[0], "-module-name", "box")
    var skipped = 0
    val retained = mutableSetOf("enum/inPackage.kt", "size/ok.kt")
    var markedSyntax = 0
    var syntax = 0
    var unresolved = 0
    var unsupported = 0
    var mismatches = 0
    var exact = 0
    val inputs = root.walkTopDown().filter { it.isFile && it.extension == "kt" }.sortedBy { it.path }
    for (file in inputs) {
        val text = file.readText()
        if ("fun box(" !in text || directives.containsMatchIn(text)) {
            skipped++
            continue
        }
        val name = file.relativeTo(root).invariantSeparatorsPath
        val tree = try {
            readTree(file.path, parser)
        } catch (_: IllegalArgumentException) {
            // The Kotlin test framework rewrites inline-class placeholders
            // and diagnostic markers before passing these inputs to K2.
            if ("OPTIONAL_JVM_INLINE_ANNOTATION" in text || "<!>" in text) markedSyntax++
            else println("SYNTAX $name")
            syntax++
            continue
        }
        val output = try {
            val session = Session(Module(listOf(tree), library))
            session.analyze()
            if (session.bodies.any { !it.checked } || session.issues.isNotEmpty()) {
                unresolved++
                continue
            }
            emitModule(session, "box")
        } catch (_: UnsupportedKotlin) {
            unsupported++
            continue
        } catch (failure: Exception) {
            throw IllegalStateException("Compiler failed on $name", failure)
        }
        val difference = compare(file, output, flags)
        if (difference == null) {
            retained.remove(name)
            exact++
            println("EXACT $name")
        } else {
            mismatches++
            println("MISMATCH $name $difference")
        }
    }
    val declined = syntax + unresolved + unsupported
    println("attempted=${exact + mismatches + declined} exact=$exact mismatches=$mismatches skipped=$skipped")
    println("declined=$declined syntax=$syntax resolution=$unresolved lowering=$unsupported")
    println("syntaxWithTestMarkup=$markedSyntax otherSyntax=${syntax - markedSyntax}")
    check(retained.isEmpty()) { "Lost previously matched inputs $retained" }
    check(mismatches == 0) { "Accepted input differs from K2" }
}
