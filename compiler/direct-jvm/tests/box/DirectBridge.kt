import java.io.File
import java.nio.file.Path
import org.jetbrains.kotlin.parsing.DirectParser

/**
 * The direct compiler's side of the box test harness. It is loaded in its own
 * class loader, because the compiler is built against the embeddable Kotlin
 * compiler and the test framework against the unshaded one. The facade calls
 * [compile] reflectively, and only JDK types cross the boundary.
 *
 * A request is the classpath, the module name and then the source paths. The
 * result maps each output path to its bytes. A refusal is reported as an
 * [UnsupportedOperationException] whose message starts with [DECLINED],
 * followed by the stage and the reason. Every other exception is a defect.
 */
class DirectBridge(cache: String) {
    private val libraries = ResidentLibraries(4, Path.of(cache))
    private val parser = DirectParser()
    private val snapshots = HashMap<String, BuildSnapshot>()

    fun compile(request: Array<String>): Map<String, ByteArray> {
        val classpath = request[0]
        val module = request[1]
        val sources = request.drop(2)
        // A jar does not change during a run. A directory holds the fresh output of another test module.
        val stable = classpath.split(File.pathSeparator).all { it.endsWith(".jar") }
        val snapshot = if (stable) snapshots.getOrPut(classpath) { BuildSnapshot.capture(classpath, "") }
            else BuildSnapshot.capture(classpath, "")
        val library = libraries.acquire(snapshot)
        val trees = try {
            sources.map { readTree(it, parser) }
        } catch (e: IllegalArgumentException) {
            throw declined("syntax", e.message)
        }
        val session = Session(Module(trees, library))
        session.analyze()
        if (session.issues.isNotEmpty() || session.bodies.any { !it.checked }) {
            val reasons = session.issues.entries.sortedByDescending { it.value }.take(3).joinToString(", ") { it.key }
            throw declined("resolution", reasons.ifEmpty { "unchecked body" })
        }
        return try {
            emitModule(session, module)
        } catch (e: UnsupportedKotlin) {
            throw declined("lowering", e.message)
        }
    }

    private fun declined(stage: String, reason: String?) =
        UnsupportedOperationException("$DECLINED$stage: ${reason.orEmpty().lineSequence().firstOrNull().orEmpty()}")

    private companion object {
        const val DECLINED = "direct-jvm declined: "
    }
}
