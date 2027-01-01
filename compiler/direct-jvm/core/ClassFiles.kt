package org.jetbrains.kotlin.direct

import java.net.URI
import java.nio.file.FileSystems
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.attribute.BasicFileAttributes
import java.util.concurrent.TimeUnit
import java.util.zip.ZipFile
import org.jetbrains.kotlin.metadata.deserialization.MetadataVersion
import org.jetbrains.kotlin.metadata.jvm.deserialization.ModuleMapping
import org.jetbrains.org.objectweb.asm.AnnotationVisitor
import org.jetbrains.org.objectweb.asm.ClassReader
import org.jetbrains.org.objectweb.asm.ClassVisitor
import org.jetbrains.org.objectweb.asm.FieldVisitor
import org.jetbrains.org.objectweb.asm.MethodVisitor
import org.jetbrains.org.objectweb.asm.ModuleVisitor
import org.jetbrains.org.objectweb.asm.Opcodes
import org.jetbrains.org.objectweb.asm.RecordComponentVisitor
import org.jetbrains.org.objectweb.asm.TypePath
import org.jetbrains.org.objectweb.asm.TypeReference

/** How coarse the times of a file system can be, in milliseconds. */
private const val COARSE = 2000
private const val FINE = 20

/** The class files a compilation can see: jars and directories after those of [parent], or after the JDK, which is the running one without a [jdk]. With a [release] it has only what Java of that version had. */
class ClassPath private constructor(private val entries: List<Entry>, private val keys: List<Path>, private val parent: ClassPath?, internal val inquiries: Inquiries?) {
    constructor(entries: List<Path>, jdk: Path?, release: Int?) : this(entries.map(::open) + java(jdk, release), entries.map(::key), null, null)

    /** The [entries] with the names [paths] after those of [parent]. With [stamps] it keeps what it is asked. */
    internal constructor(entries: List<Entry>, paths: List<Path>, parent: ClassPath, stamps: List<List<Any>>?) :
        this(entries, paths.map(::key), parent, stamps?.let { Inquiries(it, entries.map(Entry::contents), entries.map(Entry::kept)) })

    companion object {
        /** The one name of a file or directory. */
        fun key(path: Path): Path = path.toAbsolutePath().normalize()

        /**
         * What tells the content of each of the [entries] from any other: its
         * files with their sizes and times, after its path. It is null when a file is so new
         * that it could change once more without another time.
         */
        fun stamps(entries: List<Path>): List<List<Any>>? {
            val now = System.currentTimeMillis()
            return entries.map { stamp(it, now) ?: return null }
        }

        private fun stamp(entry: Path, now: Long): List<Any>? {
            var isSettled = true
            val stamps = ArrayList<Any>(4)
            stamps.add(entry)
            Files.walkFileTree(entry, object : SimpleFileVisitor<Path>() {
                override fun visitFile(file: Path, attributes: BasicFileAttributes): FileVisitResult {
                    val time = attributes.lastModifiedTime()
                    // Without anything finer than a millisecond the times are hardly finer than a second or two.
                    if (time.toMillis() > now - if (time.to(TimeUnit.NANOSECONDS) % 1_000_000 == 0L) COARSE else FINE) isSettled = false
                    stamps.add(file)
                    stamps.add(attributes.size())
                    stamps.add(time)
                    // Another file with an old time can take the place of one.
                    attributes.fileKey()?.let(stamps::add)
                    return if (isSettled) FileVisitResult.CONTINUE else FileVisitResult.TERMINATE
                }
            })
            return stamps.takeIf { isSettled }
        }

        /** The jar or directory at [path]. */
        internal fun open(path: Path): Entry = if (Files.isDirectory(path)) Dir(path) else Jar(path)

        /** The classes of the JDK. For its own version it has more of them than the API. */
        private fun java(jdk: Path?, release: Int?): Entry {
            if (release == null) return Jdk(jdk)
            val home = jdk ?: key(Path.of(System.getProperty("java.home")))
            val own = home.resolve("release").takeIf { Files.exists(it) }?.let { Files.readAllLines(it) }.orEmpty().find { it.startsWith("JAVA_VERSION=") }
                ?.substringAfter('"')?.takeWhile { it.isDigit() } ?: decline("JDK of unknown version")
            return if (own == release.toString()) Jdk(jdk) else OldJdk(home, release)
        }
    }

    /** Class files that several class paths can share. It is opened with the first question. */
    internal abstract class Entry {
        abstract fun read(name: String): ByteArray?
        abstract fun has(name: String): Boolean
        abstract val packages: Set<String>
        abstract val resources: List<String>
        val kept = ReadFiles()

        /** The class file, which stays the same for all that ask for it. */
        fun file(name: String): ByteArray? = kept[name] ?: read(name)?.also { kept.add(name, it) }

        /** What the Kotlin modules in it say. */
        val mappings: List<ModuleMapping> by lazy {
            resources.filter { it.endsWith(".kotlin_module") }.mapNotNull(::read).map { ModuleMapping.loadModuleMapping(it, "module", true, true, MetadataVersion.INSTANCE) {} }
        }

        /** With each package also those around it. */
        val contents: Contents by lazy {
            val all = HashSet<String>()
            for (name in packages) {
                if (name.isEmpty()) all.add(name)
                var prefix = name
                while (prefix.isNotEmpty() && all.add(prefix)) prefix = prefix.substringBeforeLast('/', "")
            }
            val parts = HashMap<String, ArrayList<Pair<String, String>>>()
            for (mapping in mappings) for ((name, found) in mapping.packageFqName2Parts) {
                val list = parts.getOrPut(name.replace('.', '/')) { ArrayList() }
                for (part in found.parts) list.add(part to (found.getMultifileFacadeName(part) ?: part))
            }
            Contents(all, parts, mappings.all { it.moduleData.optionalAnnotations.isEmpty() } && resources.none { it.endsWith(".kotlin_builtins") })
        }
    }

    private class Jar(path: Path) : Entry() {
        private val zip by lazy { ZipFile(path.toFile()) }
        private val listed by lazy {
            val packages = HashSet<String>()
            val resources = ArrayList<String>()
            for (entry in zip.entries()) {
                val name = entry.name
                if (name.endsWith(".class")) packages.add(name.substringBeforeLast('/', ""))
                else if (name.endsWith(".kotlin_module") || name.endsWith(".kotlin_builtins")) resources.add(name)
            }
            packages to resources
        }
        override val packages: Set<String> get() = listed.first
        override val resources: List<String> get() = listed.second

        override fun read(name: String): ByteArray? {
            if (name.substringBeforeLast('/', "") !in packages && !name.endsWith(".kotlin_builtins") && !name.endsWith(".kotlin_module")) return null
            val entry = zip.getEntry(name) ?: return null
            return zip.getInputStream(entry).use { it.readAllBytes() }
        }

        override fun has(name: String): Boolean = name.substringBeforeLast('/', "") in packages && zip.getEntry(name) != null
    }

    private class Dir(private val root: Path) : Entry() {
        private val files by lazy { Files.walk(root).use { all -> all.filter { Files.isRegularFile(it) }.map { root.relativize(it).toString().replace('\\', '/') }.toList() }.toHashSet() }
        override val packages by lazy { files.filter { it.endsWith(".class") }.mapTo(HashSet()) { it.substringBeforeLast('/', "") } }
        override val resources by lazy { files.filter { it.endsWith(".kotlin_module") } }
        override fun read(name: String): ByteArray? = if (name in files) Files.readAllBytes(root.resolve(name)) else null
        override fun has(name: String): Boolean = name in files
    }

    private class Jdk(home: Path?) : Entry() {
        private val fs = when {
            home == null || home == key(Path.of(System.getProperty("java.home"))) -> FileSystems.getFileSystem(URI("jrt:/"))
            Files.exists(home.resolve("lib/modules")) -> FileSystems.newFileSystem(URI("jrt:/"), mapOf("java.home" to home.toString()))
            else -> decline("JDK without modules")
        }

        /** The packages that code outside of any module can use, each with the directory of its module. */
        private val owners = HashMap<String, Path>()

        init {
            val roots = fs.getPath("/modules")
            val standard = hashSetOf("java.base")
            module(roots.resolve("java.se")) { requires, _ -> standard += requires }
            Files.newDirectoryStream(roots).use { all ->
                for (root in all) if (root.fileName.toString().let { !it.startsWith("java.") || it in standard }) module(root) { _, exports -> for (name in exports) owners[name] = root }
            }
        }

        /** Hands on the modules that one needs and the packages it opens to everyone. */
        private fun module(root: Path, use: (List<String>, List<String>) -> Unit) {
            val requires = ArrayList<String>()
            val exports = ArrayList<String>()
            ClassReader(Files.readAllBytes(root.resolve("module-info.class"))).accept(object : ClassVisitor(Opcodes.API_VERSION) {
                override fun visitModule(name: String, access: Int, version: String?) = object : ModuleVisitor(Opcodes.API_VERSION) {
                    override fun visitRequire(name: String, access: Int, version: String?) { requires += name }
                    override fun visitExport(pack: String, access: Int, modules: Array<String>?) { if (modules == null) exports += pack }
                }
            }, ClassReader.SKIP_CODE or ClassReader.SKIP_DEBUG)
            use(requires, exports)
        }

        override val packages: Set<String> get() = owners.keys
        override val resources: List<String> get() = emptyList()
        override fun read(name: String): ByteArray? = find(name)?.let(Files::readAllBytes)
        override fun has(name: String): Boolean = find(name) != null
        private fun find(name: String): Path? = owners[name.substringBeforeLast('/', "")]?.resolve(name)?.takeIf { Files.exists(it) }
    }

    /**
     * The API of an older Java, which a JDK keeps in `ct.sym`. A directory at
     * the top of it has a letter or digit for each version that it belongs to.
     */
    private class OldJdk(home: Path, release: Int) : Entry() {
        private val zip = home.resolve("lib/ct.sym").let { if (Files.exists(it)) ZipFile(it.toFile()) else decline("JDK without the API of Java $release") }
        private val files = HashMap<String, String>()
        override val packages = HashSet<String>()
        override val resources: List<String> get() = emptyList()

        init {
            val version = release.toString(Character.MAX_RADIX).uppercase()
            for (entry in zip.entries()) {
                val (versions, _, name) = entry.name.split('/', limit = 3).takeIf { it.size == 3 } ?: continue
                if (version !in versions || '-' in versions || !name.endsWith(".sig")) continue
                val pack = name.substringBeforeLast('/', "")
                packages.add(pack)
                files[name.removeSuffix(".sig") + ".class"] = entry.name
            }
            if (files.isEmpty()) decline("JDK without the API of Java $release")
        }

        override fun read(name: String): ByteArray? = files[name]?.let { file -> zip.getInputStream(zip.getEntry(file)).use { it.readAllBytes() } }
        override fun has(name: String): Boolean = name in files
    }

    private val packages = entries.flatMapTo(HashSet()) { it.contents.packages }

    fun hasPackage(name: String): Boolean {
        inquiries?.aboutPackage(name)
        return name in packages || parent != null && parent.hasPackage(name)
    }

    fun has(name: String): Boolean = parent != null && parent.has(name) || find(name) < entries.size

    /** The entry that has the file, or null when it comes from the JDK. */
    fun home(name: String): Path? = parent?.home(name) ?: keys.getOrNull(find(name))

    fun read(name: String): ByteArray? {
        parent?.read(name)?.let { return it }
        for ((i, entry) in entries.withIndex()) (if (inquiries == null) entry.read(name) else entry.file(name))?.let { inquiries?.read(name, i); return it }
        inquiries?.has(name, entries.size)
        return null
    }

    /** Reads a class file to copy the code of a [method], by its name and descriptor, or of all. */
    internal fun copy(name: String, method: String = WHOLE): ByteArray? = read(name)?.also { inquiries?.copied(name, method) }

    /** The place of the first entry that has the file, or the number of entries. */
    private fun find(name: String): Int = entries.indexOfFirst { it.has(name) }.let { if (it < 0) entries.size else it }.also { inquiries?.has(name, it) }

    /** What the Kotlin modules of this layer say, and the files of builtins in it. */
    internal val mappings: List<ModuleMapping> get() = entries.flatMap { it.mappings }
    internal fun parts(): Map<String, List<Pair<String, String>>> {
        val result = HashMap<String, List<Pair<String, String>>>()
        for (entry in entries) for ((name, parts) in entry.contents.parts) result.merge(name, parts) { a, b -> a + b }
        return result
    }
    internal fun builtins(): List<ByteArray> = entries.flatMap { entry -> entry.resources.filter { it.endsWith(".kotlin_builtins") }.mapNotNull(entry::read) }
}

class ClassFileMethod(val access: Int, val name: String, val desc: String, val signature: String?, val throws: List<String> = emptyList()) {
    val annotations = ArrayList<AnnotationData>(0)
    val paramAnnotations = HashMap<Int, ArrayList<AnnotationData>>(0)
    var names: List<String>? = null
    var hasDefault = false

    /** What the method of an annotation gives by default, as the argument `value`. Only a class file has it. */
    var default: AnnotationData? = null
    var typeNotes: List<TypeNote> = emptyList()
}

open class ClassFileField(val access: Int, val name: String, val desc: String, val signature: String?, open val value: Any?) {
    val annotations = ArrayList<AnnotationData>(0)
    var typeNotes: List<TypeNote> = emptyList()
}

/**
 * An annotation inside the type of a parameter, or of the result or field
 * when [index] is negative. The [path] leads to the place as in a class file:
 * `[` for an element, `*` for a bound and `1;` for an argument.
 */
class TypeNote(val index: Int, val path: String, val note: AnnotationData)

open class AnnotationData(val desc: String, val visible: Boolean = true) {
    /** The arguments. An enum entry is there by its name, and the class of it is in [enums]. */
    open val values: Map<String, Any?> get() = read
    internal val read = LinkedHashMap<String, Any?>(2)
    val enums = HashMap<String, String>(0)

    /** The JVM name of the annotation class. */
    val name: String get() = desc.substring(1, desc.length - 1)
}

/** What a class file says about its class, or would say about one in a Java source. */
interface ClassInfo {
    val access: Int
    val name: String
    val signature: String?
    val superName: String?
    val interfaces: List<String>
    val outerName: String?
    val isLocal: Boolean
    val permitted: List<String>?
    val methods: List<ClassFileMethod>
    val fields: List<ClassFileField>
    val annotations: List<AnnotationData>
    val typeNotes: List<TypeNote>
    val nested: List<String>

    /** The names of the components, for a record. */
    val components: List<String>?
}

internal fun ClassInfo.method(name: String, desc: String): ClassFileMethod? = methods.find { it.name == name && it.desc == desc }

/**
 * The descriptor in the class file for one from its metadata. A tool that moves
 * the packages of a library can leave the descriptors in the metadata as they were.
 */
internal fun ClassInfo.descriptor(name: String, desc: String): String =
    if (method(name, desc) != null) desc else methods.singleOrNull { it.name == name && moved(desc, it.desc) }?.desc ?: desc

/** Whether [to] is [from] with some of the classes in a package further in. */
internal fun moved(from: String, to: String): Boolean {
    val a = from.split(';')
    val b = to.split(';')
    return a.size == b.size && a.indices.all { i ->
        val at = a[i].indexOf('L')
        a[i] == b[i] || at >= 0 && b[i].startsWith(a[i].substring(0, at + 1)) && b[i].endsWith("/" + a[i].substring(at + 1))
    }
}

/** The [TypeNote.index] of what stands on a type parameter or a supertype. */
internal const val BOUNDS = -2

/** The [TypeNote.index] of a type parameter itself. */
internal fun paramIndex(param: Int): Int = Int.MIN_VALUE + param

/** The [TypeNote.index] of a bound. The first interface has the number 1, even if there is no class before it. */
internal fun boundIndex(param: Int, number: Int): Int = BOUNDS - 1 - param * 256 - number

/** The [TypeNote.index] of a supertype, counted from the superclass on. */
internal fun superIndex(number: Int): Int = Int.MIN_VALUE + 256 + number

private const val ON_CLASS_PARAMETER = 0x00
private const val ON_TYPE_PARAMETER = 0x01
private const val ON_SUPERTYPE = 0x10
private const val ON_CLASS_BOUND = 0x11
private const val ON_BOUND = 0x12
private const val ON_RESULT = 0x14
private const val ON_PARAMETER = 0x16

/** A class file without its code. */
class ClassFile(bytes: ByteArray) : ClassVisitor(Opcodes.API_VERSION), ClassInfo {
    /** The version of the class file. */
    var version = 0
    override var access = 0
    override var name = ""
    override var signature: String? = null
    override var superName: String? = null
    override var interfaces: List<String> = emptyList()
    override var outerName: String? = null
    override var isLocal = false
    override var permitted: ArrayList<String>? = null
    override val methods = ArrayList<ClassFileMethod>()
    override val fields = ArrayList<ClassFileField>()
    override val annotations = ArrayList<AnnotationData>()
    override val typeNotes = ArrayList<TypeNote>(0)
    override val nested = ArrayList<String>()
    override var components: ArrayList<String>? = null

    init {
        ClassReader(bytes).accept(this, ClassReader.SKIP_CODE or ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES)
    }

    val metadata: AnnotationData? get() = annotations.find { it.desc == "Lkotlin/Metadata;" }

    override fun visit(version: Int, access: Int, name: String, signature: String?, superName: String?, interfaces: Array<out String>?) {
        this.version = version and 0xFFFF
        this.access = access
        this.name = name
        this.signature = signature
        this.superName = superName
        this.interfaces = interfaces?.toList().orEmpty()
        if (superName == RECORD) components = ArrayList()
    }

    override fun visitOuterClass(owner: String, name: String?, descriptor: String?) { isLocal = true }
    override fun visitPermittedSubclass(permittedSubclass: String) { (permitted ?: ArrayList<String>().also { permitted = it }).add(permittedSubclass) }
    override fun visitRecordComponent(name: String, descriptor: String, signature: String?): RecordComponentVisitor? { components?.add(name); return null }

    override fun visitInnerClass(name: String, outerName: String?, innerName: String?, access: Int) {
        if (name == this.name) {
            this.outerName = outerName
            this.access = this.access and Opcodes.ACC_SUPER.inv() or (access and (Opcodes.ACC_STATIC or Opcodes.ACC_PRIVATE or Opcodes.ACC_PROTECTED))
            if (outerName == null || innerName == null) isLocal = true
        } else if (outerName == this.name && innerName != null) nested.add(innerName)
    }

    override fun visitAnnotation(descriptor: String, visible: Boolean): AnnotationVisitor = AnnotationData(descriptor).let { annotations.add(it); Values(it) }

    override fun visitTypeAnnotation(typeRef: Int, typePath: TypePath?, descriptor: String, visible: Boolean): AnnotationVisitor? {
        val at = TypeReference(typeRef)
        val index = when (at.sort) {
            ON_CLASS_PARAMETER -> paramIndex(at.typeParameterIndex)
            ON_SUPERTYPE -> superIndex(at.superTypeIndex + 1)
            ON_CLASS_BOUND -> boundIndex(at.typeParameterIndex, at.typeParameterBoundIndex)
            else -> return null
        }
        return AnnotationData(descriptor).let { typeNotes.add(TypeNote(index, typePath?.toString().orEmpty(), it)); Values(it) }
    }

    override fun visitField(access: Int, name: String, descriptor: String, signature: String?, value: Any?): FieldVisitor? {
        val field = ClassFileField(access, name, descriptor, signature, value)
        fields.add(field)
        return object : FieldVisitor(Opcodes.API_VERSION) {
            override fun visitAnnotation(descriptor: String, visible: Boolean): AnnotationVisitor = AnnotationData(descriptor).let { field.annotations.add(it); Values(it) }
            override fun visitTypeAnnotation(typeRef: Int, typePath: TypePath?, descriptor: String, visible: Boolean): AnnotationVisitor {
                val data = AnnotationData(descriptor)
                field.typeNotes = field.typeNotes + TypeNote(-1, typePath?.toString().orEmpty(), data)
                return Values(data)
            }
        }
    }

    override fun visitMethod(access: Int, name: String, descriptor: String, signature: String?, exceptions: Array<out String>?): MethodVisitor {
        val method = ClassFileMethod(access, name, descriptor, signature, exceptions?.asList().orEmpty())
        methods.add(method)
        return object : MethodVisitor(Opcodes.API_VERSION) {
            override fun visitAnnotation(descriptor: String, visible: Boolean): AnnotationVisitor = AnnotationData(descriptor, visible).let { method.annotations.add(it); Values(it) }
            override fun visitParameterAnnotation(parameter: Int, descriptor: String, visible: Boolean): AnnotationVisitor {
                val data = AnnotationData(descriptor, visible)
                method.paramAnnotations.getOrPut(parameter) { ArrayList(1) }.add(data)
                return Values(data)
            }
            override fun visitTypeAnnotation(typeRef: Int, typePath: TypePath?, descriptor: String, visible: Boolean): AnnotationVisitor? {
                val at = TypeReference(typeRef)
                val index = when (at.sort) {
                    ON_RESULT -> -1
                    ON_PARAMETER -> at.formalParameterIndex
                    ON_TYPE_PARAMETER -> paramIndex(at.typeParameterIndex)
                    ON_BOUND -> boundIndex(at.typeParameterIndex, at.typeParameterBoundIndex)
                    else -> return null
                }
                val data = AnnotationData(descriptor)
                method.typeNotes = method.typeNotes + TypeNote(index, typePath?.toString().orEmpty(), data)
                return Values(data)
            }
            override fun visitParameter(name: String?, access: Int) {
                if (name != null) method.names = method.names.orEmpty() + name
            }
            override fun visitAnnotationDefault(): AnnotationVisitor { method.hasDefault = true; return AnnotationData("").let { method.default = it; Values(it) } }
        }
    }

    internal class Values(private val data: AnnotationData) : AnnotationVisitor(Opcodes.API_VERSION) {
        override fun visit(name: String?, value: Any?) { data.read[name ?: "value"] = value }
        override fun visitEnum(name: String?, descriptor: String, value: String) { data.read[name ?: "value"] = value; data.enums[name ?: "value"] = descriptor }
        override fun visitArray(name: String?): AnnotationVisitor {
            val list = ArrayList<Any?>()
            data.read[name ?: "value"] = list
            return object : AnnotationVisitor(Opcodes.API_VERSION) {
                override fun visit(name: String?, value: Any?) { list.add(value) }
                override fun visitEnum(at: String?, descriptor: String, value: String) { list.add(value); data.enums[name ?: "value"] = descriptor }
                override fun visitAnnotation(at: String?, descriptor: String): AnnotationVisitor = AnnotationData(descriptor).let { list.add(it); Values(it) }
            }
        }
        override fun visitAnnotation(name: String?, descriptor: String): AnnotationVisitor = AnnotationData(descriptor).let { data.read[name ?: "value"] = it; Values(it) }
    }
}
