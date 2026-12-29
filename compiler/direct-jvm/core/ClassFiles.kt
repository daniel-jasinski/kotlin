package org.jetbrains.kotlin.direct

import java.net.URI
import java.nio.file.FileSystems
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.ZipFile
import org.jetbrains.org.objectweb.asm.AnnotationVisitor
import org.jetbrains.org.objectweb.asm.ClassReader
import org.jetbrains.org.objectweb.asm.ClassVisitor
import org.jetbrains.org.objectweb.asm.FieldVisitor
import org.jetbrains.org.objectweb.asm.MethodVisitor
import org.jetbrains.org.objectweb.asm.Opcodes

/** The class files a compilation can see: jars and directories after those of [parent], or after the running JDK. */
class ClassPath(entries: List<Path>, private val parent: ClassPath? = null) {
    private abstract class Entry {
        abstract fun read(name: String): ByteArray?
        abstract val packages: Set<String>
        abstract val resources: List<String>
    }

    private class Jar(path: Path) : Entry() {
        private val zip = ZipFile(path.toFile())
        override val packages = HashSet<String>()
        override val resources = ArrayList<String>()

        init {
            for (entry in zip.entries()) {
                val name = entry.name
                if (name.endsWith(".class")) packages.add(name.substringBeforeLast('/', ""))
                else if (name.endsWith(".kotlin_module") || name.endsWith(".kotlin_builtins")) resources.add(name)
            }
        }

        override fun read(name: String): ByteArray? {
            if (name.substringBeforeLast('/', "") !in packages && !name.endsWith(".kotlin_builtins") && !name.endsWith(".kotlin_module")) return null
            val entry = zip.getEntry(name) ?: return null
            return zip.getInputStream(entry).use { it.readAllBytes() }
        }
    }

    private class Dir(private val root: Path) : Entry() {
        private val files = HashSet<String>()

        init {
            Files.walk(root).use { all -> all.filter { Files.isRegularFile(it) }.forEach { files.add(root.relativize(it).toString().replace('\\', '/')) } }
        }

        override val packages = files.filter { it.endsWith(".class") }.mapTo(HashSet()) { it.substringBeforeLast('/', "") }
        override val resources = files.filter { it.endsWith(".kotlin_module") }
        override fun read(name: String): ByteArray? = if (name in files) Files.readAllBytes(root.resolve(name)) else null
    }

    private object Jdk : Entry() {
        private val fs = FileSystems.getFileSystem(URI("jrt:/"))
        private val modules = HashMap<String, List<Path>>()

        init {
            Files.newDirectoryStream(fs.getPath("/packages")).use { dirs ->
                for (dir in dirs) {
                    val name = dir.fileName.toString().replace('.', '/')
                    if (!name.startsWith("java") && !name.startsWith("org/w3c") && !name.startsWith("org/xml") && !name.startsWith("jdk")) continue
                    Files.newDirectoryStream(dir).use { owners -> modules[name] = owners.map { fs.getPath("/modules", it.fileName.toString()) } }
                }
            }
        }

        override val packages: Set<String> get() = modules.keys
        override val resources: List<String> get() = emptyList()
        override fun read(name: String): ByteArray? {
            for (module in modules[name.substringBeforeLast('/', "")] ?: return null) {
                val file = module.resolve(name)
                if (Files.exists(file)) return Files.readAllBytes(file)
            }
            return null
        }
    }

    private val entries: List<Entry> = entries.map { if (Files.isDirectory(it)) Dir(it) else Jar(it) } + if (parent == null) listOf(Jdk) else emptyList()
    private val packages = HashSet<String>().apply {
        for (entry in this@ClassPath.entries) for (name in entry.packages) {
            if (name.isEmpty()) add(name)
            var prefix = name
            while (prefix.isNotEmpty() && add(prefix)) prefix = prefix.substringBeforeLast('/', "")
        }
    }

    fun hasPackage(name: String): Boolean = name in packages || parent != null && parent.hasPackage(name)
    fun read(name: String): ByteArray? = parent?.read(name) ?: entries.firstNotNullOfOrNull { it.read(name) }

    /** The files of this layer alone. */
    fun resources(suffix: String): List<ByteArray> =
        entries.flatMap { entry -> entry.resources.filter { it.endsWith(suffix) }.mapNotNull { entry.read(it) } }
}

class ClassFileMethod(val access: Int, val name: String, val desc: String, val signature: String?) {
    val annotations = ArrayList<AnnotationData>(0)
    val paramAnnotations = HashMap<Int, ArrayList<AnnotationData>>(0)
    var names: List<String>? = null
    var hasDefault = false
}

class ClassFileField(val access: Int, val name: String, val desc: String, val signature: String?, val value: Any?) {
    val annotations = ArrayList<AnnotationData>(0)
}

class AnnotationData(val desc: String, val visible: Boolean = true) {
    /** The arguments. An enum entry is there by its name, and the class of it is in [enums]. */
    val values = LinkedHashMap<String, Any?>(2)
    val enums = HashMap<String, String>(0)

    /** The JVM name of the annotation class. */
    val name: String get() = desc.substring(1, desc.length - 1)
}

/** A class file without its code. */
class ClassFile(bytes: ByteArray) : ClassVisitor(Opcodes.API_VERSION) {
    var access = 0
    var name = ""
    var signature: String? = null
    var superName: String? = null
    var interfaces: List<String> = emptyList()
    var outerName: String? = null
    var isLocal = false
    val methods = ArrayList<ClassFileMethod>()
    val fields = ArrayList<ClassFileField>()
    val annotations = ArrayList<AnnotationData>()
    val nested = ArrayList<String>()
    var permitted: ArrayList<String>? = null

    init {
        ClassReader(bytes).accept(this, ClassReader.SKIP_CODE or ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES)
    }

    val metadata: AnnotationData? get() = annotations.find { it.desc == "Lkotlin/Metadata;" }
    fun method(name: String, desc: String): ClassFileMethod? = methods.find { it.name == name && it.desc == desc }

    override fun visit(version: Int, access: Int, name: String, signature: String?, superName: String?, interfaces: Array<out String>?) {
        this.access = access
        this.name = name
        this.signature = signature
        this.superName = superName
        this.interfaces = interfaces?.toList().orEmpty()
    }

    override fun visitOuterClass(owner: String, name: String?, descriptor: String?) { isLocal = true }
    override fun visitPermittedSubclass(permittedSubclass: String) {
        (permitted ?: ArrayList<String>().also { permitted = it }).add(permittedSubclass)
    }

    override fun visitInnerClass(name: String, outerName: String?, innerName: String?, access: Int) {
        if (name == this.name) {
            this.outerName = outerName
            this.access = this.access and Opcodes.ACC_SUPER.inv() or (access and (Opcodes.ACC_STATIC or Opcodes.ACC_PRIVATE or Opcodes.ACC_PROTECTED))
            if (outerName == null || innerName == null) isLocal = true
        } else if (outerName == this.name && innerName != null) nested.add(innerName)
    }

    override fun visitAnnotation(descriptor: String, visible: Boolean): AnnotationVisitor = AnnotationData(descriptor).let { annotations.add(it); Values(it) }

    override fun visitField(access: Int, name: String, descriptor: String, signature: String?, value: Any?): FieldVisitor? {
        val field = ClassFileField(access, name, descriptor, signature, value)
        fields.add(field)
        return object : FieldVisitor(Opcodes.API_VERSION) {
            override fun visitAnnotation(descriptor: String, visible: Boolean): AnnotationVisitor = AnnotationData(descriptor).let { field.annotations.add(it); Values(it) }
        }
    }

    override fun visitMethod(access: Int, name: String, descriptor: String, signature: String?, exceptions: Array<out String>?): MethodVisitor {
        val method = ClassFileMethod(access, name, descriptor, signature)
        methods.add(method)
        return object : MethodVisitor(Opcodes.API_VERSION) {
            override fun visitAnnotation(descriptor: String, visible: Boolean): AnnotationVisitor = AnnotationData(descriptor, visible).let { method.annotations.add(it); Values(it) }
            override fun visitParameterAnnotation(parameter: Int, descriptor: String, visible: Boolean): AnnotationVisitor {
                val data = AnnotationData(descriptor, visible)
                method.paramAnnotations.getOrPut(parameter) { ArrayList(1) }.add(data)
                return Values(data)
            }
            override fun visitParameter(name: String?, access: Int) {
                if (name != null) method.names = method.names.orEmpty() + name
            }
            override fun visitAnnotationDefault(): AnnotationVisitor? { method.hasDefault = true; return null }
        }
    }

    internal class Values(private val data: AnnotationData) : AnnotationVisitor(Opcodes.API_VERSION) {
        override fun visit(name: String?, value: Any?) { data.values[name ?: "value"] = value }
        override fun visitEnum(name: String?, descriptor: String, value: String) { data.values[name ?: "value"] = value; data.enums[name ?: "value"] = descriptor }
        override fun visitArray(name: String?): AnnotationVisitor {
            val list = ArrayList<Any?>()
            data.values[name ?: "value"] = list
            return object : AnnotationVisitor(Opcodes.API_VERSION) {
                override fun visit(name: String?, value: Any?) { list.add(value) }
                override fun visitEnum(at: String?, descriptor: String, value: String) { list.add(value); data.enums[name ?: "value"] = descriptor }
                override fun visitAnnotation(at: String?, descriptor: String): AnnotationVisitor = AnnotationData(descriptor).let { list.add(it); Values(it) }
            }
        }
        override fun visitAnnotation(name: String?, descriptor: String): AnnotationVisitor = AnnotationData(descriptor).let { data.values[name ?: "value"] = it; Values(it) }
    }
}
