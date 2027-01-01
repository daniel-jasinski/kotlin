package org.jetbrains.kotlin.direct

import java.io.PrintWriter
import java.io.StringWriter
import org.jetbrains.kotlin.metadata.ProtoBuf
import org.jetbrains.kotlin.metadata.deserialization.Flags
import org.jetbrains.kotlin.metadata.deserialization.NameResolver
import org.jetbrains.kotlin.metadata.jvm.JvmProtoBuf
import org.jetbrains.kotlin.metadata.jvm.deserialization.JvmProtoBufUtil
import org.jetbrains.kotlin.protobuf.CodedInputStream
import org.jetbrains.kotlin.protobuf.MessageLite
import org.jetbrains.org.objectweb.asm.AnnotationVisitor
import org.jetbrains.org.objectweb.asm.ClassReader
import org.jetbrains.org.objectweb.asm.ClassVisitor
import org.jetbrains.org.objectweb.asm.ClassWriter
import org.jetbrains.org.objectweb.asm.MethodVisitor
import org.jetbrains.org.objectweb.asm.Opcodes
import org.jetbrains.org.objectweb.asm.util.Textifier
import org.jetbrains.org.objectweb.asm.util.TraceClassVisitor
import org.jetbrains.org.objectweb.asm.util.TraceMethodVisitor

/** The [names] that mean something else in the class files of a library now, and those of classes with other members, which the classes below them inherit. */
internal class LibraryChanges(val names: Set<String>, val bases: Set<String>)

/** Nobody can tell what a change of the library means. */
internal class Unclear : RuntimeException(null, null, false, false)

/** Stands for the code of all methods of a class. */
internal const val WHOLE = ""

/**
 * Compares the class files of a library with those before. A declaration that
 * is another one counts under its name. So does each that mentions a class
 * that is another one, and that goes on through the library. The code of a
 * method only counts if the module has a copy of it, as [codes] tells.
 *
 * [read] has all class files that the module looked into, with what they said
 * before and what they say now.
 */
internal class LibraryComparison(private val read: Map<String, List<ByteArray>>, private val codes: Map<String, Set<String>>) {
    private val names = HashSet<String>()
    private val bases = HashSet<String>()
    private val types = HashSet<String>()
    private val parents = HashSet<String>()
    private val aliased = HashSet<String>()
    private val expressions = HashSet<String>()
    private val waiting = ArrayDeque<() -> Unit>()
    private val descriptions = HashMap<ByteArray, Description>()

    private fun describe(bytes: ByteArray) = descriptions.getOrPut(bytes) { Description(bytes) }

    fun result(): LibraryChanges? {
        while (true) waiting.removeFirstOrNull()?.invoke() ?: break
        return if (names.isEmpty() && bases.isEmpty()) null else LibraryChanges(names, bases)
    }

    fun name(name: String) { names.add(name) }

    /** All that the file declares is new, gone or somewhere else. */
    fun members(bytes: ByteArray) { names.addAll(describe(bytes).members.keys) }

    /** The class file [name] has come, gone or moved. */
    fun file(name: String, old: ByteArray?, new: ByteArray?) {
        for (bytes in listOfNotNull(old, new)) describe(bytes).let { d -> names.addAll(d.members.keys.filter { !d.isClass || Changes.isWritten(it) }) }
        type(name)
        if (codes["$name.class"]?.contains(WHOLE) == true) expression(name)
    }

    /** The class file [name] says something else. */
    fun change(name: String, old: ByteArray, new: ByteArray) {
        if (!outside(old).contentEquals(outside(new))) {
            val a = describe(old)
            val b = describe(new)
            if (a.header != b.header) type(name)
            val changed = (a.members.keys + b.members.keys).filter { a.members[it] != b.members[it] }
            for (d in listOf(a, b)) members(name, d, changed)
        }
        for (method in codes["$name.class"].orEmpty()) if (code(old, method) != code(new, method)) code(name, describe(old), method)
    }

    private fun members(name: String, d: Description, changed: List<String>) {
        if (changed.isEmpty()) return
        val (written, others) = changed.partition { !d.isClass || Changes.isWritten(it) }
        names.addAll(written)
        // Code can call a member without its name, but it needs a value of the class.
        if (d.isWhole || others.isNotEmpty()) type(name)
        if (d.isOpen) inherit(name)
        // Another name for the class also stands for its constructors.
        if (d.simple in changed && aliased.add(name)) waiting.add { mentioning(name) { _, e -> names.addAll(e.aliases.filter { mentions(e.members.getValue(it), name) }) } }
    }

    private fun code(name: String, d: Description, method: String) { if (method == WHOLE) expression(name) else names.addAll(d.names(method.substringBefore('('))) }

    /** The class is not the type that it was. */
    private fun type(name: String) {
        if (!types.add(name)) return
        if (isNameless(name)) return expression(name)
        for (bytes in read["$name.class"].orEmpty()) describe(bytes).let { d ->
            names.add(d.simple)
            // The name of the class around a companion object stands for that too.
            if (d.isCompanion) names.add(d.outer!!.substringAfterLast('/').substringAfterLast('$'))
        }
        names.add(name.substringAfterLast('/').substringAfterLast('$'))
        waiting.add {
            for (other in read.keys) if (other.startsWith("$name$")) type(other.removeSuffix(".class"))
            mentioning(name) { other, d ->
                if (mentions(d.header, name)) type(other)
                members(other, d, d.members.filterValues { mentions(it, name) }.keys.toList())
                for (method in codes["$other.class"].orEmpty()) if (mentions(d.code(method), name)) code(other, d, method)
            }
        }
    }

    /** The class of an expression is another one, so that the code around it is too. */
    private fun expression(name: String) {
        if (expressions.add(name)) waiting.add { mentioning(name) { other, d -> for (method in codes["$other.class"].orEmpty()) if (other != name && mentions(d.code(method), name)) code(other, d, method) } }
    }

    /** The classes below this one have other members. */
    private fun inherit(name: String) {
        if (!parents.add(name)) return
        bases.add(name.substringAfterLast('/').substringAfterLast('$'))
        waiting.add { mentioning(name) { other, d -> if (d.file.superName == name || name in d.file.interfaces) inherit(other) } }
    }

    private inline fun mentioning(name: String, action: (String, Description) -> Unit) {
        val word = name.substringAfterLast('/').substringAfterLast('$').toByteArray()
        for ((file, versions) in read) for (bytes in versions) if (contains(bytes, word)) action(file.removeSuffix(".class"), describe(bytes))
    }

    private fun contains(bytes: ByteArray, word: ByteArray): Boolean {
        if (word.isEmpty()) return true
        for (i in 0..bytes.size - word.size) if (bytes[i] == word[0]) {
            var n = 1
            while (n < word.size && bytes[i + n] == word[n]) n++
            if (n == word.size) return true
        }
        return false
    }

    /** A class in one with type arguments is not in one piece in the signature of a Java member. */
    private fun mentions(text: String, name: String): Boolean = name in text || '$' in name && ">.${name.substringAfterLast('$')}" in text
}

/** What a class file says to the compiler, but for its code, in the order in which it says it. */
private class Description(private val bytes: ByteArray) {
    val file = ClassFile(bytes)

    /** What is about the class as a whole. */
    val header: String

    /** What is about each of its members, by the name in Kotlin. Constructors have that of the class. */
    val members = HashMap<String, String>()

    /** The members that only name a type. */
    val aliases = HashSet<String>()
    val outer: String? get() = file.outerName
    val simple: String = file.name.let { name -> outer?.takeIf { name.startsWith("$it$") }?.let { name.substring(it.length + 1) } ?: name.substringAfterLast('/') }
    var isCompanion = false
        private set

    /** Whether a change of a member changes what the class is for its users. */
    val isWhole: Boolean
    val isClass get() = file.metadata?.values?.get("k").let { it == null || it == 1 }
    val isOpen = file.access and Opcodes.ACC_FINAL == 0

    /** The members of Kotlin for the names of methods and fields. */
    private val signed = HashMap<String, LinkedHashSet<String>>()
    private val parts = HashMap<String, ArrayList<String>>()
    private val own = StringBuilder()

    init {
        val metadata = file.metadata
        own.append(file.version).append(' ').append(file.access).append(' ').append(file.name).append(' ').append(file.signature).append(' ').append(file.superName).append(file.interfaces)
            .append(file.outerName).append(file.isLocal).append(file.permitted).append(file.nested).append(file.components).append('\n')
        for (a in file.annotations) if (a !== metadata && a.desc != MAPPING) note(a, own)
        notes(file.typeNotes, own)
        val kind = metadata?.values?.get("k")
        var isFunctional = metadata == null
        if (metadata != null) {
            for ((key, value) in metadata.values) if (key != "d1" && key != "d2" || kind != 1 && kind != 2 && kind != 5) { own.append(key); value(value, own) }
            if (kind == 1) {
                val (names, proto) = JvmProtoBufUtil.readClassDataFrom(strings(metadata, "d1"), strings(metadata, "d2"))
                isFunctional = Flags.IS_FUN_INTERFACE.get(proto.flags)
                isCompanion = Flags.CLASS_KIND.get(proto.flags) == ProtoBuf.Class.Kind.COMPANION_OBJECT
                val walk = MetadataText(names, proto.typeTable, proto.versionRequirementTable)
                walk.write(proto, "Class", own)
                for (c in proto.constructorList) member(simple, walk.text(c, "Constructor"), JvmProtoBufUtil.getJvmConstructorSignature(c, names, walk.table)?.name)
                for (e in proto.enumEntryList) names.getString(e.name).let { member(it, walk.text(e, "EnumEntry"), it); own.append(it).append(' ') }
                callables(proto.functionList, proto.propertyList, proto.typeAliasList, names, walk)
            } else if (kind == 2 || kind == 5) {
                val (names, proto) = JvmProtoBufUtil.readPackageDataFrom(strings(metadata, "d1"), strings(metadata, "d2"))
                val walk = MetadataText(names, proto.typeTable, proto.versionRequirementTable)
                walk.write(proto, "Package", own)
                callables(proto.functionList, proto.propertyList, proto.typeAliasList, names, walk)
            }
        }
        for (f in file.fields) {
            if (f.access and Opcodes.ACC_ENUM != 0) own.append(f.name).append(' ')
            val at = names(f.name, metadata != null && f.access and Opcodes.ACC_PRIVATE != 0)
            val text = buildString { append("field ").append(f.access).append(f.name).append(f.desc).append(f.signature); value(f.value, this); for (a in f.annotations) note(a, this); notes(f.typeNotes, this) }
            for (name in at) part(name, text)
        }
        for (m in file.methods) {
            val isHidden = if (metadata == null) m.access and Opcodes.ACC_PRIVATE != 0 && m.access and Opcodes.ACC_SYNTHETIC != 0 else m.access and Opcodes.ACC_PRIVATE != 0 && !m.name.endsWith("-impl")
            val at = if (m.name == "<clinit>" || m.name.startsWith("access$")) emptyList() else names(m.name, isHidden)
            if (at.isEmpty()) continue
            val text = buildString {
                append("method ").append(m.access).append(m.name).append(m.desc).append(m.signature).append(m.throws).append(m.names).append(m.hasDefault)
                for (a in m.annotations) note(a, this)
                for (i in m.paramAnnotations.keys.sorted()) { append(i); for (a in m.paramAnnotations.getValue(i)) note(a, this) }
                m.default?.let { note(it, this) }
                notes(m.typeNotes, this)
            }
            for (name in at) part(name, text)
        }
        header = own.toString()
        for ((name, texts) in parts) members[name] = texts.sorted().joinToString("\n")
        isWhole = file.access and Opcodes.ACC_ANNOTATION != 0 || file.access and Opcodes.ACC_INTERFACE != 0 && isFunctional
    }

    private fun part(name: String, text: String) { parts.getOrPut(name) { ArrayList(2) }.add(text) }

    private fun member(name: String, text: String, vararg jvm: String?) {
        part(name, text)
        for (n in jvm) if (n != null) signed.getOrPut(n) { LinkedHashSet(1) }.add(name)
    }

    private fun callables(functions: List<ProtoBuf.Function>, properties: List<ProtoBuf.Property>, types: List<ProtoBuf.TypeAlias>, names: NameResolver, walk: MetadataText) {
        for (f in functions) member(names.getString(f.name), walk.text(f, "Function"), JvmProtoBufUtil.getJvmMethodSignature(f, names, walk.table)?.name)
        for (p in properties) {
            val s = p.getExtension(JvmProtoBuf.propertySignature)
            val name = names.getString(p.name)
            val all = listOf(s.getter, s.setter, s.syntheticMethod, s.delegateMethod).filter { it.hasName() }.map { names.getString(it.name) }
            member(name, walk.text(p, "Property"), name, if (s.field.hasName()) names.getString(s.field.name) else null, *all.toTypedArray())
        }
        for (t in types) names.getString(t.name).let { member(it, walk.text(t, "TypeAlias")); aliases.add(it) }
    }

    /** The names in Kotlin that a method or field can stand for. One that is [hidden] is there only if the metadata says so. */
    private fun names(jvm: String, hidden: Boolean): Collection<String> {
        signed[jvm]?.let { return it }
        for (suffix in SUFFIXES) if (jvm.endsWith(suffix)) signed[jvm.removeSuffix(suffix)]?.let { return it }
        if (hidden) return emptyList()
        return if (jvm == "<init>") listOf(simple) else jvm.split('$', '-').filter { it.isNotEmpty() }
    }

    fun names(jvm: String): Collection<String> = names(jvm, false)

    private val texts = HashMap<String, String>()

    fun code(method: String): String = texts.getOrPut(method) { code(bytes, method) }

    private fun notes(all: List<TypeNote>, out: StringBuilder) { for (n in all) { out.append(n.index).append(n.path); note(n.note, out) } }

    private fun note(a: AnnotationData, out: StringBuilder) {
        out.append('@').append(a.desc).append(a.visible).append('(')
        for ((key, v) in a.values) { out.append(key).append(a.enums[key]).append('='); value(v, out) }
        out.append(')')
    }

    private fun value(v: Any?, out: StringBuilder) {
        when (v) {
            is AnnotationData -> note(v, out)
            is List<*> -> { out.append('['); for (i in v) value(i, out); out.append(']') }
            is IntArray -> value(v.asList(), out)
            is ByteArray -> value(v.asList(), out)
            is ShortArray -> value(v.asList(), out)
            is CharArray -> value(v.asList(), out)
            is LongArray -> value(v.asList(), out)
            is BooleanArray -> value(v.asList(), out)
            is FloatArray -> value(v.asList(), out)
            is DoubleArray -> value(v.asList(), out)
            null -> out.append("null,")
            else -> out.append(v.javaClass.simpleName).append(' ').append(v).append(',')
        }
    }

    private companion object {
        /** What follows the name of a method of Kotlin in those that belong to it. */
        val SUFFIXES = listOf("\$default", FOR_INLINE, "-impl", "\$annotations")
    }
}

/** The class file without the code and where that comes from. It is the same for two versions of a class that say the same about it, in most cases. */
private fun outside(bytes: ByteArray): ByteArray {
    val result = ClassWriter(0)
    ClassReader(bytes).accept(object : ClassVisitor(Opcodes.API_VERSION, result) {
        override fun visitSource(source: String?, debug: String?) {}
        override fun visitAnnotation(descriptor: String, visible: Boolean): AnnotationVisitor? = if (descriptor == MAPPING) null else super.visitAnnotation(descriptor, visible)
    }, ClassReader.SKIP_CODE)
    return result.toByteArray()
}

/** The code of the [method] in a class file, which has its name and descriptor, or of all with [WHOLE]. */
private fun code(bytes: ByteArray, method: String): String {
    val printer = Textifier()
    val out = StringWriter()
    ClassReader(bytes).accept(if (method == WHOLE) TraceClassVisitor(null, printer, PrintWriter(out)) else object : ClassVisitor(Opcodes.API_VERSION) {
        override fun visitMethod(access: Int, name: String, descriptor: String, signature: String?, exceptions: Array<out String>?): MethodVisitor? = if (name + descriptor == method) TraceMethodVisitor(printer) else null
    }, ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES)
    if (method != WHOLE) PrintWriter(out).use(printer::print)
    return out.toString()
}

/** The annotation with the lines that the code comes from. */
private const val MAPPING = "Lkotlin/jvm/internal/SourceDebugExtension;"

/**
 * Writes messages of the metadata with names and types in the place of their
 * numbers in tables, which other declarations can change. A field that is not
 * in the [SCHEMA] makes the message unclear.
 */
private class MetadataText(private val names: NameResolver, types: ProtoBuf.TypeTable, private val requirements: ProtoBuf.VersionRequirementTable) {
    val table = org.jetbrains.kotlin.metadata.deserialization.TypeTable(types)
    private val written = HashMap<Int, String>()

    fun text(message: MessageLite, kind: String): String = buildString { write(message, kind, this) }

    fun write(message: MessageLite, kind: String, out: StringBuilder) = write(message.toByteArray(), kind, out)

    private fun write(bytes: ByteArray, kind: String, out: StringBuilder) {
        val fields = SCHEMA.getValue(kind)
        val input = CodedInputStream.newInstance(bytes)
        out.append('{')
        while (!input.isAtEnd) {
            val tag = input.readTag()
            val field = tag ushr 3
            val type = fields[field] ?: throw Unclear()
            val wire = tag and 7
            if (type == SKIP) { input.skipField(tag); continue }
            out.append(field).append(':')
            when (wire) {
                0 -> number(input.readRawVarint64(), type, out)
                1 -> out.append(input.readRawLittleEndian64())
                5 -> out.append(input.readRawLittleEndian32())
                2 -> {
                    val content = input.readByteArray()
                    if (type == BYTES) out.append(content.asList())
                    else if (type.length > 1) write(content, type, out)
                    else CodedInputStream.newInstance(content).let { while (!it.isAtEnd) number(it.readRawVarint64(), type, out) }
                }
                else -> throw Unclear()
            }
            out.append(' ')
        }
        out.append('}')
    }

    private fun number(n: Long, type: String, out: StringBuilder) {
        when (type) {
            NUMBER -> out.append(n)
            NAME -> out.append(names.getString(n.toInt()))
            CLASS_NAME -> out.append(names.getQualifiedClassName(n.toInt()).replace('.', '$')).append(if (names.isLocalClassName(n.toInt())) "." else "")
            TYPE -> out.append(written.getOrPut(n.toInt()) { text(table[n.toInt()], "Type") })
            REQUIREMENT -> write(requirements.getRequirement(n.toInt()), "VersionRequirement", out)
            else -> throw Unclear()
        }
        out.append(',')
    }

    private companion object {
        const val NUMBER = "v"
        const val NAME = "n"
        const val CLASS_NAME = "q"
        const val TYPE = "t"
        const val REQUIREMENT = "r"
        const val BYTES = "b"
        const val SKIP = "-"

        /** What each field of a message holds: one of the above or another message. Members and tables are skipped, as they are written on their own. */
        val SCHEMA: Map<String, Map<Int, String>> = mapOf(
            "Class" to "1 v, 3 q, 4 n, 5 TypeParameter, 6 Type, 2 t, 7 n, 20 Type, 21 t, 8 -, 9 -, 10 -, 11 -, 13 -, 16 q, 17 n, 18 Type, 19 t, 25 Annotation, 30 -, 31 r, 32 -, 33 PluginData, 101 n, 102 -, 103 n, 104 v",
            "Package" to "3 -, 4 -, 5 -, 30 -, 32 -, 101 n, 102 -",
            "Type" to "1 v, 2 Argument, 3 v, 4 n, 5 Type, 8 t, 6 q, 7 v, 9 n, 12 q, 10 Type, 11 t, 13 Type, 14 t, 15 Type, 16 t, 17 Annotation, 18 Type, 19 t, 100 Annotation, 101 v",
            "Argument" to "1 v, 2 Type, 3 t",
            "TypeParameter" to "1 v, 2 n, 3 v, 4 v, 5 Type, 6 t, 100 Annotation",
            "Constructor" to "1 v, 2 ValueParameter, 31 r, 32 PluginData, 3 Annotation, 100 Signature",
            "Function" to "9 v, 1 v, 2 n, 3 Type, 7 t, 4 TypeParameter, 5 Type, 8 t, 14 Type, 15 t, 10 Type, 11 t, 13 ValueParameter, 6 ValueParameter, 31 r, 32 Contract, 33 PluginData, 12 Annotation, 34 Annotation, 100 Signature, 101 n",
            "Property" to "11 v, 1 v, 2 n, 3 Type, 9 t, 4 TypeParameter, 5 Type, 10 t, 18 Type, 19 t, 12 Type, 13 t, 17 ValueParameter, 6 ValueParameter, 7 v, 8 v, 31 r, 32 PluginData, 14 Annotation, 15 Annotation, 16 Annotation, 33 Annotation, 34 Annotation, 35 Annotation, 40 Contract, 41 Contract, 100 PropertySignature, 101 v",
            "ValueParameter" to "1 v, 2 n, 3 Type, 5 t, 4 Type, 6 t, 7 Annotation, 8 Value, 9 Type, 10 t",
            "TypeAlias" to "1 v, 2 n, 3 TypeParameter, 4 Type, 5 t, 6 Type, 7 t, 8 Annotation, 31 r, 32 PluginData",
            "EnumEntry" to "1 n, 2 Annotation",
            "Annotation" to "1 q, 2 AnnotationArgument",
            "AnnotationArgument" to "1 n, 2 Value",
            "Value" to "1 v, 2 v, 3 v, 4 v, 5 n, 6 q, 7 n, 8 Annotation, 9 Value, 11 v, 10 v",
            "VersionRequirement" to "1 v, 2 v, 3 v, 4 v, 5 n, 6 v",
            "Contract" to "1 Effect",
            "Effect" to "1 v, 2 Expression, 3 Expression, 4 v, 5 v",
            "Expression" to "1 v, 2 v, 3 v, 4 Type, 5 t, 6 Expression, 7 Expression",
            "PluginData" to "1 n, 2 b",
            "Signature" to "1 n, 2 n",
            "PropertySignature" to "1 Signature, 2 Signature, 3 Signature, 4 Signature, 5 Signature",
        ).mapValues { (_, fields) -> fields.split(", ").associate { f -> f.substringBefore(' ').toInt() to f.substringAfter(' ') } }
    }
}
