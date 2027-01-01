import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicInteger
import java.util.zip.ZipFile
import kotlin.random.Random
import org.jetbrains.kotlin.direct.ClassPath
import org.jetbrains.kotlin.direct.Compiled
import org.jetbrains.kotlin.direct.DirectCompiler
import org.jetbrains.kotlin.direct.Options
import org.jetbrains.org.objectweb.asm.AnnotationVisitor
import org.jetbrains.org.objectweb.asm.ClassReader
import org.jetbrains.org.objectweb.asm.ClassVisitor
import org.jetbrains.org.objectweb.asm.ClassWriter
import org.jetbrains.org.objectweb.asm.MethodVisitor
import org.jetbrains.org.objectweb.asm.Opcodes

private const val PAUSE = 30L

/** Waits until the compiler trusts the times of the files. A few of many thousands look like those of a coarse file system. */
internal fun settle(classpath: List<Path>) {
    do Thread.sleep(PAUSE) while (ClassPath.stamps(classpath) == null)
}

/**
 * Changes the class files of a library that the [modules] use, one after
 * another, and sometimes a source at the same time. What came out before the
 * change must not make a difference for what comes out. The result is whether
 * that holds for all of them.
 */
fun libraries(modules: List<Sources>, count: Int, seed: Long, threads: Int): Boolean {
    val compiler = DirectCompiler()
    val queue = ConcurrentLinkedQueue(modules)
    val totals = ConcurrentHashMap<String, AtomicInteger>()
    fun count(what: String) { totals.computeIfAbsent(what) { AtomicInteger() }.incrementAndGet() }
    fun work() {
        while (true) {
            val module = queue.poll() ?: break
            try { check(module, compiler, count, Random(seed * 1_000_003 + module.name.hashCode()), ::count) } catch (e: Throwable) { println("FAILED ${module.name}: ${e.stackTraceToString()}"); count("DIFFERENT") }
        }
    }
    List(threads) { Thread(null, ::work, "libraries", 16L shl 20).also { it.start() } }.forEach { it.join() }
    println("libraries of ${modules.size} modules: " + totals.toSortedMap())
    return !totals.containsKey("DIFFERENT")
}

private fun check(module: Sources, compiler: DirectCompiler, count: Int, random: Random, note: (String) -> Unit) {
    val folder = Files.createTempDirectory("libraries")
    try {
        // Nothing that this one knows comes from an earlier version.
        fun judge(classpath: List<Path>, sources: List<Path>, options: List<String>) = attempt { DirectCompiler().compile(classpath, "main", sources, Options(options), null) }
        val first = module.files.mapIndexed { i, file -> folder.resolve("$i").resolve(file.fileName.toString()).also { Files.createDirectories(it.parent); Files.copy(file, it) } }
        val sources = placed(module.options, module.files.map { it.toString() }.zip(first).toMap())
        val start = attempt { compiler.compile(module.classpath, "main", first, Options(sources), null) }
        if (start !is Compiled) { note("declined modules"); return }
        val asked = start.inquiries ?: run { note("modules with a class of a library"); return }
        // The jar among those that the module reads gets a directory, where a file can change alone.
        val others = module.classpath.filter { !it.fileName.toString().startsWith("kotlin-stdlib") }
        val used = others.indices.filter { Files.isRegularFile(others[it]) && asked.read(it).isNotEmpty() }
        val place = used.randomOrNull(random) ?: run { note("modules without a library"); return }
        val library = Files.createDirectory(folder.resolve("library"))
        ZipFile(others[place].toFile()).use { zip ->
            for (entry in zip.entries()) if (!entry.isDirectory && (entry.name.endsWith(".class") || entry.name.startsWith("META-INF/") && entry.name.endsWith(".kotlin_module"))) {
                val to = library.resolve(entry.name).normalize()
                if (!to.startsWith(library)) continue
                Files.createDirectories(to.parent)
                zip.getInputStream(entry).use { Files.copy(it, to) }
            }
        }
        val classpath = module.classpath.map { if (it == others[place]) library else it }
        settle(classpath)
        val options = sources.map { it.replace(others[place].toString(), library.toString()) }
        var before = attempt { compiler.compile(classpath, "main", first, Options(options), null) } as? Compiled ?: run { note("declined with a directory"); return }
        val all = Files.walk(library).use { files -> files.filter { Files.isRegularFile(it) }.map { library.relativize(it).toString() }.toList() }.sorted()
        repeat(count) {
            val inquiries = before.inquiries!!
            val read = inquiries.read(place).sorted()
            val missing = inquiries.missing().filter { it.endsWith(".class") && Files.isDirectory(library.resolve(it).parent) }.sorted()
            val (rule, name, bytes) = change(library, all, read, missing, random) ?: return@repeat
            val file = library.resolve(name)
            val old = if (Files.exists(file)) Files.readAllBytes(file) else null
            fun put(content: ByteArray?) { if (content == null) Files.deleteIfExists(file) else Files.write(file, content) }
            val source = first.random(random)
            val text = Files.readString(source)
            val edit = random.nextInt(3) == 0
            put(bytes)
            if (edit) Files.writeString(source, "$text\nprivate fun added$it(x: Int) = x\n")
            settle(classpath)
            fun step(what: String) {
                val expected = judge(classpath, first, options)
                val made = attempt { compiler.compile(classpath, "main", first, Options(options), before) }
                val kind = if (made is String) (if (made.startsWith("CRASH")) "crashed" else "declined") else if (made === before) "kept" else if ((made as Compiled).files.any { it in before.files }) "in part" else "as a whole"
                note(kind)
                if (kind == "crashed") println("${module.name} $what $name: $made")
                note("$what $kind")
                difference(expected, made)?.let { note("DIFFERENT"); println("DIFFERENT ${module.name} $what $name: $it") }
                // Without them the next version has nothing to go by.
                if (made is Compiled && made.inquiries != null) before = made
            }
            step(rule + if (edit) " and a source" else "")
            if (random.nextInt(3) > 0) {
                put(old)
                if (edit) Files.writeString(source, text)
                settle(classpath)
                step("$rule back")
            }
        }
    } finally {
        folder.toFile().deleteRecursively()
    }
}

/** Whether a library that is no friend any more, as it has moved, keeps what is internal to itself. */
fun friends(classpath: List<Path>): Boolean {
    val folder = Files.createTempDirectory("friends")
    try {
        val compiler = DirectCompiler()
        fun write(name: String, text: String): Path = folder.resolve(name).also { Files.writeString(it, text) }
        val first = Files.createDirectory(folder.resolve("first"))
        for ((name, bytes) in compiler.compile(classpath, "library", listOf(write("lib.kt", "package lib\ninternal fun f() = 1")), Options(shared))) first.resolve(name).let { Files.createDirectories(it.parent); Files.write(it, bytes) }
        val source = write("a.kt", "import lib.f\nfun test() { println(f()) }")
        val options = Options(shared + "-Xfriend-paths=$first")
        settle(classpath + listOf(first))
        val before = compiler.compile(classpath + listOf(first), "main", listOf(source), options, null)
        val second = Files.move(first, folder.resolve("second"))
        val made = attempt { compiler.compile(classpath + listOf(second), "main", listOf(source), options, before) }
        return (made is String).also { if (!it) println("DIFFERENT friend that has moved") }
    } finally {
        folder.toFile().deleteRecursively()
    }
}

/** A change of a class file: what it is, the name of the file, and the new content or null if it goes. */
private fun change(library: Path, all: List<String>, read: List<String>, missing: List<String>, random: Random): Triple<String, String, ByteArray?>? {
    val name = (if (random.nextInt(4) == 0) all else read).filter { it.endsWith(".class") && Files.exists(library.resolve(it)) }.randomOrNull(random) ?: return null
    val asked = if (name in read) "read" else "other"
    fun bytes() = Files.readAllBytes(library.resolve(name))
    return when (random.nextInt(8)) {
        0 -> Triple("remove $asked", name, null)
        1 -> Triple("same $asked", name, bytes())
        2, 3 -> {
            // The module looked for a class here and went on.
            val new = missing.randomOrNull(random) ?: return null
            val writer = ClassWriter(0)
            writer.visit(Opcodes.V11, Opcodes.ACC_PUBLIC or Opcodes.ACC_SUPER, new.removeSuffix(".class"), null, "java/lang/Object", null)
            Triple("add", new, writer.toByteArray())
        }
        4 -> {
            val module = all.filter { it.endsWith(".kotlin_module") && Files.exists(library.resolve(it)) }.randomOrNull(random) ?: return null
            Triple("remove module", module, null)
        }
        5 -> Triple("no annotations $asked", name, rewritten(bytes()) { out -> object : ClassVisitor(Opcodes.API_VERSION, out) {
            override fun visitAnnotation(descriptor: String, visible: Boolean): AnnotationVisitor? = null
        } })
        else -> {
            val methods = ArrayList<String>()
            ClassReader(bytes()).accept(object : ClassVisitor(Opcodes.API_VERSION) {
                override fun visitMethod(access: Int, name: String, descriptor: String, signature: String?, exceptions: Array<out String>?): MethodVisitor? { methods += name + descriptor; return null }
            }, ClassReader.SKIP_CODE)
            val one = methods.randomOrNull(random) ?: return null
            val access = random.nextBoolean()
            Triple((if (access) "private method " else "remove method ") + asked, name, rewritten(bytes()) { out -> object : ClassVisitor(Opcodes.API_VERSION, out) {
                override fun visitMethod(a: Int, n: String, d: String, signature: String?, exceptions: Array<out String>?): MethodVisitor? =
                    if (n + d != one) super.visitMethod(a, n, d, signature, exceptions)
                    else if (access) super.visitMethod(a and (Opcodes.ACC_PUBLIC or Opcodes.ACC_PROTECTED).inv() or Opcodes.ACC_PRIVATE, n, d, signature, exceptions) else null
            } })
        }
    }
}

private fun rewritten(bytes: ByteArray, change: (ClassWriter) -> ClassVisitor): ByteArray = ClassWriter(0).also { ClassReader(bytes).accept(change(it), 0) }.toByteArray()
