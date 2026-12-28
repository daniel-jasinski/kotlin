import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import org.jetbrains.kotlin.parsing.DirectParser

/** A worker owns an immutable dependency snapshot. Nothing from a previous
 * source compilation, even its syntax trees, is required to produce output. */
class JvmCompiler(snapshot: BuildSnapshot) {
    private val worker = Thread.currentThread()
    private val library = ResidentLibraries().acquire(snapshot)
    private val parser = DirectParser()
    private val templates = PredicateTemplates(library.binaries)

    fun compile(sources: List<String>, module: String): Map<String,ByteArray> {
        check(worker === Thread.currentThread())
        require(sources.isNotEmpty())
        val trees = sources.map { readTree(it,parser) }
        val session = Session(Module(trees,library))
        session.analyze()
        return emitModule(session,module,templates)
    }

    /** Publish the directory as one unit. The caller must exclusively own
     * the output path. Never try another compiler on failure. */
    fun publish(output: Path, bytes: Map<String,ByteArray>) {
        val dest = output.toAbsolutePath()
        require(!Files.exists(dest))
        val staging = Files.createTempDirectory(dest.parent,".compile-")
        try {
            val directories = hashSetOf(staging)
            for ((key,data) in bytes) {
                val file = staging.resolve(key).normalize()
                require(file.startsWith(staging))
                if (directories.add(file.parent)) Files.createDirectories(file.parent)
                Files.write(file,data)
            }
            Files.move(staging,dest,ATOMIC_MOVE)
        } finally {
            if (Files.exists(staging)) staging.toFile().deleteRecursively()
        }
    }
}

fun main(args: Array<String>) {
    require(args.size >= 4) { "Expected classpath file, module name, fresh output directory and sources" }
    val output = Path.of(args[2])
    require(!Files.exists(output))
    val compiler = JvmCompiler(BuildSnapshot.capture(File(args[0]).readText().trim()))
    val bytes = compiler.compile(args.drop(3),args[1])
    compiler.publish(output,bytes)
    println("Emitted ${bytes.size} outputs from ${args.size-3} source files")
}
