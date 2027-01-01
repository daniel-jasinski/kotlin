import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicInteger
import kotlin.random.Random
import org.jetbrains.kotlin.direct.Compiled
import org.jetbrains.kotlin.direct.DirectCompiler
import org.jetbrains.kotlin.direct.Options

/**
 * Makes some files of each of the [modules] a library of the others and
 * changes what these files declare. What came out of the others before must
 * not make a difference for what comes out. The result is whether that holds
 * for all of them.
 */
fun halves(modules: List<Sources>, count: Int, seed: Long, threads: Int): Boolean {
    val compiler = DirectCompiler()
    val queue = ConcurrentLinkedQueue(modules)
    val totals = ConcurrentHashMap<String, AtomicInteger>()
    fun count(what: String) { totals.computeIfAbsent(what) { AtomicInteger() }.incrementAndGet() }
    fun work() {
        while (true) {
            val module = queue.poll() ?: break
            try { check(module, compiler, count, Random((seed * 1_000_003 + module.name.hashCode()) * 31 + queue.size), ::count) } catch (e: Throwable) { println("FAILED ${module.name}: ${e.stackTraceToString()}"); count("DIFFERENT") }
        }
    }
    List(threads) { Thread(null, ::work, "halves", 16L shl 20).also { it.start() } }.forEach { it.join() }
    println("halves of ${modules.size} modules: " + totals.toSortedMap())
    return !totals.containsKey("DIFFERENT")
}

private fun check(module: Sources, compiler: DirectCompiler, count: Int, random: Random, note: (String) -> Unit) {
    if (module.files.any { !it.toString().endsWith(".kt") } || module.options.any { it.startsWith(SOURCE_SETS) }) { note("other modules"); return }
    val folder = Files.createTempDirectory("halves")
    try {
        val files = module.files.mapIndexed { i, file -> folder.resolve("$i").resolve(file.fileName.toString()).also { Files.createDirectories(it.parent); Files.copy(file, it) } }
        val texts = files.associateWithTo(LinkedHashMap()) { Files.readString(it) }
        val whole = attempt { compiler.compile(module.classpath, "main", files, Options(module.options), null) } as? Compiled ?: run { note("declined modules"); return }
        val trees = whole.files.associateTo(HashMap()) { Path.of(it.ast.file) to it.ast }
        fun build(some: Set<Path>): Map<String, ByteArray>? = (attempt { compiler.compile(module.classpath, "library", texts.keys.filter { it in some }, Options(module.options), null) } as? Compiled)?.classes
        val lower = listOf(true, false).firstNotNullOfOrNull { ofClasses -> lower(files, texts, random, ofClasses)?.takeIf { build(it) != null } } ?: run { note("modules in one piece"); return }
        val library = Files.createDirectory(folder.resolve("library"))
        val classpath = module.classpath + listOf(library)
        val options = Options(module.options + "-Xfriend-paths=$library")
        var written = emptyMap<String, ByteArray>()
        fun write(classes: Map<String, ByteArray>) {
            for (name in written.keys - classes.keys) Files.delete(library.resolve(name))
            for ((name, bytes) in classes) if (!bytes.contentEquals(written[name])) library.resolve(name).let { Files.createDirectories(it.parent); Files.write(it, bytes) }
            written = classes
        }
        fun upper() = texts.keys.filter { it !in lower }
        write(build(lower)!!)
        settle(classpath)
        var before = attempt { compiler.compile(classpath, "main", upper(), options, null) } as? Compiled ?: run { note("declined with a library"); return }

        /** Gives some files another text and compares. A null stands for a file that goes. The result is whether this could be compiled. */
        fun step(rule: String, changed: Map<Path, String?>): Boolean {
            val old = changed.keys.associateWith { texts[it] }
            val order = texts.keys.toList()
            fun put(all: Map<Path, String?>) { for ((path, text) in all) if (text == null) { Files.deleteIfExists(path); texts.remove(path) } else { Files.writeString(path, text); texts[path] = text } }
            put(changed)
            val classes = build(lower)
            var made: Any? = null
            if (classes == null) note("declined changes") else {
                val last = written
                write(classes)
                settle(classpath)
                // Nothing that this one knows comes from an earlier version.
                val expected = attempt { DirectCompiler().compile(classpath, "main", upper(), options, null) }
                made = attempt { compiler.compile(classpath, "main", upper(), options, before) }
                val kind = if (made is String) (if (made.startsWith("CRASH")) "crashed" else "declined") else if (made === before) "kept" else if ((made as Compiled).files.any { it in before.files }) "in part" else "as a whole"
                note(kind)
                note("${rule.substringBefore(' ')} $kind")
                difference(expected, made)?.let { note("DIFFERENT"); println("DIFFERENT ${module.name} $rule ${changed.keys.map { it.fileName }}: $it") }
                if (made is Compiled) before = made else write(last)
            }
            if (made !is Compiled) {
                put(old)
                val all = order.associateWith(texts::getValue)
                texts.clear()
                texts.putAll(all)
                settle(classpath)
            }
            return made is Compiled
        }
        var left = count
        repeat(count * 20) { round ->
            if (left == 0) return
            val file = lower.filter { it in texts }.random(random)
            val text = texts.getValue(file)
            val (rule, changed) = when (random.nextInt(20)) {
                in 8..19 -> reshape(text, random)?.let { (rule, now) -> rule to mapOf(file to now) }
                0 -> "empty bodies" to mapOf(file to emptied(trees.getValue(file)))
                1 -> mutate(text, random)?.let { (rule, now) -> rule to mapOf(file to now) }
                2 -> add(text, random)?.let { (rule, now) -> rule to mapOf(file to now) }
                else -> declare(trees, file, random, round)?.also { (_, all) -> lower += all.keys.filter { it !in texts } }
            } ?: return@repeat
            // Each change starts from the module as it was, which is another change.
            val back = changed.keys.associateWith { texts[it] }
            val isNew = changed.any { (path, now) -> texts[path] != now }
            if (isNew && step(rule, changed)) {
                left--
                if (!step("back from it", back)) return
            }
        }
    } finally {
        folder.toFile().deleteRecursively()
    }
}

/** Changes what a class or the type of something is. */
private fun reshape(text: String, random: Random): Pair<String, String>? {
    val (rule, place, by) = shapes.random(random)
    val found = place.findAll(text).toList().randomOrNull(random) ?: return null
    return rule to text.replaceRange(found.range, place.replace(found.value, by))
}

private val shapes = listOf(
    Triple("nullable result", Regex("(fun [^\\n={]*\\): [\\w.<>]+)"), "$1?"),
    Triple("nullable property", Regex("(va[lr] \\w+: [\\w.<>]+)"), "$1?"),
    Triple("supertypes gone", Regex("\\) : [A-Z][\\w.<>]*(\\(.*?\\))?"), ")"),
    Triple("Int to Long", Regex("\\bInt\\b"), "Long"),
    Triple("Int to Any", Regex("\\bInt\\b"), "Any"),
    Triple("Int to Short", Regex(": Int\\b"), ": Short"),
    Triple("String to CharSequence", Regex(": String\\b"), ": CharSequence"),
    Triple("no modifier", Regex("\\b(open|data|sealed|abstract|operator|inline|const|override|fun(?= interface)|private|protected|internal|out|enum|lateinit|value) "), ""),
    Triple("open", Regex("(?m)^( *)((?:data )?class|fun|val) "), "$1open $2 "),
    Triple("sealed", Regex("(?m)^( *)(?:open |abstract )?(class|interface) "), "$1sealed $2 "),
    Triple("internal", Regex("(?m)^( *)(class|fun|val|object|open|data|sealed) "), "$1internal $2 "),
    Triple("private", Regex("(?m)^( *)(class|fun|val|object|open|data|sealed) "), "$1private $2 "),
    Triple("deprecated", Regex("(?m)^( *)(class|fun|val|object|open|data|sealed|enum|inline|operator) "), "$1@Deprecated(\"\", level = DeprecationLevel.ERROR) $2 "),
    Triple("marked", Regex("(?m)^( *)(class|fun|object|open|data|sealed|enum|inline|operator) "), "$1@ExperimentalStdlibApi $2 "),
    Triple("entry", Regex("(enum class [^{]*\\{\\s*)(\\w+)(\\([^)]*\\))?"), "$1$2$3, ADDED$3"),
    Triple("number", Regex("\\b[1-9]\\b"), "7"),
    Triple("text", Regex("\"[a-z]*\""), "\"other\""),
    Triple("abstract member", Regex("(?m)^(?:open |sealed )?(?:abstract class|interface|sealed class) [^\\n]*\\{"), "$0 val added: Int get() = 1;"),
    Triple("member", Regex("(?m)^[a-z ]*(?:class|interface|object) [^\\n]*\\{"), "$0 fun describe() = 1;"),
    Triple("default value gone", Regex(" = [\\w.]+(?=[,)])"), ""),
    Triple("variance", Regex("<(out |in )?([A-Z])>"), "<out $2>"),
    Triple("bound", Regex("<([A-Z])>"), "<$1 : Any>"),
    Triple("marker of receivers", Regex("(?m)^(class|open class|interface) "), "@kotlin.contracts.ExperimentalContracts $1 "),
)

/**
 * Files that need none of the others, and that many of them need, going by the
 * names of classes in them, or by all. Names of functions are often the same
 * by chance.
 */
private fun lower(files: List<Path>, texts: Map<Path, String>, random: Random, ofClasses: Boolean): MutableSet<Path>? {
    val declared = HashMap<String, MutableSet<Path>>()
    for (file in files) for (found in DECLARATION.findAll(texts.getValue(file))) declared.getOrPut(found.groupValues[1]) { HashSet() }.add(file)
    fun needs(classes: Boolean) = files.associateWith { file -> WORD.findAll(texts.getValue(file)).filter { !classes || it.value[0].isUpperCase() }.flatMapTo(HashSet()) { declared[it.value].orEmpty() } }
    val needs = needs(ofClasses)
    val classes = needs(true)
    val all = files.map { file ->
        val found = linkedSetOf(file)
        val waiting = ArrayDeque(listOf(file))
        while (true) for (next in needs.getValue(waiting.removeFirstOrNull() ?: break)) if (found.add(next)) waiting.add(next)
        found
    }
    fun users(some: Set<Path>) = files.count { it !in some && classes.getValue(it).any(some::contains) }
    var result = emptySet<Path>()
    while (true) result = all.shuffled(random).take(1 + files.size / 2).map { result + it }.maxBy(::users).takeIf { users(it) > users(result) } ?: break
    return result.toMutableSet().takeIf { it.isNotEmpty() }
}

private val WORD = Regex("\\w+")
private val DECLARATION = Regex("^(?:[a-z@][\\w.(\")]* )*(?:class|interface|object|typealias|fun|val|var) (?:<[^=]*> )?(?:[\\w<>?*, ]+\\.)?(\\w+)", RegexOption.MULTILINE)
