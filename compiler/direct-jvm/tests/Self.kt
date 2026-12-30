import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import org.jetbrains.kotlin.direct.DirectCompiler

/** Arguments: a class path, an output directory and the sources. The property `module` can name the module. */
fun main(args: Array<String>) {
    val library = args[0].split(File.pathSeparator).map(Path::of)
    val out = Path.of(args[1])
    val classes = DirectCompiler().compile(library, System.getProperty("module") ?: "main", args.drop(2).map(Path::of))
    for ((name, bytes) in classes) {
        val file = out.resolve(name)
        Files.createDirectories(file.parent)
        Files.write(file, bytes)
    }
    println("${classes.size} files in $out")
}
