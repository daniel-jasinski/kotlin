import java.io.File
import kotlin.system.exitProcess
import org.jetbrains.org.objectweb.asm.ClassReader
import org.jetbrains.org.objectweb.asm.Opcodes
import org.jetbrains.org.objectweb.asm.Type
import org.jetbrains.org.objectweb.asm.tree.AnnotationNode
import org.jetbrains.org.objectweb.asm.tree.ClassNode
import org.jetbrains.org.objectweb.asm.tree.MethodNode

/** What other code can see of a class: its metadata and all that is not private or made for the class itself. A debugger sees the variables of the source as well. */
private fun headers(file: File): List<String> {
    val c = ClassNode()
    ClassReader(file.readBytes()).accept(c, ClassReader.SKIP_FRAMES)
    val lines = ArrayList<String>()
    lines.add("class ${c.access} ${c.signature} ${c.superName} ${c.interfaces}")
    val (metadata, notes) = c.visibleAnnotations.orEmpty().partition { it.desc == "Lkotlin/Metadata;" }
    // Only K2 writes a table of inlined lines. No code can refer to it.
    val others = c.invisibleAnnotations?.filter { it.desc != "Lkotlin/jvm/internal/SourceDebugExtension;" }?.ifEmpty { null }
    lines.add("annotations ${text(notes)} ${text(others)}")
    for (m in metadata) for ((name, value) in m.values.chunked(2)) lines.add("metadata $name ${text(value).map { if (it < ' ') "\\${it.code}" else "$it" }.joinToString("")}")
    for (f in c.fields) if (f.access and (Opcodes.ACC_PRIVATE or Opcodes.ACC_SYNTHETIC) == 0)
        lines.add("field ${f.access} ${f.name} ${f.desc} ${f.signature} ${f.value} ${text(f.visibleAnnotations)} ${text(f.invisibleAnnotations)}")
    // The order of the methods says nothing. K2 needs accessors, also for private constructors, where this compiler has nests.
    fun own(m: MethodNode) = m.name == "<clinit>" || m.name.startsWith("access$") || m.name == "<init>" && m.desc == "(Lkotlin/jvm/internal/DefaultConstructorMarker;)V"
    lines += c.methods.filter { it.access and Opcodes.ACC_PRIVATE == 0 && !own(it) }.map { m ->
        "method ${m.access} ${m.name} ${m.desc} ${m.signature} ${m.exceptions} ${text(m.annotationDefault)} ${text(m.visibleAnnotations)} ${text(m.invisibleAnnotations)} " +
            "${text(m.visibleParameterAnnotations?.asList())} ${text(m.invisibleParameterAnnotations?.asList())}"
    }.sorted()
    lines += c.methods.filter { it.access and Opcodes.ACC_SYNTHETIC == 0 && it.name != "<clinit>" && it.name != "hashCode" && '$' !in it.name && "${c.name}.${it.name}" !in idle }.map { m ->
        "variables ${m.name} ${m.desc} ${variables(m)}"
    }.sorted()
    return lines
}

/**
 * Methods with a variable that no code can reach, with an empty lambda, whose
 * receiver no code can see, or with a variable that only K2 keeps out of an object.
 */
private val idle = setOf(
    "forms/bi8/Bi8Kt.a", "forms/chaosC/ChaosCKt.f", "forms/ge5/Z.f", "forms/m7/M7Kt.h", "forms/nn20/Nn20Kt.f", "forms/nu11/Nu11Kt.f", "forms/nz4/Nz4Kt.u", "forms/nz4/Nz4Kt.u2",
)

/**
 * The variables in the body of a method. Those of the inline functions in it
 * have names only in K2. The receivers of lambdas have other names there, as
 * have local functions, and generated methods have parameters without one here.
 */
private fun variables(m: MethodNode): List<String> {
    val first = (if (m.access and Opcodes.ACC_STATIC == 0) 1 else 0) + Type.getArgumentTypes(m.desc).sumOf { it.size }
    return m.localVariables.orEmpty().filter { it.index >= first && !it.name.startsWith("\$i\$") && !it.name.endsWith("\$iv") }
        .map { (if (it.name.startsWith("\$this\$")) "\$this" else it.name) + ":" + it.desc }.distinct().sorted()
}

private fun text(value: Any?): String = when (value) {
    null -> "[]"
    is AnnotationNode -> "@${value.desc}${text(value.values)}"
    is List<*> -> value.joinToString(",", "[", "]", transform = ::text)
    is Array<*> -> value.joinToString(".", transform = ::text)
    else -> value.toString()
}

/** Compares the headers of the classes in two directories, except for the numbered classes of lambdas. */
fun main(args: Array<String>) {
    val (expected, actual) = args.map { root ->
        File(root).walk().filter { it.extension == "kotlin_module" || it.extension == "class" && !Regex("\\$\\d").containsMatchIn(it.name) }
            .associate { it.relativeTo(File(root)).path to if (it.extension == "class") headers(it) else listOf("bytes ${it.readBytes().contentToString()}") }
    }
    var differences = 0
    for (name in (expected.keys + actual.keys).sorted()) {
        val missing = expected[name].orEmpty() - actual[name].orEmpty().toSet()
        val added = actual[name].orEmpty() - expected[name].orEmpty().toSet()
        if (expected[name] == actual[name]) continue
        differences++
        println("DIFFERS $name" + if (missing.isEmpty() && added.isEmpty()) " in the order of its fields" else "")
        for (line in missing) println("  K2      $line")
        for (line in added) println("  direct  $line")
    }
    println("files=${expected.size} differences=$differences")
    exitProcess(if (differences == 0 && expected.isNotEmpty()) 0 else 1)
}
