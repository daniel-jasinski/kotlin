package org.jetbrains.kotlin.direct

import org.jetbrains.org.objectweb.asm.Opcodes
import java.util.concurrent.ConcurrentHashMap

/**
 * The Java sources of a module on top of its library. The names in them can
 * mean classes of the Kotlin sources as well. Everything in the library stays
 * the same symbol as without them.
 */
class JavaSources(private val module: Module, private val library: Library, files: List<JavaFile>) : Library(ClassPath(emptyList(), emptyList(), library.path, null), library, progressive = library.progressive, strictJsr305 = library.strictJsr305) {
    override val base: Library get() = library
    private val declarations = HashMap<String, JavaDeclaration>()
    private val ids = HashMap<String, String>()
    private val packages = HashSet<String>()
    private val annotated = HashMap<String, JavaFile>()
    private val shapes = ConcurrentHashMap<String, JavaShape>()
    private val symbols = ConcurrentHashMap<String, JavaClass>()
    private val kotlin: Map<String, SourceClass> by lazy(LazyThreadSafetyMode.PUBLICATION) { module.allClasses().associateBy { it.jvmName } }

    init {
        fun add(c: JavaDeclaration, id: String) {
            if (declarations.put(c.jvmName, c) != null) decline("redeclaration")
            ids[id] = c.jvmName
            for (n in c.nested) add(n, "$id.${n.name}")
        }
        for (file in files) {
            for (c in file.classes) add(c, c.jvmName)
            if (file.packageNotes.isNotEmpty() && annotated.put(file.pack, file) != null) decline("package with annotations in two files")
            var pack = file.pack
            while (packages.add(pack) && pack.isNotEmpty()) pack = pack.substringBeforeLast('/', "")
        }
    }

    /** Refuses a class that the Kotlin sources declare too. */
    fun check() { for (name in declarations.keys) if (name in kotlin) decline("redeclaration") }

    /** The classes that hide one of the library. */
    fun hiding(): List<String> = declarations.values.filter { it.outer == null && library.hasClass(it.jvmName) }.map { it.jvmName }

    override fun packageAnnotations(name: String): List<AnnotationData> {
        val beside = library.packageAnnotations(name)
        val file = annotated[name] ?: return beside
        if (beside.isNotEmpty()) decline("package with annotations in two files")
        val scope = JavaScope(this, file, null, emptyList())
        return file.packageNotes.mapNotNull(scope::annotation)
    }

    override fun hasPackage(name: String): Boolean = name in packages || library.hasPackage(name)
    override fun classFile(name: String): ClassInfo? = shape(name) ?: library.classFile(name)
    override fun hasClass(name: String): Boolean = name in declarations || name in kotlin || library.hasClass(name)
    fun declaration(name: String): JavaDeclaration? = declarations[name]
    fun isKotlinSource(name: String): Boolean = name in kotlin
    fun shape(name: String): JavaShape? = shapes[name] ?: declarations[name]?.let { d -> JavaShape(d, this).let { shapes.putIfAbsent(name, it) ?: it } }

    override fun classOrNull(id: String): ClassSymbol? = symbols[id] ?: when (val name = ids[id]) {
        null -> library.classOrNull(id)
        else -> JavaClass(id, shape(name)!!, this).let { symbols.putIfAbsent(id, it) ?: it }
    }

    override fun classByJavaName(internal: String): ClassSymbol? {
        val own = declarations[internal] ?: return kotlin[internal] ?: library.classByJavaName(internal)
        return classOrNull(id(own))
    }

    private fun id(d: JavaDeclaration): String = if (d.outer == null) d.jvmName else id(d.outer) + "." + d.name

    override fun markerLevel(name: String): String? = when (name) {
        in declarations -> null
        in kotlin -> module.markerLevel(kotlin[name]!!)
        else -> library.markerLevel(name)
    }

    override fun isScopeMarker(desc: String): Boolean = when (val name = desc.substring(1, desc.length - 1)) {
        in declarations -> shape(name)!!.annotations.any { it.desc == "Lkotlin/DslMarker;" }
        in kotlin -> kotlin[name]!!.let { c -> c.file.ast.let { ast -> ast.children(ast.child(c.node, MODIFIER_LIST), ANNOTATION_ENTRY).any { annotationName(ast, it) == "DslMarker" } } }
        else -> library.isScopeMarker(desc)
    }

    override fun marksTypes(name: String): Boolean = if (name !in kotlin) super.marksTypes(name) else if (saysNullness(name)) decline("Kotlin annotation in a Java source") else false

    /** The class [name] that [owner] declares or inherits. */
    fun member(owner: String, name: String): String? {
        val nested = "$owner$$name"
        declarations[owner]?.let { if (nested in declarations) return nested }
        kotlin[owner]?.let { c ->
            c.nested(name)?.let { return it.jvmName }
            return inherited(c.supertypes.map { it.symbol.jvmName }, name)
        }
        val shape = classFile(owner) ?: return null
        if (name in shape.nested) return nested
        return inherited(shape.interfaces + listOfNotNull(shape.superName), name)
    }

    private fun inherited(parents: List<String>, name: String): String? {
        val found = parents.mapNotNullTo(HashSet()) { member(it, name) }
        if (found.size > 1) decline("ambiguous Java name")
        return found.singleOrNull()
    }
}

/** The names that a place in a Java source sees. A [member] of a class sees what the class declares and inherits. */
internal class JavaScope(private val sources: JavaSources, private val file: JavaFile, private val owner: JavaDeclaration?, private val params: List<List<JavaTypeParam>>) {
    /** The JVM name of the class that [parts] name together, or null if there is none. An import can name none only for an annotation, which K2 then leaves out. */
    fun resolve(parts: List<String>, note: Boolean = false): String? {
        var at = 1
        var found = simple(parts[0], note)
        if (found == null) {
            var pack = parts[0]
            while (found == null && at < parts.size) {
                val name = "$pack/${parts[at]}"
                if (sources.hasClass(name)) found = name
                pack = name
                at++
            }
        }
        while (found != null && at < parts.size) found = sources.member(found, parts[at++])
        return found
    }

    /** The class that a type names with each class around it: from the outermost, with the number of parts up to it. */
    fun simple(name: String, note: Boolean = false): String? {
        var c = owner
        while (c != null) {
            sources.member(c.jvmName, name)?.let { return it }
            if (c.name == name) return c.jvmName
            c = c.outer
        }
        file.classes.find { it.name == name }?.let { return it.jvmName }
        for (i in file.imports) if (!i.star && i.path.substringAfterLast('/') == name) {
            val at = JavaScope(sources, noNames, null, emptyList())
            val parts = i.path.split('/')
            if (!i.static) return at.resolve(parts) ?: if (note && !sources.hasClass(if (file.pack.isEmpty()) name else file.pack + "/" + name) && !sources.hasClass("java/lang/$name")) null else decline("unresolved Java import")
            val holder = at.resolve(parts.dropLast(1)) ?: decline("unresolved Java import")
            sources.member(holder, name)?.let { return it }
        }
        val near = if (file.pack.isEmpty()) name else file.pack + "/" + name
        if (sources.hasClass(near)) return near
        if (sources.hasClass("java/lang/$name")) return "java/lang/$name"
        for (static in listOf(false, true)) {
            val found = HashSet<String>()
            for (i in file.imports) if (i.star && i.static == static) {
                if (!static && sources.hasClass("${i.path}/$name")) found.add("${i.path}/$name")
                else JavaScope(sources, noNames, null, emptyList()).resolve(i.path.split('/'))?.let { sources.member(it, name) }?.let { found.add(it) }
            }
            if (found.size > 1) decline("ambiguous Java name")
            found.firstOrNull()?.let { return it }
        }
        return null
    }

    fun param(name: String): JavaTypeParam? {
        for (list in params) list.find { it.name == name }?.let { return it }
        return null
    }

    // ---- signatures ----

    /** Writes the descriptor of the erased type. */
    fun desc(t: JavaType, sb: StringBuilder) {
        when (t) {
            is JavaPrimitive -> sb.append(t.code)
            is JavaArray -> { sb.append('['); desc(t.element, sb) }
            is JavaWildcard -> decline("Java type")
            is JavaNamed -> {
                val p = if (t.parts.size == 1) param(t.parts[0].name) else null
                if (p == null) sb.append('L').append(named(t)).append(';')
                else if (p.bounds.isEmpty()) sb.append("Ljava/lang/Object;") else desc(p.bounds[0], sb)
            }
        }
    }

    private fun named(t: JavaNamed): String {
        val parts = t.parts.map { it.name }
        // The Java compiler does not see the type parameter here, where K2 does.
        var c = owner
        var static = false
        while (c != null) {
            if (static && c.typeParams.any { it.name == parts[0] }) decline("Java type parameter out of reach")
            static = static || c.isStatic
            c = c.outer
        }
        return resolve(parts) ?: decline("unresolved Java type ${parts.joinToString(".")}")
    }

    /** Writes the type with its arguments, as a class file has it. */
    fun signature(t: JavaType, sb: StringBuilder) {
        when (t) {
            is JavaPrimitive -> sb.append(t.code)
            is JavaArray -> { sb.append('['); signature(t.element, sb) }
            is JavaWildcard -> { sb.append(t.kind); if (t.bound != null) signature(t.bound, sb) }
            is JavaNamed -> if (t.parts.size == 1 && param(t.parts[0].name) != null) sb.append('T').append(t.parts[0].name).append(';') else {
                sb.append('L')
                val name = named(t)
                val last = t.parts.last().args
                val around = if ('$' in name) around(t, name) else null
                if (around == null) sb.append(name) else sb.append(around).append('.').append(name.substringAfterLast('$'))
                if (last != null) arguments(last, sb)
                sb.append(';')
            }
        }
    }

    private fun arguments(args: List<JavaType>, sb: StringBuilder) {
        sb.append('<')
        for (a in args) signature(a, sb)
        sb.append('>')
    }

    /** The generic class around an inner class with its arguments, which can be implied. */
    private fun around(t: JavaNamed, name: String): String? {
        val c = sources.classByJavaName(name) ?: return null
        if (!c.inner) return null
        val outer = c.outer!!
        if (outer.params.isEmpty()) return null
        if (outer.inner && outer.outer!!.params.isNotEmpty()) decline("Java class in several generic classes")
        val args = t.parts.getOrNull(t.parts.size - 2)?.args
        if (args != null) return StringBuilder(outer.jvmName).also { arguments(args, it) }.toString()
        if (t.parts.size > 1 || c.params.size > outer.params.size && t.parts.last().args == null) return null
        var k = owner
        while (k != null) {
            if (k.jvmName == outer.jvmName) return outer.jvmName + k.typeParams.joinToString("", "<", ">") { "T${it.name};" }
            if (sources.classByJavaName(k.jvmName)!!.ancestry.containsKey(outer)) decline("inherited Java inner class of a generic class")
            if (k.isStatic) return null
            k = k.outer
        }
        return null
    }

    fun params(list: List<JavaTypeParam>, sb: StringBuilder) {
        if (list.isEmpty()) return
        sb.append('<')
        for (p in list) {
            sb.append(p.name).append(':')
            for ((i, b) in p.bounds.withIndex()) {
                val at = sb.length
                signature(b, sb)
                val isClass = sb[at] == 'T' || !isInterface(sb.substring(at + 1).substringBefore('<').substringBefore(';'))
                if (i == 0 && !isClass) sb.insert(at, ':')
                if (i < p.bounds.lastIndex) sb.append(':')
            }
            if (p.bounds.isEmpty()) sb.append("Ljava/lang/Object;")
        }
        sb.append('>')
    }

    /** What stands on the bounds of the type parameters. */
    fun boundNotes(list: List<JavaTypeParam>, into: ArrayList<TypeNote>) {
        for ((at, p) in list.withIndex()) if (p.bounds.any(::hasNotes)) {
            val first = p.bounds[0]
            val shift = if (first is JavaNamed && !(first.parts.size == 1 && param(first.parts[0].name) != null) && isInterface(StringBuilder().also { desc(first, it) }.let { it.substring(1, it.length - 1) })) 1 else 0
            for ((i, b) in p.bounds.withIndex()) typeNotes(b, boundIndex(at, i + shift), "", into)
        }
    }

    private fun isInterface(name: String): Boolean = sources.classByJavaName(name)?.isInterface ?: decline("unresolved Java type $name")

    // ---- annotations ----

    fun annotation(note: JavaNote): AnnotationData? {
        val name = resolve(note.name.split('.'), note = true) ?: return null.also { missing(note.name.replace('.', '/')) }
        return JavaAnnotation("L$name;", note, this, sources, file, owner)
    }

    /** K2 goes by the full name of an annotation that says something about null, also when it finds no such class. It leaves one out that an import names. */
    private fun missing(name: String) {
        val full = if ('/' in name) name else "${file.pack}/$name"
        if (full.startsWith("org/jspecify/") || saysNullness(full)) decline("missing annotation about null")
    }

    /** Collects the annotations of the type and what it consists of, with the way to each as a class file has it. */
    fun typeNotes(t: JavaType, index: Int, path: String, into: ArrayList<TypeNote>) {
        for (n in t.notes) annotation(n)?.let { into.add(TypeNote(index, path, it)) }
        when (t) {
            is JavaArray -> typeNotes(t.element, index, "$path[", into)
            is JavaWildcard -> if (t.bound != null) typeNotes(t.bound, index, "$path*", into)
            is JavaNamed -> {
                if (t.parts.dropLast(1).any { it.args != null } && t.parts.any { p -> p.args.orEmpty().any(::hasNotes) }) decline("annotation inside a Java type")
                t.parts.last().args?.forEachIndexed { i, a -> typeNotes(a, index, "$path$i;", into) }
            }
            is JavaPrimitive -> Unit
        }
    }

    private fun hasNotes(t: JavaType): Boolean = t.notes.isNotEmpty() || when (t) {
        is JavaArray -> hasNotes(t.element)
        is JavaWildcard -> t.bound != null && hasNotes(t.bound)
        is JavaNamed -> t.parts.any { p -> p.args.orEmpty().any(::hasNotes) }
        is JavaPrimitive -> false
    }

    private companion object {
        val noNames = JavaFile("")
    }
}

/** A Java class as its class file would show it, computed on first use. */
class JavaShape(private val d: JavaDeclaration, private val sources: JavaSources) : ClassInfo {
    override val name: String get() = d.jvmName
    override val outerName: String? get() = d.outer?.jvmName
    override val isLocal: Boolean get() = false
    override val nested: List<String> = d.nested.map { it.name }

    /** Without any private method that is abstract, an enum or annotation class has none that a subclass adds. */
    override val access: Int = d.access or
        (if (d.kind == JavaDeclaration.Kind.ENUM) if (d.methods.any { it.access and Opcodes.ACC_ABSTRACT != 0 }) Opcodes.ACC_ABSTRACT else Opcodes.ACC_FINAL else 0)

    /** Without a list, these are the classes of the file that extend this one. */
    override val permitted: List<String>? by lazy(LazyThreadSafetyMode.PUBLICATION) {
        if (!d.sealed) return@lazy null
        d.permits?.map { t -> StringBuilder().also { header.desc(t, it) }.let { it.substring(1, it.length - 1) } } ?: run {
            val all = ArrayList(d.file.classes)
            var at = 0
            while (at < all.size) all.addAll(all[at++].nested)
            all.filter { c -> sources.shape(c.jvmName)!!.let { it.superName == name || name in it.interfaces } }.map { it.jvmName }
        }
    }

    private val chain: List<List<JavaTypeParam>> = ArrayList<List<JavaTypeParam>>().also {
        var c: JavaDeclaration? = d
        while (c != null) { it.add(c.typeParams); c = if (c.isStatic) null else c.outer }
    }

    /** The header of a class does not see the members of the class. */
    private val header = JavaScope(sources, d.file, d.outer, chain)
    private val inside = JavaScope(sources, d.file, d, chain)

    /** The thread that finds the supertypes. Several can do so at a time, but none of them inside its own search. */
    @Volatile
    private var resolver: Thread? = null

    private class Parents(val superName: String, val interfaces: List<String>, val signature: String?)

    private val parents: Parents by lazy(LazyThreadSafetyMode.PUBLICATION) {
        if (resolver === Thread.currentThread()) decline("cyclic Java hierarchy")
        resolver = Thread.currentThread()
        fun name(t: JavaType): String {
            if (t !is JavaNamed || t.parts.size == 1 && header.param(t.parts[0].name) != null) decline("Java supertype")
            return header.resolve(t.parts.map { it.name }) ?: decline("unresolved Java type ${t.parts.joinToString(".") { it.name }}")
        }
        val implied = when (d.kind) {
            JavaDeclaration.Kind.ENUM -> "java/lang/Enum"
            JavaDeclaration.Kind.RECORD -> RECORD
            else -> "java/lang/Object"
        }
        val superName = d.superclass?.let(::name) ?: implied
        val interfaces = d.interfaces.map(::name) + if (d.kind == JavaDeclaration.Kind.ANNOTATION) listOf("java/lang/annotation/Annotation") else emptyList()
        val generic = d.kind == JavaDeclaration.Kind.ENUM || d.typeParams.isNotEmpty() || (d.interfaces + listOfNotNull(d.superclass)).any { t -> (t as JavaNamed).parts.any { it.args != null } || '$' in name(t) }
        Parents(superName, interfaces, if (generic) "" else null)
    }

    override val superName: String get() = parents.superName
    override val interfaces: List<String> get() = parents.interfaces

    override val signature: String? by lazy(LazyThreadSafetyMode.PUBLICATION) {
        if (parents.signature == null) return@lazy null
        val sb = StringBuilder()
        header.params(d.typeParams, sb)
        val superclass = d.superclass
        if (d.kind == JavaDeclaration.Kind.ENUM) sb.append("Ljava/lang/Enum<L$name;>;") else if (superclass != null) header.signature(superclass, sb) else sb.append("L$superName;")
        for (t in d.interfaces) header.signature(t, sb)
        if (d.kind == JavaDeclaration.Kind.ANNOTATION) sb.append("Ljava/lang/annotation/Annotation;")
        sb.toString()
    }

    override val annotations: List<AnnotationData> by lazy(LazyThreadSafetyMode.PUBLICATION) { d.notes.mapNotNull(header::annotation) }

    override val typeNotes: List<TypeNote> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        val result = ArrayList<TypeNote>(0)
        header.boundNotes(d.typeParams, result)
        for ((i, t) in (listOf(d.superclass) + d.interfaces).withIndex()) if (t != null) header.typeNotes(t, superIndex(i), "", result)
        result
    }

    override val methods: List<ClassFileMethod> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        val result = ArrayList<ClassFileMethod>(d.methods.size + 2)
        for (m in d.methods) if (m.result != null) result.add(method(m.name, m.access, m.notes, m.typeParams, m.params, m.result, m.hasDefault))
        val visible = d.access and (Opcodes.ACC_PUBLIC or Opcodes.ACC_PROTECTED or Opcodes.ACC_PRIVATE)
        when (d.kind) {
            JavaDeclaration.Kind.CLASS -> {
                for (m in d.methods) if (m.result == null) result.add(constructor(m))
                if (d.methods.none { it.result == null }) result.add(constructor(JavaMethod(d.name, visible, emptyList(), emptyList(), emptyList(), null, false)))
            }
            JavaDeclaration.Kind.ENUM -> {
                result.add(ClassFileMethod(Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC, "values", "()[L$name;", null))
                result.add(ClassFileMethod(Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC, "valueOf", "(Ljava/lang/String;)L$name;", null))
            }
            JavaDeclaration.Kind.RECORD -> {
                for (c in d.components) if (d.methods.none { it.name == c.name && it.params.isEmpty() }) result.add(method(c.name, Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL, c.notes, emptyList(), emptyList(), c.type, false))
                val canonical = constructor(JavaMethod(d.name, if (d.compact >= 0) d.compact else visible, emptyList(), emptyList(), d.components, null, false))
                val written = d.methods.filter { it.result == null }.map(::constructor)
                result.addAll(written)
                if (written.none { it.desc == canonical.desc }) result.add(canonical)
            }
            else -> Unit
        }
        result
    }

    private fun constructor(m: JavaMethod): ClassFileMethod =
        method("<init>", m.access or if (m.params.lastOrNull()?.vararg == true) Opcodes.ACC_VARARGS else 0, m.notes, m.typeParams, m.params, JavaPrimitive('V'), false)

    private fun method(name: String, access: Int, notes: List<JavaNote>, typeParams: List<JavaTypeParam>, params: List<JavaParam>, result: JavaType, hasDefault: Boolean): ClassFileMethod {
        val scope = if (typeParams.isEmpty()) inside else JavaScope(sources, d.file, d, listOf(typeParams) + chain)
        val desc = StringBuilder("(")
        if (name == "<init>" && d.outer != null && !d.isStatic) desc.append("L$outerName;")
        for (p in params) scope.desc(p.type, desc)
        scope.desc(result, desc.append(')'))
        val signature = StringBuilder()
        scope.params(typeParams, signature)
        signature.append('(')
        for (p in params) scope.signature(p.type, signature)
        scope.signature(result, signature.append(')'))
        val m = ClassFileMethod(access, name, desc.toString(), signature.toString())
        m.hasDefault = hasDefault
        m.names = params.map { it.name }
        notes.mapNotNullTo(m.annotations, scope::annotation)
        for ((i, p) in params.withIndex()) if (p.notes.isNotEmpty()) m.paramAnnotations[i] = p.notes.mapNotNullTo(ArrayList(), scope::annotation)
        val inner = ArrayList<TypeNote>(0)
        onType(result, notes, -1, scope, inner)
        scope.boundNotes(typeParams, inner)
        for ((i, p) in params.withIndex()) onType(p.type, p.notes, i, scope, inner)
        m.typeNotes = inner
        return m
    }

    /** The annotations in front of a declaration belong to its type too, if they can stand on types. */
    private fun onType(t: JavaType, notes: List<JavaNote>, index: Int, scope: JavaScope, into: ArrayList<TypeNote>) {
        scope.typeNotes(t, index, "", into)
        if (notes.isEmpty() || t is JavaPrimitive) return
        var path = ""
        var at = t
        while (at is JavaArray) { path += "["; at = at.element }
        for (n in notes) scope.annotation(n)?.let { if (sources.marksTypes(it.name)) into.add(TypeNote(index, path, it)) }
    }

    override val fields: List<ClassFileField> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        d.fields.map { f ->
            if (f.type == null) return@map ClassFileField(f.access, f.name, "L$name;", null, null).also { r -> f.notes.mapNotNullTo(r.annotations, inside::annotation) }
            val desc = StringBuilder().also { inside.desc(f.type, it) }.toString()
            val signature = StringBuilder().also { inside.signature(f.type, it) }.toString()
            val field = ConstantField(f.access, f.name, desc, signature) { constant(f, desc) }
            f.notes.mapNotNullTo(field.annotations, inside::annotation)
            field.typeNotes = ArrayList<TypeNote>(0).also { onType(f.type, f.notes, -1, inside, it) }
            field
        } + if (d.kind == JavaDeclaration.Kind.RECORD) d.components.map { c -> ClassFileField(Opcodes.ACC_PRIVATE or Opcodes.ACC_FINAL, c.name, StringBuilder().also { inside.desc(c.type, it) }.toString(), null, null) } else emptyList()
    }

    override val components: List<String>? get() = if (d.kind == JavaDeclaration.Kind.RECORD) d.components.map { it.name } else null

    private fun constant(f: JavaField, desc: String): Any? {
        if (f.start < 0 || f.access and Opcodes.ACC_FINAL == 0 || desc != "Ljava/lang/String;" && desc[0] in "[L") return null
        return JavaConstants(d.file, d, inside, sources).initializer(f, desc)
    }
}

/** A field whose constant can refer to other fields of its class, and so is computed when something asks for it. */
private class ConstantField(access: Int, name: String, desc: String, signature: String, compute: () -> Any?) : ClassFileField(access, name, desc, signature, null) {
    override val value: Any? by lazy(LazyThreadSafetyMode.PUBLICATION, compute)
}

/** An annotation in a Java source. Its values are computed when something asks for them. */
private class JavaAnnotation(
    desc: String, private val note: JavaNote, private val scope: JavaScope, private val sources: JavaSources, private val file: JavaFile, private val owner: JavaDeclaration?,
) : AnnotationData(desc) {
    override val values: Map<String, Any?> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        if (note.args < 0) return@lazy emptyMap()
        val shape = sources.classFile(name) ?: decline("missing Java annotation")
        JavaConstants(file, owner, scope, sources).arguments(note.args, enums).mapValues { (key, value) ->
            // A single value can stand for an array of one.
            if (value !is List<*> && shape.methods.any { it.name == key && it.desc.startsWith("()[") }) listOf(value) else value
        }
    }
}
