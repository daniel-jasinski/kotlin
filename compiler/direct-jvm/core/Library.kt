package org.jetbrains.kotlin.direct

import java.io.ByteArrayInputStream
import java.util.concurrent.ConcurrentHashMap
import org.jetbrains.kotlin.builtins.jvm.JavaToKotlinClassMap
import org.jetbrains.kotlin.builtins.jvm.JvmBuiltInsSignatures
import org.jetbrains.kotlin.metadata.ProtoBuf
import org.jetbrains.kotlin.metadata.deserialization.Flags
import org.jetbrains.kotlin.metadata.deserialization.MetadataVersion
import org.jetbrains.kotlin.metadata.deserialization.NameResolver
import org.jetbrains.kotlin.metadata.deserialization.NameResolverImpl
import org.jetbrains.kotlin.metadata.deserialization.TypeTable
import org.jetbrains.kotlin.metadata.deserialization.expandedType
import org.jetbrains.kotlin.metadata.deserialization.flexibleUpperBound
import org.jetbrains.kotlin.metadata.deserialization.outerType
import org.jetbrains.kotlin.metadata.deserialization.receiverType
import org.jetbrains.kotlin.metadata.deserialization.returnType
import org.jetbrains.kotlin.metadata.deserialization.supertypes
import org.jetbrains.kotlin.metadata.deserialization.type
import org.jetbrains.kotlin.metadata.deserialization.upperBounds
import org.jetbrains.kotlin.metadata.deserialization.varargElementType
import org.jetbrains.kotlin.metadata.jvm.JvmProtoBuf
import org.jetbrains.kotlin.metadata.jvm.deserialization.JvmProtoBufUtil
import org.jetbrains.kotlin.metadata.jvm.deserialization.ModuleMapping
import org.jetbrains.kotlin.name.FqName
import org.jetbrains.kotlin.name.FqNameUnsafe
import org.jetbrains.kotlin.serialization.deserialization.builtins.BuiltInSerializerProtocol
import org.jetbrains.org.objectweb.asm.Opcodes

class AliasSymbol(val id: String, val params: List<TypeParam>, expand: () -> Type) {
    var visibility = Visibility.PUBLIC
    var file: SourceFile? = null
    var node = -1

    /** The class that declares the alias. */
    var owner: ClassSymbol? = null
    var needs: () -> List<String> = { emptyList() }
    val optIn: List<String> by lazy(LazyThreadSafetyMode.PUBLICATION) { needs() }
    var marks: () -> List<String> = { emptyList() }
    val scopeMarkers: List<String> by lazy(LazyThreadSafetyMode.PUBLICATION) { marks() }
    var notes: List<Note> = emptyList()

    /** Whether the source has annotations for it, which do not all have to reach the class file. */
    var annotated = false
    private var expanding = false
    val target: Type by lazy(LazyThreadSafetyMode.PUBLICATION) {
        if (expanding && file != null) decline("recursive alias")
        expanding = true
        expand().also { expanding = false }
    }
}

/**
 * The symbols of one classpath, loaded on first use and kept for later
 * compilations. The JDK and the standard library form the [parent] of every
 * other library, so that their symbols are the same objects everywhere. With
 * [composes] it refuses to hand out what the Compose plugin makes composable.
 */
open class Library(val path: ClassPath, private val parent: Library? = null, private val newest: Int = Int.MAX_VALUE, val progressive: Boolean = false, val strictJsr305: Boolean = false, val composes: Boolean = false) {
    private val classes = ConcurrentHashMap<String, Any>()
    private val packages = ConcurrentHashMap<String, PackageScope>()
    private val parts = path.parts()
    private val builtins = HashMap<String, ProtoSource>()
    /** Annotation classes that platforms without one do without. They have no class file here. */
    private val optional = HashMap<String, Pair<NameResolver, ProtoBuf.Class>>()
    private val optionalPackages = HashSet<String>()
    private val builtinClasses = HashMap<String, Pair<ProtoSource, ProtoBuf.Class>>()

    init {
        for (mapping in path.mappings) {
            val names = mapping.moduleData.nameResolver
            for (c in mapping.moduleData.optionalAnnotations) names.getQualifiedClassName(c.fqName).let { optional[it] = names to c; optionalPackages.add(it.substringBeforeLast('/', "")) }
        }
        for (bytes in path.builtins()) {
            val input = ByteArrayInputStream(bytes)
            java.io.DataInputStream(input).let { data -> repeat(data.readInt()) { data.readInt() } }
            val proto = ProtoBuf.PackageFragment.parseFrom(input, BuiltInSerializerProtocol.extensionRegistry)
            val names = NameResolverImpl(proto.strings, proto.qualifiedNames)
            val source = ProtoSource(this, names, TypeTable(proto.`package`.typeTable), null, "", Origin.BUILTIN)
            for (c in proto.class_List) builtinClasses[names.getQualifiedClassName(c.fqName)] = source to c
            val first = proto.class_List.firstOrNull() ?: continue
            val pack = names.getQualifiedClassName(first.fqName).substringBeforeLast('/')
            // The compiler of Kotlin is a library that brings the builtins once more.
            if (parent != null && pack in parent.builtins) continue
            builtins[pack] = source.also { it.proto = proto.`package` }
        }
    }

    /** K2 does not copy code that is newer than the class files it writes. */
    fun inlines(file: ClassFile): Boolean = file.version <= newest

    /** The library without the sources of a module, whose classes stay the same. */
    open val base: Library get() = this

    open fun hasPackage(name: String): Boolean = path.hasPackage(name) || name in parts || name in optionalPackages || name in builtins || parent != null && parent.hasPackage(name)

    /** A class of the language itself, which hides one of the same name from a star import. */
    fun builtin(name: String): ClassSymbol? =
        if (parent != null) parent.builtin(name) else builtinNames[name]?.let { classOrNull(it) }

    private val builtinNames: Map<String, String> by lazy {
        val names = HashMap<String, String>()
        for (id in builtinClasses.keys) if (id.substringBeforeLast('/') in builtinPackages) {
            val name = id.substringAfterLast('/')
            names.merge(name, id) { a, b -> if (builtinPackages.indexOf(a.substringBeforeLast('/')) < builtinPackages.indexOf(b.substringBeforeLast('/'))) a else b }
        }
        names
    }

    fun packageScope(name: String): PackageScope = packages.getOrPut(name) { PackageScope(name) }

    private val copies = java.util.concurrent.ConcurrentHashMap<String, Copied>()

    /** The class [name] of an expression in an inline function. */
    internal fun copied(name: String): Copied? = copies[name] ?: path.copy("$name.class")?.let { bytes -> Copied(name, bytes).also { copies[name] = it } }

    private val classFiles = ConcurrentHashMap<String, Any>()

    /** What [InlineCode] and [Hierarchy] have found out about classes of the library. */
    internal val inlineCode = ConcurrentHashMap<String, Any>()
    internal val hierarchyNodes = ConcurrentHashMap<String, Any>()

    open fun classFile(name: String): ClassInfo? = classFiles.getOrPut(name) { path.read("$name.class")?.let { ClassFile(it) } ?: Unit } as? ClassInfo
    private val present = ConcurrentHashMap<String, Boolean>()

    /** Whether there is a class file of this JVM name. */
    open fun hasClass(name: String): Boolean = present.getOrPut(name) { path.has("$name.class") }

    /** Whether something read so far names this class of the library or one inside it. */
    fun uses(id: String): Boolean = markers.containsKey(id) || classes.any { (name, found) -> found is ClassSymbol && (name == id || name.startsWith("$id.")) }

    open fun classOrNull(id: String): ClassSymbol? = when (val known = classes[id]) {
        // Two threads can load a class at once. Only one of the symbols may survive.
        null -> (parent?.classOrNull(id) ?: load(id) ?: Missing).let { classes.putIfAbsent(id, it) ?: it } as? ClassSymbol
        is ClassSymbol -> known
        else -> null
    }

    private object Missing

    private val builtinPackages = listOf("kotlin", "kotlin/collections", "kotlin/annotation", "kotlin/ranges")

    private fun load(id: String): ClassSymbol? {
        functionClass(id)?.let { return it }
        // A builtin class that has a class file of its own says there what the JVM calls its members.
        if (parent == null) compiled(id)?.let { return it }
        builtinClasses[id]?.let { (pack, proto) ->
            // Each class numbers its types in a table of its own.
            return KotlinClass(id, ProtoSource(this, pack.names, TypeTable(proto.typeTable), null, "", Origin.BUILTIN), proto, this)
        }
        val binary = id.replace('.', '$')
        val pack = binary.substringBeforeLast('/', "")
        optional[id]?.let { (names, proto) ->
            if (!hasClass(binary)) return KotlinClass(id, ProtoSource(this, names, TypeTable(proto.typeTable), null, "", Origin.KOTLIN), proto, this, optional = true)
        }
        if (!path.hasPackage(pack)) return null
        val file = ClassFile(path.read("$binary.class") ?: return null)
        if (file.metadata != null) return compiled(id)
        if (file.name != binary || file.access and Opcodes.ACC_SYNTHETIC != 0) return null
        if ('.' !in id && '$' in id && file.outerName != null) return null
        if (file.outerName != null && id.substringBeforeLast('.').replace('.', '$') != file.outerName) return null
        return JavaClass(id, file, this)
    }

    /** A Kotlin class read from its own class file. */
    private fun compiled(id: String): KotlinClass? {
        val binary = id.replace('.', '$')
        if (!path.hasPackage(binary.substringBeforeLast('/', ""))) return null
        val file = ClassFile(path.read("$binary.class") ?: return null)
        val metadata = file.metadata ?: return null
        if (metadata.values["k"] != 1 || file.isLocal && file.outerName == null) return null
        val (names, proto) = JvmProtoBufUtil.readClassDataFrom(strings(metadata, "d1"), strings(metadata, "d2"))
        if (names.getQualifiedClassName(proto.fqName) != id) return null
        return KotlinClass(id, ProtoSource(this, names, TypeTable(proto.typeTable), file, file.name, Origin.KOTLIN), proto, this)
    }

    /** Whether [id] is a function type with more parameters than the compiler supports. */
    fun isLargeFunction(id: String): Boolean {
        val (prefix, _) = functionFamily(id) ?: return false
        return id.removePrefix(prefix).toIntOrNull()?.let { it > MOST_INPUTS } == true
    }

    private fun functionFamily(id: String): Pair<String, Int>? {
        if (composes && id.startsWith(COMPOSABLE_FUNCTION)) return COMPOSABLE_FUNCTION to 4
        if (!id.startsWith("kotlin/")) return null
        return when {
            id.startsWith("kotlin/Function") -> "kotlin/Function" to 0
            id.startsWith("kotlin/reflect/KFunction") -> "kotlin/reflect/KFunction" to 1
            id.startsWith("kotlin/coroutines/SuspendFunction") -> "kotlin/coroutines/SuspendFunction" to 2
            id.startsWith("kotlin/reflect/KSuspendFunction") -> "kotlin/reflect/KSuspendFunction" to 3
            else -> null
        }
    }

    fun composableFunction(arity: Int): ClassSymbol = classOrNull(COMPOSABLE_FUNCTION + arity) ?: decline("large function type")

    private fun functionClass(id: String): ClassSymbol? {
        val (prefix, kind) = functionFamily(id) ?: return null
        val arity = id.removePrefix(prefix).toIntOrNull() ?: return null
        if (isLargeFunction(id)) decline("large function type")
        return FunctionClass(id, arity, kind, this)
    }

    /** The class a Java or JVM name denotes, as Kotlin sees it. */
    open fun classByJavaName(internal: String): ClassSymbol? {
        val mapped = JavaToKotlinClassMap.mapJavaToKotlin(FqName(internal.replace('/', '.').replace('$', '.')))
        if (mapped != null) return classOrNull(idOf(mapped))
        return classOrNull(sourceId(internal))
    }

    private val sourceIds = ConcurrentHashMap<String, String>()

    /** Dollar signs separate nested classes only when the outer class exists. */
    private fun sourceId(internal: String): String {
        if ('$' !in internal) return internal
        return sourceIds.getOrPut(internal) {
            val file = path.read("$internal.class")?.let { ClassFile(it) }
            val outer = file?.outerName
            if (outer == null) internal else sourceId(outer) + "." + internal.removePrefix("$outer$")
        }
    }

    private val markers = ConcurrentHashMap<String, String>()
    internal val rules = ConcurrentHashMap<String, AnnotationRules>()

    /** Whether the annotation class is an opt-in requirement whose violation is an error. */
    fun isOptInMarker(desc: String): Boolean = markerLevel(desc.substring(1, desc.length - 1)) == "ERROR"

    /** Whether an annotation is one of those that keep the receivers of nested scopes apart. */
    open fun isScopeMarker(desc: String): Boolean = desc !in common && scopeMarkers.getOrPut(desc) {
        classFile(desc.substring(1, desc.length - 1))?.annotations?.any { it.desc == "Lkotlin/DslMarker;" } == true
    }
    private val scopeMarkers = java.util.concurrent.ConcurrentHashMap<String, Boolean>()
    private val common = setOf("Lkotlin/Metadata;", "Lkotlin/SinceKotlin;", "Lkotlin/ExtensionFunctionType;")

    /** The level of an opt-in requirement, null for any other annotation class. */
    open fun markerLevel(name: String): String? = markers.getOrPut(name) {
        val file = if (name.startsWith("org/jetbrains/annotations/")) null else classFile(name)
        val marker = file?.annotations?.find { it.desc == "Lkotlin/RequiresOptIn;" }
        if (marker == null) "" else marker.values["level"] as String? ?: "ERROR"
    }.ifEmpty { null }

    /** The markers that a subclass of the class with these annotations needs. */
    internal fun subclassMarkers(annotations: List<AnnotationData>): List<String> {
        val markers = annotations.find { it.name == SUBCLASS_OPT_IN }?.values?.get("markerClass") as List<*>?
        return markers.orEmpty().map { it.toString() }.filter { isOptInMarker(it) }.map { it.removeSurrounding("L", ";") }
    }

    private val typeMarks = ConcurrentHashMap<String, Boolean>()

    /** Whether an annotation can stand on a type. */
    open fun marksTypes(name: String): Boolean = typeMarks.getOrPut(name) {
        val notes = classFile(name)?.annotations.orEmpty()
        notes.any { it.desc == "Ljava/lang/annotation/Target;" && "TYPE_USE" in it.values["value"] as List<*> || it.desc == "Lkotlin/annotation/Target;" && "TYPE" in it.values["allowedTargets"] as List<*> }
    }

    private val packageNotes = ConcurrentHashMap<String, List<AnnotationData>>()

    /** The annotations of a Java package. */
    open fun packageAnnotations(name: String): List<AnnotationData> = packageNotes.getOrPut(name) {
        if (name.isEmpty() || name.startsWith("java/")) emptyList() else classFile("$name/package-info")?.annotations.orEmpty()
    }

    private val migrating = ConcurrentHashMap<String, Boolean>()
    private val qualifiers = ConcurrentHashMap<String, Boolean>()

    /** Whether an annotation is made of those of JSR 305: it gives one of them another name, or is about all types in a declaration. */
    private fun isQualifier(name: String): Boolean = qualifiers.getOrPut(name) {
        classFile(name)?.annotations.orEmpty().any { it.desc == "Ljavax/annotation/meta/TypeQualifierNickname;" || it.desc == "Ljavax/annotation/meta/TypeQualifierDefault;" }
    }

    /** Refuses annotations that would decide what is null when those of JSR 305 are strict. */
    fun checkQualifiers(annotations: List<AnnotationData>) {
        if (strictJsr305 && annotations.any { isQualifier(it.name) }) decline("strict annotation of JSR 305")
    }

    /** Whether an annotation says that no type in a declaration admits null, or false if it takes that back. Null for any other annotation. */
    open fun marksDefaults(name: String): Boolean? = when {
        name.startsWith("java/") || name.startsWith("org/jetbrains/") -> null
        name.startsWith("org/jspecify/") -> if (name.endsWith("/NullMarked")) true else false.takeIf { name.endsWith("/NullUnmarked") }
        // A project can turn the warnings of its own annotations into errors.
        migrating.getOrPut(name) { classFile(name)?.annotations.orEmpty().any { it.desc == "Lkotlin/annotations/jvm/UnderMigration;" } } -> decline("nullness of a whole Java class")
        else -> null
    }

    internal fun idOf(id: org.jetbrains.kotlin.name.ClassId): String =
        id.packageFqName.asString().replace('.', '/') + "/" + id.relativeClassName.asString()

    /** The callables and aliases of one package, over all the files that contribute to it. */
    inner class PackageScope(val name: String) {
        init { path.inquiries?.aboutPackage(name) }
        private val above = parent?.packageScope(name)
        private val names: Set<String> by lazy(LazyThreadSafetyMode.PUBLICATION) { above?.names.orEmpty() + parts[name].orEmpty().map { it.first } }
        private val sources: List<ProtoSource> by lazy(LazyThreadSafetyMode.PUBLICATION) {
            // Several libraries can have the same file. The first one on the class path is the one that runs.
            val list = parts[name].orEmpty().distinctBy { it.first }.filter { (part) -> above == null || part !in above.names }.mapNotNull { (part, facade) ->
                val file = ClassFile(path.read("$part.class") ?: return@mapNotNull null)
                val metadata = file.metadata ?: return@mapNotNull null
                val (names, proto) = JvmProtoBufUtil.readPackageDataFrom(strings(metadata, "d1"), strings(metadata, "d2"))
                ProtoSource(this@Library, names, TypeTable(proto.typeTable), file, facade, Origin.KOTLIN).also { it.proto = proto }
            }
            list + listOfNotNull(builtins[name])
        }
        private val functionIndex: Map<String, List<Pair<ProtoSource, ProtoBuf.Function>>> by lazy(LazyThreadSafetyMode.PUBLICATION) {
            val index = HashMap<String, MutableList<Pair<ProtoSource, ProtoBuf.Function>>>()
            for (s in sources) for (f in s.proto!!.functionList) {
                val list = index.getOrPut(s.names.getString(f.name)) { ArrayList(2) }
                // The library compiles some functions that the builtins declare as well.
                if (s.origin == Origin.BUILTIN && list.any { (t, g) -> t.origin != Origin.BUILTIN && g.valueParameterCount == f.valueParameterCount && g.hasReceiverType() == f.hasReceiverType() }) continue
                list.add(s to f)
            }
            index
        }
        private val propertyIndex: Map<String, List<Pair<ProtoSource, ProtoBuf.Property>>> by lazy(LazyThreadSafetyMode.PUBLICATION) {
            val index = HashMap<String, MutableList<Pair<ProtoSource, ProtoBuf.Property>>>()
            for (s in sources) for (p in s.proto!!.propertyList) index.getOrPut(s.names.getString(p.name)) { ArrayList(2) }.add(s to p)
            index
        }
        private val aliases: Map<String, AliasSymbol> by lazy(LazyThreadSafetyMode.PUBLICATION) {
            val index = HashMap<String, AliasSymbol>()
            for (s in sources) for (a in s.proto!!.typeAliasList) {
                val alias = s.names.getString(a.name)
                val scope = s.scope(a.typeParameterList, null)
                index[alias] = AliasSymbol("$name/$alias", scope.own) { s.aliased(a.expandedType(s.table), scope) }.also { it.needs = { s.optIn(a) }; it.marks = { s.scopeMarkers(a) }; it.visibility = s.visibility(a.flags) }
            }
            index
        }
        private val functions = ConcurrentHashMap<String, List<FunctionSymbol>>()
        private val properties = ConcurrentHashMap<String, List<PropertySymbol>>()

        fun functions(name: String): List<FunctionSymbol> {
            val found = functionIndex[name] ?: return above?.functions(name).orEmpty()
            return functions.getOrPut(name) { above?.functions(name).orEmpty() + found.map { (s, f) -> s.function(f, null).also { it.pack = this.name } } }
        }

        fun properties(name: String): List<PropertySymbol> {
            val found = propertyIndex[name] ?: return above?.properties(name).orEmpty()
            return properties.getOrPut(name) { above?.properties(name).orEmpty() + found.map { (s, p) -> s.property(p, null).also { it.pack = this.name } } }
        }

        fun alias(name: String): AliasSymbol? = above?.alias(name) ?: aliases[name]
    }
}

internal fun strings(data: AnnotationData, key: String): Array<String> {
    val values = data.values[key] as? List<*> ?: return emptyArray()
    return Array(values.size) { values[it] as String }
}
