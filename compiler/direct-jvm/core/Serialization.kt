package org.jetbrains.kotlin.direct

import java.util.concurrent.ConcurrentHashMap
import org.jetbrains.org.objectweb.asm.Opcodes
import org.jetbrains.org.objectweb.asm.Type as AsmType

internal const val SERIALIZATION = "kotlinx/serialization/"
internal const val KSERIALIZER = "kotlinx/serialization/KSerializer"
internal const val SERIAL_INTERNAL = "kotlinx/serialization/internal/"

/** The name of the class that the plugin adds to a serializable class, and what the code of its companion is marked with. */
internal const val GENERATED = "\$serializer"
internal const val SERIALIZER = "serial:serializer"

/** What the serialization library calls the annotation at [n], as far as the imports of the file tell. Null for one from elsewhere. */
internal fun SourceFile.serialName(n: Int): String? {
    val text = ast.raw(ast.child(ast.child(ast.child(n, CONSTRUCTOR_CALLEE), TYPE_REFERENCE), USER_TYPE)).filterNot(Char::isWhitespace)
    if ('.' in text) return text.removePrefix("kotlinx.serialization.").takeIf { it != text && '.' !in it }
    val named = imports.find { !it.star && it.name == text }
    if (named != null) return named.path.removePrefix(SERIALIZATION).takeIf { it != named.path && '/' !in it }
    return text.takeIf { pack + "/" == SERIALIZATION || imports.any { it.star && it.path + "/" == SERIALIZATION } }
}

/** A serializer is a class or an object, or what the plugin makes for the class [symbol]. */
internal data class Serializer(val symbol: ClassSymbol, val generated: Boolean = false)

/** A property that a serializer reads and writes. [type] is in terms of the type parameters of the class that is serialized. */
internal class SerialProperty(val symbol: PropertySymbol, val type: Type, val name: String, val optional: Boolean)

/** How a class is serialized: first what [above] says, the superclass with a serializer of its own. */
internal class SerialClass(val above: ClassType?, val inherited: Int, val properties: List<SerialProperty>) {
    val masks: Int get() = properties.size / 32 + 1

    /** The bits of the properties that have to be there. */
    fun required(slot: Int): Int = properties.withIndex().fold(0) { all, (i, p) -> if (i / 32 == slot && !p.optional) all or (1 shl i % 32) else all }
}

/** What the serialization plugin of K2 would find out about the classes of a module. */
internal class Serialization(val module: Module) {
    private val library = module.library
    private val shapes = ConcurrentHashMap<SourceClass, SerialClass>()
    private val fileLists = ConcurrentHashMap<SourceFile, FileList>()

    /** The serializers that a file names for all types in it, and the types it leaves to the context. */
    private class FileList(val serializers: Map<Pair<ClassSymbol, Boolean>, ClassSymbol>, val contextual: Set<ClassSymbol>)

    val kClass: Type = library.classOrNull("kotlin/reflect/KClass")!!.plain(false)

    fun runtime(name: String): ClassSymbol? = library.classOrNull(SERIALIZATION + name) ?: library.classOrNull(SERIAL_INTERNAL + name)
    fun needed(name: String): ClassSymbol = runtime(name) ?: decline("serialization library without $name")

    fun hasMethod(owner: String, name: String, desc: String): Boolean = library.classFile(owner)?.methods?.any { it.name == name && it.desc == desc } == true

    /** Refuses a serialization library that lacks a method which the code calls. */
    fun checkMethod(owner: String, name: String, desc: String) {
        if (!hasMethod(owner, name, desc) && !owner.endsWith("$" + GENERATED)) decline("serialization library without $name of $owner")
    }

    /** Whether the library was compiled without bodies in its interfaces. */
    fun isAbstract(type: String, name: String): Boolean = library.classFile(needed(type).jvmName)?.methods?.find { it.name == name }?.let { it.access and Opcodes.ACC_ABSTRACT != 0 } ?: decline("serialization library without $name")

    private val constructors = ConcurrentHashMap<SourceClass, FunctionSymbol>()

    /** The constructor that a serializer calls: the bits of what it read, the properties and a last parameter that tells it from others. */
    fun constructor(c: SourceClass): FunctionSymbol = constructors.getOrPut(c) {
        val shape = of(c)
        FunctionSymbol("<init>").also { f ->
            f.owner = c
            f.file = c.file
            f.isConstructor = true
            f.jvmOwner = c.jvmName
            f.result = c.self
            f.visibility = if (c.modality == Modality.FINAL) Visibility.INTERNAL else Visibility.PUBLIC
            f.intrinsic = "serial:constructor"
            f.params = List(shape.masks) { Param("seen$it", Builtins.int) } +
                shape.properties.map { p -> Param(p.symbol.name, if (p.type is ClassType && p.type.symbol.id in primitives) p.type else p.type.with(true)) } +
                Param("serializationConstructorMarker", needed("SerializationConstructorMarker").plain(true))
        }
    }

    // ---- annotations ----

    fun note(notes: List<Note>, name: String): Note? = notes.find { it.id.length == SERIALIZATION.length + name.length && it.id.startsWith(SERIALIZATION) && it.id.endsWith(name) }

    private fun data(c: ClassSymbol, name: String): AnnotationData? =
        if (c is SourceClass || c.origin == Origin.BUILTIN) null else library.classFile(c.jvmName)?.annotations?.find { it.desc == "L$SERIALIZATION$name;" }

    fun has(c: ClassSymbol, name: String): Boolean = if (c is SourceClass) note(c.notes, name) != null else data(c, name) != null

    private fun with(n: Note): ClassSymbol? = (n.args.find { it.first == "with" }?.second as ClassValue?)?.type?.symbol

    /** The serializer that the annotation of the class names. */
    fun with(c: ClassSymbol): ClassSymbol? =
        if (c is SourceClass) note(c.notes, "Serializable")?.let(::with)
        else (data(c, "Serializable")?.values?.get("with") as AsmType?)?.let { library.classByJavaName(it.internalName) ?: decline("missing serializer") }

    fun serializable(c: ClassSymbol): Boolean = has(c, "Serializable")
    private fun plainly(c: ClassSymbol): Boolean = serializable(c) && with(c) == null

    /** Whether the plugin makes the code that writes and reads the class. */
    fun isInternal(c: ClassSymbol): Boolean = c.kind == ClassKind.CLASS && plainly(c)
    fun hasGenerated(c: ClassSymbol): Boolean = isInternal(c) && (c.modality == Modality.FINAL || c.modality == Modality.OPEN)
    fun isOpenKind(c: ClassSymbol): Boolean = isInternal(c) && (c.modality == Modality.ABSTRACT || c.modality == Modality.SEALED)
    private fun isSealedInterface(c: ClassSymbol) = c.kind == ClassKind.INTERFACE && c.modality == Modality.SEALED && serializable(c)

    /** Whether the companion object, or the object itself, hands out the serializer. */
    fun offers(c: ClassSymbol): Boolean = serializable(c) && when (c.kind) {
        ClassKind.OBJECT, ClassKind.ENUM, ClassKind.CLASS -> true
        ClassKind.INTERFACE -> c.modality == Modality.SEALED || with(c) != null
        else -> false
    }

    private val kinds = ConcurrentHashMap<ClassSymbol, Boolean>()

    /** Whether the descriptor of a serializer keeps an annotation of this class. */
    fun isInfo(c: ClassSymbol): Boolean = kinds.getOrPut(c) { has(c, "SerialInfo") || has(c, "InheritableSerialInfo") || has(c, "MetaSerializable") }

    /** Whether the annotations matter to the serializer of an enum. */
    fun isSaying(notes: List<Note>): Boolean = note(notes, "SerialName") != null || infos(notes).isNotEmpty()

    /** Refuses a compiled enum that says something to its serializer. */
    fun checkPlain(c: ClassSymbol) {
        val file = if (c.origin == Origin.BUILTIN) return else library.classFile(c.jvmName) ?: return
        for (a in file.annotations + file.fields.flatMap { it.annotations }) {
            if (a.name.startsWith("java/") || a.name.startsWith("kotlin/") || a.name.startsWith("org/jetbrains/annotations/")) continue
            if (a.name == SERIALIZATION + "SerialName" || library.classByJavaName(a.name)?.let(::isInfo) != false) decline("serial information of a compiled enum")
        }
    }

    fun infos(notes: List<Note>): List<Note> = notes.filter { isInfo(it.symbol ?: return@filter false) }

    /** The annotations of a class for its descriptor, with those that it has from the classes above. */
    fun infos(c: ClassSymbol): List<Note> {
        if (!c.isInterface && !serializable(c)) return emptyList()
        val all = LinkedHashMap<String, MutableList<Note>>()
        if (c !is SourceClass) {
            if (c.ancestry.keys.any { k -> k !is SourceClass && k.origin != Origin.BUILTIN && library.classFile(k.jvmName)?.annotations.orEmpty().any { a -> library.classByJavaName(a.name)?.let(::isInfo) == true } })
                decline("serial information of a compiled class")
        } else for (n in c.notes) all.getOrPut(n.id) { ArrayList(1) }.add(n)
        for (k in c.ancestry.keys) {
            if (k === c || k.id == "kotlin/Any") continue
            if (k is SourceClass) { for (n in k.notes) if (n.symbol?.let { has(it, "InheritableSerialInfo") } == true && n.id !in all) all[n.id] = arrayListOf(n) }
            else if (k.origin != Origin.BUILTIN && library.classFile(k.jvmName)?.annotations.orEmpty().any { a -> a.name.let { it.startsWith("java/") || it.startsWith("kotlin/") } == false && library.classByJavaName(a.name)?.let { has(it, "InheritableSerialInfo") } == true })
                decline("serial information of a compiled class")
        }
        return infos(all.values.flatten())
    }

    fun serialName(notes: List<Note>): String? = note(notes, "SerialName")?.args?.single()?.second as String?
    fun serialName(c: ClassSymbol): String = (if (c is SourceClass) serialName(c.notes) else data(c, "SerialName")?.values?.values?.single() as String?) ?: c.id.removePrefix("/").replace('/', '.')

    /** The annotations of a type. One that an alias stands for has them as well. */
    private fun notes(t: Type): List<Note> = t.notes.mapNotNull { it.note }

    private fun noted(t: Type): Boolean = t.notes.isNotEmpty() || t is ClassType && t.args.any { noted(it.type) }

    // ---- which serializer ----

    private fun list(file: SourceFile): FileList = fileLists.getOrPut(file) {
        fun classes(name: String) = file.serialNotes.filter { it.id == SERIALIZATION + name }.flatMap { n -> n.args.flatMap { it.second as List<*> } }.map { (it as ClassValue).type.symbol }
        val named = LinkedHashMap<Pair<ClassSymbol, Boolean>, ClassSymbol>()
        for (c in classes("UseSerializers")) {
            val of = c.ancestry[needed("KSerializer")]?.args?.single()?.type as? ClassType ?: decline("serializer of no class")
            named[of.symbol to of.nullable] = c
        }
        FileList(named, (classes("ContextualSerialization") + classes("UseContextualSerialization")).toSet())
    }

    private fun special(notes: List<Note>): ClassSymbol? = when {
        note(notes, "ContextualSerialization") != null || note(notes, "Contextual") != null -> needed("ContextualSerializer")
        note(notes, "Polymorphic") != null -> needed("PolymorphicSerializer")
        else -> null
    }

    private fun named(notes: List<Note>): ClassSymbol? = note(notes, "Serializable")?.let(::with)

    /** What writes a value of a property: the end of the name of the method, and the serializer if it takes one. */
    class Element(val method: String, val serializer: Serializer?, val byParameter: Boolean = false)

    fun element(p: SerialProperty, file: SourceFile): Element {
        val t = p.type
        fun by(c: ClassSymbol) = Element(if (admitsNull(t)) "Nullable" else "", Serializer(c))
        val own = p.symbol.notes
        (named(own) ?: special(own) ?: ofFile(t, file) ?: overridden(t))?.let { return by(it) }
        if (t is ParamType) return Element(if (t.nullable) "Nullable" else "", null, byParameter = true)
        if (t !is ClassType) decline("type of a serialized property")
        if (!t.nullable) {
            primitives[t.symbol.id]?.let { return Element(t.symbol.name, null) }
            if (t.symbol.id == "kotlin/String") return Element("String", null)
        }
        return find(t, file).let { Element(if (t.nullable) "Nullable" else "", it) }
    }

    private fun ofFile(t: Type, file: SourceFile): ClassSymbol? {
        val c = (t as? ClassType)?.symbol ?: return null
        val list = list(file)
        list.serializers[c to t.nullable]?.let { return it }
        if (c in list.contextual) return needed("ContextualSerializer")
        if (has(c, "Polymorphic")) return needed("PolymorphicSerializer")
        return if (t.nullable) ofFile(t.with(false), file) else null
    }

    private fun overridden(t: Type): ClassSymbol? = named(notes(t)) ?: (t as? ClassType)?.symbol?.let(::with)

    /** The serializer for a type that is no type parameter. */
    fun find(t: Type, file: SourceFile): Serializer = findOrNull(t, file) ?: decline("type without a serializer")

    fun findOrNull(t: Type, file: SourceFile): Serializer? {
        if (t is ParamType) return null
        if (t !is ClassType) decline("type of a serialized property")
        val notes = notes(t)
        named(notes)?.let { return Serializer(it) }
        val list = list(file)
        list.serializers[t.symbol to t.nullable]?.let { return Serializer(it) }
        if (t.nullable) return findOrNull(t.with(false), file)
        if (t.symbol in list.contextual) return Serializer(needed("ContextualSerializer"))
        return special(notes)?.let { Serializer(it) } ?: findDirectly(t)
    }

    fun findDirectly(t: Type): Serializer? {
        overridden(t)?.let { return Serializer(it) }
        val c = (t as? ClassType)?.symbol ?: return null
        if (c.kind == ClassKind.ANNOTATION) return null
        if (c.id == "kotlin/Array") return Serializer(needed("ReferenceArraySerializer"))
        if (c.isObject && plainly(c)) return Serializer(needed("ObjectSerializer"))
        standard(c)?.let { return Serializer(it) }
        if (c.kind == ClassKind.ENUM) {
            if (c !is SourceClass && library.classFile(c.jvmName + "$" + GENERATED) != null) decline("serializer of an old enum")
            return Serializer(needed("EnumSerializer"))
        }
        if (c.isInterface && !isSealedInterface(c)) return Serializer(needed("PolymorphicSerializer"))
        return ofClass(c)
    }

    /** The serializer that the class itself has. */
    fun ofClass(c: ClassSymbol): Serializer? {
        with(c)?.let { return Serializer(it) }
        val companion = c.companion
        if (companion != null && has(companion, "Serializer")) decline("companion object as a serializer")
        if (c.isObject && plainly(c)) return null
        if (c.isInterface || isInternal(c) && c.modality == Modality.ABSTRACT)
            return Serializer(needed(if (c.modality == Modality.SEALED) "SealedClassSerializer" else "PolymorphicSerializer"))
        if (isInternal(c) && c.modality == Modality.SEALED) return Serializer(needed("SealedClassSerializer"))
        if (!hasGenerated(c)) return null
        if (c !is SourceClass && library.classFile(c.jvmName + "$" + GENERATED) == null) decline("compiled class without its serializer")
        return Serializer(c, generated = true)
    }

    fun standard(c: ClassSymbol): ClassSymbol? {
        val name = if (c.pack.startsWith("kotlin/") || c.pack == "kotlin") c.id.removePrefix("kotlin/") else c.id.takeIf { c.pack == "java/util" } ?: return null
        return library.classOrNull(SERIAL_INTERNAL + (serializers[name] ?: return null) + "Serializer")
    }

    // ---- what is serialized ----

    fun of(c: SourceClass): SerialClass {
        shapes[c]?.let { return it }
        if (!isInternal(c)) decline("class without a generated serializer")
        val above = c.supertypes.first { !it.symbol.isInterface }.takeIf { isInternal(it.symbol) }
        val list = ArrayList<SerialProperty>()
        if (above != null) {
            val of = above.symbol as? SourceClass ?: decline("compiled superclass with a serializer")
            val subst = substOf(above)
            for (p in of(of).properties) {
                // K2 takes the type of an inherited property from the member of the subclass, which has none for these.
                if (p.symbol.type.holds and PARAMETERS != 0 && c.allProperties(p.symbol.name).none { it.symbol === p.symbol }) decline("generic property out of sight of a subclass")
                list.add(SerialProperty(p.symbol, subst(p.type), p.name, p.optional))
            }
        }
        val inherited = list.size
        if (c.primary == null) decline("serializable class without a primary constructor")
        if (c.primary!!.params.any { p -> c.allDeclaredProperties.none { it.param === p } }) decline("serializable class with a constructor parameter that is no property")
        for (p in c.allDeclaredProperties.sortedBy { it.param == null }) {
            val left = note(p.notes, "Transient") != null
            val given = p.file!!.ast.has(p.node, EQ)
            if (left && p.hasField && !p.delegated && !given && !p.isLateinit) decline("transient property without a value")
            if (left || !p.hasField || p.delegated) continue
            if (p.explicitField) decline("serialized property with a field of its own type")
            val type = p.type
            if (type !is ClassType && type !is ParamType) decline("type of a serialized property")
            if (noted(type) && p.param == null && p.file!!.ast.child(p.node, TYPE_REFERENCE) < 0) decline("inferred type with annotations")
            list.add(SerialProperty(p, type, serialName(p.notes) ?: p.name, given && note(p.notes, "Required") == null))
        }
        if (list.distinctBy { it.name }.size != list.size) decline("serial name used twice")
        return SerialClass(above, inherited, list).also { shapes[c] = it }
    }

    /** The classes below a sealed one that are not sealed themselves, with their serializers. */
    fun below(c: ClassSymbol, file: SourceFile): List<Pair<ClassSymbol, Serializer>> {
        fun leaves(k: ClassSymbol): List<ClassSymbol> = (k.sealedInheritors ?: decline("sealed class without its subclasses")).flatMap { if (it.modality == Modality.SEALED) leaves(it) else listOf(it) }
        return leaves(c).distinct().mapNotNull { k -> findOrNull(k.self, file)?.let { k to it } }
    }

    // ---- what K2 refuses ----

    /** Refuses what the checkers of the plugin refuse. */
    fun check(c: SourceClass) {
        for (n in c.notes) if (n.symbol?.let { has(it, "MetaSerializable") } == true) decline("annotation that makes a class serializable")
        if (c.kind == ClassKind.ANNOTATION && isInfo(c)) decline("annotation for serial descriptors")
        for (name in listOf("Serializer", "KeepGeneratedSerializer")) if (has(c, name)) decline("annotation $name")
        if (c.kind == ClassKind.ENUM && c.entries.distinctBy { serialName(it.notes) ?: it.name }.size != c.entries.size) decline("serial name used twice")
        if (c.serializable != serializable(c)) decline("annotation by another name")
        if (!c.serializable) return
        if (c.isLocal || c.inner || c.nameless || c.isExpect || c.isActual) decline("serializable class that is local or inner")
        val companion = c.companion
        if (companion != null && serializable(companion)) decline("serializable companion object")
        val target = if (c.isObject) c else companion
        if (offers(c)) {
            if (target == null || target.functions("serializer").none { (it.intrinsic) == SERIALIZER }) decline("serializable class without its companion")
            if (target.functions("serializer").any { it.intrinsic == null && it.inputs.size == c.params.size }) decline("function in the place of a generated one")
        } else if (c.serializable && with(c) == null) decline("annotation for serialization without a use")
        val custom = with(c)
        if (custom != null) { checkCustom(custom, c.self); return }
        if (c.kind == ClassKind.ENUM || c.isInterface) return
        val above = c.supertypes.first { !it.symbol.isInterface }.symbol
        if (!isInternal(above) && above.constructors.none { it.inputs.isEmpty() && it.visibility != Visibility.PRIVATE }) decline("superclass without an empty constructor")
        for (k in c.supertypes) for (n in (k.symbol as? SourceClass)?.notes.orEmpty()) if (n.symbol?.let { has(it, "InheritableSerialInfo") } == true && c.notes.any { it.id == n.id }) decline("serial information given twice")
        if (c.isObject) return
        if (c.value && of(c).properties.size != 1) decline("value class without its value")
        for (p in of(c).properties.drop(of(c).inherited)) checkProperty(p, c.file)
    }

    private fun checkProperty(p: SerialProperty, file: SourceFile) {
        val by = named(p.symbol.notes) ?: special(p.symbol.notes)
        val t = p.type
        if (by != null) { checkCustom(by, t); return }
        checkType(t, file)
        if (t is ClassType && t.symbol.id == "kotlin/Array" && t.args[0].type is ParamType) decline("serialized array of a type parameter")
    }

    private fun checkType(t: Type, file: SourceFile) {
        if (t is ParamType) return if (t.definite) decline("type without a serializer") else Unit
        val s = findOrNull(t, file) ?: decline("type without a serializer")
        val custom = overridden(t)
        if (custom != null) { checkCustom(custom, t); return }
        if (s.symbol.name == "SealedClassSerializer" || s.symbol.name == "PolymorphicSerializer") {
            for (a in (t as ClassType).args) if (a.variance != Variance.STAR) checkType(a.type, file)
            return
        }
        for (a in arguments(t as ClassType)) checkType(a, file)
    }

    /** The type arguments, where a parameter without one has its bound. */
    fun arguments(t: ClassType): List<Type> = t.args.mapIndexed { i, a -> if (a.variance == Variance.STAR) bound(t.symbol.params[i]) else a.type }

    fun bound(p: TypeParam): Type = p.bounds.let { all -> all.firstOrNull { it.classType?.symbol?.isInterface == false } ?: all.firstOrNull() ?: Builtins.anyOrNull }

    private fun checkCustom(c: ClassSymbol, of: Type) {
        if (c.id == SERIALIZATION + "ContextualSerializer" || c.id == SERIALIZATION + "PolymorphicSerializer") return
        if (c is SourceClass && c.isLocal) decline("local serializer")
        if (c.isInterface || c.modality == Modality.ABSTRACT || c.modality == Modality.SEALED) decline("abstract serializer")
        val made = c.ancestry[needed("KSerializer")]?.args?.single()?.type ?: decline("serializer of no class")
        if (!of.nullable && made.nullable) decline("serializer of a type with null for one without")
        if (c.isObject) return
        val params = (c.constructors.find { it.primary } ?: c.constructors.singleOrNull() ?: decline("serializer without a primary constructor")).also { if (it.visibility == Visibility.PRIVATE || it.visibility == Visibility.PROTECTED) decline("serializer that nobody can make") }.inputs
        if (params.isEmpty()) return
        if (of !is ClassType || of.args.size != params.size) decline("parameters of a serializer")
        for (p in params) if (p !is ClassType || p.symbol.id != KSERIALIZER) decline("parameters of a serializer")
    }

    private companion object {
        val primitives = setOf("Boolean", "Byte", "Short", "Int", "Long", "Float", "Double", "Char").associateBy { "kotlin/$it" }
        val serializers: Map<String, String> = HashMap<String, String>().also { all ->
            for (n in primitives.values + listOf("Unit", "Nothing", "UInt", "ULong", "UByte", "UShort", "String", "Pair", "Triple")) all[n] = n
            for (n in listOf("Byte", "Short", "Int", "Long", "UByte", "UShort", "UInt", "ULong", "Char", "Float", "Double", "Boolean")) all[n + "Array"] = n + "Array"
            for (n in listOf("Collection", "List", "ArrayList", "MutableList")) all["collections/$n"] = "ArrayList"
            for (n in listOf("Set", "LinkedHashSet", "MutableSet")) all["collections/$n"] = "LinkedHashSet"
            for (n in listOf("Map", "LinkedHashMap", "MutableMap")) all["collections/$n"] = "LinkedHashMap"
            for ((n, s) in listOf("HashSet" to "HashSet", "HashMap" to "HashMap", "Map.Entry" to "MapEntry")) all["collections/$n"] = s
            for (n in listOf("Collection", "List", "ArrayList")) all["java/util/$n"] = "ArrayList"
            for (n in listOf("Set", "LinkedHashSet")) all["java/util/$n"] = "LinkedHashSet"
            for (n in listOf("Map", "LinkedHashMap")) all["java/util/$n"] = "LinkedHashMap"
            for ((n, s) in listOf("HashSet" to "HashSet", "HashMap" to "HashMap", "Map.Entry" to "MapEntry")) all["java/util/$n"] = s
            all["time/Duration"] = "Duration"
            all["time/Instant"] = "Instant"
            all["uuid/Uuid"] = "Uuid"
        }
    }
}
