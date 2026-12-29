import java.io.File
import java.nio.file.Path
import org.jetbrains.kotlin.direct.Decline
import org.jetbrains.kotlin.direct.DirectCompiler
import org.jetbrains.kotlin.direct.Options

/**
 * The direct compiler's side of the box test harness. It is loaded in its own
 * class loader, because the compiler is built against the embeddable Kotlin
 * compiler and the test framework against the unshaded one. The facade calls
 * [compile] reflectively, and only JDK types cross the boundary.
 *
 * A request is the classpath, the module name, the options of K2 with one on
 * each line and then the source paths. The result maps each output path to its bytes. A refusal
 * is reported as an [UnsupportedOperationException] whose message starts with
 * [DECLINED], followed by the reason. Every other exception is a defect.
 */
class DirectBridge {
    // A compiler serves one thread.
    private val compilers = ThreadLocal.withInitial { DirectCompiler() }

    fun compile(request: Array<String>): Map<String, ByteArray> {
        val classpath = request[0].split(File.pathSeparator).map { Path.of(it) }
        val compiler = compilers.get()
        // A jar does not change during a run. A directory holds the fresh output of another test module.
        val stable = classpath.all { it.toString().endsWith(".jar") }
        return try {
            compiler.compile(classpath, request[1], request.drop(3).map { Path.of(it) }, Options(request[2].split('\n').filter { it.isNotEmpty() }))
        } catch (e: Decline) {
            throw UnsupportedOperationException("$DECLINED${e.reason.lineSequence().first()}")
        } finally {
            if (!stable) compiler.forget()
        }
    }

    private companion object {
        const val DECLINED = "direct-jvm declined: "
    }
}
