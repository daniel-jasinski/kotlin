package org.jetbrains.kotlin.direct

import org.jetbrains.kotlin.load.java.JvmAbi
import org.jetbrains.kotlin.load.java.possibleGetMethodNames
import org.jetbrains.kotlin.name.Name
import java.util.concurrent.ConcurrentHashMap

private val defaultImports = listOf(
    "kotlin", "kotlin/annotation", "kotlin/collections", "kotlin/comparisons", "kotlin/io", "kotlin/ranges", "kotlin/sequences", "kotlin/text", "kotlin/jvm",
)

class Import(val path: String, val alias: String?, val star: Boolean, val line: Int) {
    /** What the imported declaration is called in the file. */
    val name: String = alias ?: path.substringAfterLast('/')
}

class SourceFile(val module: Module, val ast: Ast, val number: Int, val fragment: Fragment? = null) {
    val pack: String
    val imports = ArrayList<Import>()
    val stars = ArrayList<String>()
    val functions = ArrayList<FunctionSymbol>()
    val properties = ArrayList<PropertySymbol>()
    val classes = ArrayList<SourceClass>()
    val aliases = ArrayList<AliasSymbol>()

    /** The `expect` declarations behind which the module knows others. Nothing else finds them. */
    val replaced = ArrayList<Any>()
    val scope = FileScope(this)
    val bodies = FileBodies(module, this)

    /** The files whose inline functions this one uses, or whose classes get a method for it. */
    val expands = HashSet<SourceFile>()

    /** Local and anonymous classes, in the order their bodies were resolved. */
    val localClasses = ArrayList<SourceClass>()
    val facade: String

    /** The class that the file shares with others, which has the public members of [facade]. */
    val multifile: String?
    internal val localNames by lazy(LazyThreadSafetyMode.NONE) { LocalNames(this) }

    /** The names of all functions and properties in the file, those in bodies included. */
    val callables: Set<String> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        (0 until ast.size).filter { ast.kind(it) == FUNCTION || ast.kind(it) == PROPERTY }.mapTo(HashSet()) { ast.name(it) }
    }

    internal val optsInWithin by lazy(LazyThreadSafetyMode.NONE) { optsInWithin(ast) }
    var initFrame: Frame? = null

    /** The annotations that the class for the file has. */
    var notes: List<Note> = emptyList()
        private set

    /** What the file says to the serialization plugin. */
    var serialNotes: List<Note> = emptyList()

    init {
        val directive = ast.child(0, PACKAGE_DIRECTIVE)
        pack = path(ast.last(directive)).joinToString("/")
        if (pack == "kotlin" || pack.startsWith("kotlin/")) decline("package of the standard library")
        val list = ast.child(0, IMPORT_LIST)
        ast.each(list) { n ->
            if (ast.kind(n) != IMPORT_DIRECTIVE) return@each
            val star = ast.has(n, MUL)
            var name = -1
            ast.each(n) { if (ast.kind(it) == REFERENCE_EXPRESSION || ast.kind(it) == DOT_QUALIFIED_EXPRESSION) name = it }
            val parts = path(name).joinToString("/")
            val alias = ast.child(n, IMPORT_ALIAS).let { if (it < 0) null else ast.name(it) }
            imports.add(Import(parts, alias, star, ast.line(ast.start(n))))
            val seen = alias ?: parts.substringAfterLast('/')
            if (!star && !parts.startsWith("kotlin/") && (seen in ignoredAnnotations || seen in jvmAnnotations) && !(seen in aliasable && names(parts, seen))) ast.foreign.add(seen)
            if (star && parts == "kotlinx/serialization") ast.foreign.add("Transient")
        }
        var custom: String? = null
        var shares = false
        for (n in fileAnnotations(ast)) {
            when (val name = annotationName(ast, n)) {
                "JvmName" -> {
                    custom = stringArgument(ast, n) ?: decline("file annotation argument")
                    if (!org.jetbrains.kotlin.name.Name.isValidIdentifier(custom)) decline("illegal JVM name")
                    notes = listOfNotNull(module.note(ast, name, n))
                }
                "JvmMultifileClass" -> { if (ast.children(ast.child(n, VALUE_ARGUMENT_LIST), VALUE_ARGUMENT).isNotEmpty()) decline("file annotation argument"); shares = true }
                "Suppress", "OptIn" -> Unit
                else -> if (!module.options.serialization || serialName(n) !in fileSerials) decline("file annotation $name")
            }
        }
        val simple = java.io.File(ast.file).name.substringBeforeLast('.')
        val own = sanitize(simple).replaceFirstChar { it.uppercaseChar() } + "Kt"
        val name = (if (pack.isEmpty()) "" else "$pack/") + (custom ?: own)
        // Without a name for it, the annotation says nothing.
        multifile = name.takeIf { shares && custom != null }
        facade = if (multifile != null) "${name}__$own" else name
        if (multifile != null) notes = emptyList()
    }

    /** Whether the import is another name that a library has for the annotation of the standard library. */
    private fun names(path: String, annotation: String): Boolean =
        ((module.library.packageScope(path.substringBeforeLast('/', "")).alias(path.substringAfterLast('/'))?.target as? ClassType)?.symbol?.id == "kotlin/jvm/$annotation")

    fun path(n: Int): List<String> = when (ast.kind(n)) {
        REFERENCE_EXPRESSION -> listOf(ast.name(n))
        DOT_QUALIFIED_EXPRESSION -> path(n + 1) + path(ast.last(n))
        else -> emptyList()
    }

    val isFacade: Boolean get() = functions.isNotEmpty() || properties.isNotEmpty() || aliases.isNotEmpty()

    /** Every class of the module has to be known before the first signature is resolved. */
    fun declareClassifiers() {
        ast.each(0) { n ->
            when (ast.kind(n)) {
                CLASS, OBJECT_DECLARATION -> {
                    val name = ast.name(n)
                    val id = if (pack.isEmpty()) "/$name" else "$pack/$name"
                    val c = SourceClass(id, this, n, null, scope, (if (pack.isEmpty()) "" else "$pack/") + Parentheses.hide(name))
                    if (c.isExpect && id in module.actual) replaced.add(c) else { classes.add(c); module.add(c) }
                }
                TYPEALIAS -> {
                    val alias = module.alias(this, n, "$pack/", scope)
                    aliases.add(alias)
                    module.add(alias)
                }
                FUNCTION, PROPERTY, PACKAGE_DIRECTIVE, IMPORT_LIST, FILE_ANNOTATION_LIST -> Unit
                else -> decline("top-level ${kindNames[ast.kind(n)]}")
            }
        }
    }

    /** Computes what the declarations tell on demand, before several threads ask for it. */
    fun settle() {
        for (s in functions + properties) s.typeParams.forEach { it.bounds }
        for (a in aliases) a.target
        allClasses().forEach(SourceClass::settle)
    }

    /** The names of the classes and aliases that are declared as `actual`. */
    fun actual(): List<String> = (CLASS_LIKE.flatMap { ast.children(0, it) }).filter { ast.modifier(it, KW_ACTUAL) }.map { "$pack/" + ast.name(it) }

    fun declareCallables() {
        ast.each(0) { n ->
            when (ast.kind(n)) {
                FUNCTION -> functions.add(module.function(this, n, null, scope))
                PROPERTY -> properties.add(module.property(this, n, null, scope))
            }
        }
    }
}

/** The name with nothing in it that a file cannot have. Gradle names modules `project:module`. */
internal fun fileName(name: String): String = buildString { for (c in name) append(if (c in "<>:\"/\\|?*") '_' else c) }

internal fun sanitize(name: String): String = buildString { for (c in name) append(if (Character.isJavaIdentifierPart(c)) c else '_') }.let {
    if (it.isEmpty() || !Character.isJavaIdentifierStart(it[0])) "_$it" else it
}

/** The type that a class literal with type arguments names, which only an array of classes without any can have. */
internal fun arrayType(module: Module, ast: Ast, n: Int, scope: Scope, type: (Int) -> Type): ClassType {
    val name = ast.first(n)
    val c = (if (ast.kind(name) == REFERENCE_EXPRESSION) module.classifier(ast.name(name), scope) else null) as? ClassSymbol
    val argument = ast.children(ast.child(n, TYPE_ARGUMENT_LIST), TYPE_PROJECTION).singleOrNull()
    if (c?.id != "kotlin/Array" || argument == null || ast.has(argument, MODIFIER_LIST) || ast.has(argument, MUL)) decline("generic class literal")
    fun names(t: Type): Boolean = t is ClassType && t.symbol.id != "kotlin/Nothing" && (t.args.isEmpty() || t.symbol.id == "kotlin/Array" && t.args[0].variance == Variance.INV && names(t.args[0].type))
    val element = type(ast.child(argument, TYPE_REFERENCE))
    if (!names(element)) decline("generic class literal")
    return ClassType(c, listOf(Arg(Variance.INV, element)), false)
}

/** The annotations of a file. */
internal fun fileAnnotations(ast: Ast): List<Int> = ast.children(ast.child(0, FILE_ANNOTATION_LIST), ANNOTATION_ENTRY)

internal fun annotationName(ast: Ast, n: Int): String {
    val type = ast.child(ast.child(ast.child(n, CONSTRUCTOR_CALLEE), TYPE_REFERENCE), USER_TYPE)
    val name = ast.name(ast.child(type, REFERENCE_EXPRESSION))
    return if (name !in ast.foreign) name else "another $name"
}

/** What an annotation says it is for, such as `get`. */
internal fun site(ast: Ast, n: Int): String? = ast.child(n, ANNOTATION_TARGET).let { if (it < 0) null else ast.raw(it).trim().removeSuffix(":").trim() }

internal fun stringArgument(ast: Ast, n: Int): String? {
    val args = ast.children(ast.child(n, VALUE_ARGUMENT_LIST), VALUE_ARGUMENT)
    val text = args.singleOrNull()?.let { ast.last(it) } ?: return null
    if (ast.kind(text) != STRING_TEMPLATE) return null
    val result = StringBuilder()
    ast.each(text) {
        when (ast.kind(it)) {
            LITERAL_STRING_TEMPLATE_ENTRY -> result.append(ast.raw(it))
            ESCAPE_STRING_TEMPLATE_ENTRY -> result.append(escape(ast.raw(it)))
            else -> return null
        }
    }
    return result.toString()
}

/** Names visible at one place. A lookup asks each scope outward from the innermost. */
abstract class Scope(open val parent: Scope?) {
    /** A [ClassSymbol], [TypeParam] or [AliasSymbol]. */
    open fun classifier(name: String): Any? = null

    /** The steps of a lookup that starts here, once one did. See [CallResolver.tower]. */
    @Volatile
    internal var tower: Tower? = null
}

class ParamScope(val params: List<TypeParam>, parent: Scope) : Scope(parent) {
    override fun classifier(name: String): Any? = params.find { it.name == name }
}

/** The inside of a class. [static] is a place without an instance, such as a nested class or a constructor argument. */
class ClassScope(val symbol: ClassSymbol, parent: Scope, val static: Boolean = false) : Scope(parent) {
    override fun classifier(name: String): Any? {
        if (!static || symbol !is SourceClass) symbol.params.find { it.name == name }?.let { return it }
        return nestedClass((symbol as? SourceClass)?.stand ?: symbol, name)
    }
}

/** The class and its superclasses. What an interface declares inside it is not inherited. */
private fun inheriting(c: ClassSymbol): List<ClassSymbol> = c.ancestry.keys.filter { it === c || !it.isInterface }

/** The class or alias of a name inside a class, which can come from a supertype or a companion object. */
internal fun nestedClass(symbol: ClassSymbol, name: String): Any? {
    symbol.classifier(name)?.let { return it }
    // While the supertypes of a class resolve, only its own nested classes are in sight.
    val above = if (symbol is SourceClass && symbol.resolving) null else inheriting(symbol).firstNotNullOfOrNull { it.classifier(name) }
    val companion = symbol.companion?.takeIf { it !== symbol } ?: return above
    val beside = companion.classifier(name)
    if (beside != null && above != null) decline("nested class with a namesake above")
    if (beside == null && above == null && !(companion is SourceClass && companion.resolving) && inheriting(companion).any { it.classifier(name) != null }) decline("class inherited by a companion")
    return beside ?: above
}

/** The place of the star imports among the levels of a file. */
internal const val STARS = 2

class FileScope(val file: SourceFile) : Scope(null) {
    private val explicit: Map<String, List<Import>> by lazy(LazyThreadSafetyMode.PUBLICATION) { file.imports.filter { !it.star }.groupBy { it.name } }
    internal val stars: List<Import> by lazy(LazyThreadSafetyMode.PUBLICATION) { file.imports.filter { it.star } }
    private val aliased: List<Import> by lazy(LazyThreadSafetyMode.PUBLICATION) { file.imports.filter { it.alias != null } }

    /** The imports of one declaration that call it [name]. */
    internal fun named(name: String): List<Import> = explicit[name].orEmpty()

    /** Whether a class of the language hides one from a star import, whose constructors are still there. */
    fun hides(name: String): Boolean = file.module.library.builtin(name).let { c -> c != null && c === classifier(name) && file.imports.any { it.star && file.module.classifier(it.path, name).let { found -> found != null && found !== c } } }

    // An opt-in rule of a declaration is looked up in the file of the declaration.
    private val known = ConcurrentHashMap<String, Any>()

    override fun classifier(name: String): Any? {
        val hit = known.getOrPut(name) { find(name) ?: Unit }
        return if (hit === Unit) null else hit
    }

    private fun find(name: String): Any? {
        val module = file.module
        val explicit = named(name)
            .mapNotNull { module.classifierByPath(it.path) }.distinct()
        if (explicit.size > 1) decline("ambiguous import")
        explicit.singleOrNull()?.let { return it }
        if (!renamed(file.pack, name)) module.classifier(file.pack, name)?.let { return it }
        module.library.builtin(name)?.let { if (!renamed(it.id.substringBeforeLast('/'), name)) return it }
        val stars = stars.filter { !renamed(it.path, name) }.mapNotNull { import ->
            module.classifier(import.path, name) ?: (module.classifierByPath(import.path) as? ClassSymbol)?.classifier(name)
        }.distinct()
        if (stars.size > 1) decline("ambiguous star import")
        stars.singleOrNull()?.let { return it }
        for (pack in defaultImports) if (!renamed(pack, name)) module.classifier(pack, name)?.let { return it }
        return if (renamed("java/lang", name)) null else module.classifier("java/lang", name)
    }

    /** A declaration imported under another name is out of sight under its own, unless it is imported under that too. */
    private fun renamed(pack: String, name: String): Boolean {
        if (aliased.isEmpty()) return false
        val path = if (pack.isEmpty()) name else "$pack/$name"
        return aliased.any { it.path == path && it.alias != name }
    }

    private val functions = ConcurrentHashMap<String, List<List<FunctionSymbol>>>()
    private val properties = ConcurrentHashMap<String, List<List<PropertySymbol>>>()

    /** What a name can mean at the top level, from the most specific place to the least. */
    fun functionLevels(name: String): List<List<FunctionSymbol>> = functions.getOrPut(name) {
        levels(name, { p, n -> file.module.functions(p, n) }, { file.module.defaultFunctions(it) }) { c, n -> if (c.isObject) c.allFunctions(n).map { it.symbol } else c.staticFunctions(n) }
    }

    fun propertyLevels(name: String): List<List<PropertySymbol>> = properties.getOrPut(name) {
        levels(name, { p, n -> file.module.properties(p, n) }, { file.module.defaultProperties(it) }) { c, n ->
            if (c.isObject) c.allProperties(n).map { it.symbol } else c.staticProperties(n) + if (c is SourceClass) c.entries.filter { it.name == n } else emptyList()
        }
    }

    /** The object whose member [s] the file imports, with the class that the object has it from. */
    fun importedFrom(s: CallableSymbol): Pair<ClassSymbol, ClassType> = file.imports.filter { it.star || it.path.substringAfterLast('/') == s.name }.mapNotNull { import ->
        val home = file.module.classifierByPath(if (import.star) import.path else import.path.substringBeforeLast('/', "")) as? ClassSymbol
        val members = if (home?.isObject != true) emptyList() else if (s is FunctionSymbol) home.allFunctions(s.name) else home.allProperties(s.name)
        members.firstOrNull { it.symbol === s }?.let { home!! to it.owner }
    }.distinctBy { it.first }.singleOrNull() ?: decline("import from an object")

    private inline fun <S : CallableSymbol> levels(
        name: String, top: (String, String) -> List<S>, default: (String) -> List<S>, member: (ClassSymbol, String) -> List<S>,
    ): List<List<S>> {
        val explicit = named(name).flatMap { import ->
            val own = import.path.substringAfterLast('/')
            val home = import.path.substringBeforeLast('/', "")
            top(home, own) + ((file.module.classifierByPath(home) as? ClassSymbol)?.let { member(it, own) }.orEmpty().filter { file.offered(it) })
        }.distinct()
        val own = if (renamed(file.pack, name)) emptyList() else top(file.pack, name)
        val stars = if (stars.isEmpty()) emptyList() else stars.filter { !renamed(it.path, name) }.flatMap { import ->
            top(import.path, name) + ((file.module.classifierByPath(import.path) as? ClassSymbol)?.let { member(it, name) }.orEmpty().filter { file.offered(it) })
        }.distinct()
        val others = if (aliased.isEmpty()) default(name) else defaultImports.flatMap { if (renamed(it, name)) emptyList() else top(it, name) }
        return listOf(explicit, own, stars, others).map { level -> if (level.all { file.sees(it) }) level else level.filter { file.sees(it) } }
    }
}

/** Whether an import of the member brings it into sight. The classes that see a private or protected one have it in their own scope. */
internal fun SourceFile.offered(s: CallableSymbol): Boolean =
    s.visibility == Visibility.PUBLIC || s.visibility == Visibility.INTERNAL && module.isOwn(s) || s.visibility == Visibility.PACKAGE && s.owner!!.pack == pack

/** Private to another file, or hidden from sources altogether. */
internal fun SourceFile.sees(s: CallableSymbol): Boolean = !s.hidden && reaches(s)

/** Whether the file may name the declaration in an import, which one hidden by its deprecation does not forbid. */
internal fun SourceFile.reaches(s: CallableSymbol): Boolean = when (s.visibility) {
    Visibility.PRIVATE -> s.owner != null || s.file === this
    Visibility.INTERNAL -> module.isOwn(s) || s.name == "" || s.origin == Origin.KOTLIN && s.inlineOnly
    Visibility.LOCAL -> false
    else -> true
}

private val CLASS_LIKE = listOf(CLASS, OBJECT_DECLARATION, TYPEALIAS)

/** The module as one of its source sets sees it, which is [fragment] unless there is only one. */
class Module(val name: String, library: Library, val options: Options, javaFiles: List<JavaFile> = emptyList(), val fragment: Fragment? = null) {
    /** The Java sources of the module, null without any. */
    val java: JavaSources? = if (javaFiles.isEmpty()) null else JavaSources(this, library, javaFiles)
    val library: Library = java ?: library
    val files = ArrayList<SourceFile>()
    private val classes = HashMap<String, SourceClass>()
    private val aliases = HashMap<String, AliasSymbol>()
    private val functions = HashMap<String, ArrayList<FunctionSymbol>>()
    private val properties = HashMap<String, ArrayList<PropertySymbol>>()
    private val packages = HashSet<String>()
    val localClasses: List<SourceClass> get() = files.flatMap { it.localClasses }

    /** The names of the classes and aliases that take the place of an `expect` class. */
    var actual: Set<String> = emptySet()
        private set

    /** Whether the platform sees the module like this, so that nothing can be missing. */
    val complete: Boolean get() = fragment == null || fragment === options.fragments.last()

    fun add(sources: List<Ast>, homes: List<Fragment> = emptyList()) {
        for ((i, ast) in sources.withIndex()) {
            val home = homes.getOrNull(i)
            if (fragment == null || home in fragment.seen) files.add(SourceFile(this, ast, i, home))
        }
        if (fragment != null) actual = files.flatMapTo(HashSet()) { it.actual() }
        for (file in files) {
            var pack = file.pack
            while (packages.add(pack) && pack.isNotEmpty()) pack = pack.substringBeforeLast('/', "")
        }
        for (file in files) file.declareClassifiers()
        java?.check()
        checkOptions()
        for (file in files) file.declareCallables()
        for (file in files) {
            for (f in file.functions) ownNames.add(f.name)
            for (p in file.properties) ownNames.add(p.name)
            for (f in file.functions) functions.getOrPut(file.pack + "/" + f.name) { ArrayList(2) }.add(f)
            for (p in file.properties) properties.getOrPut(file.pack + "/" + p.name) { ArrayList(1) }.add(p)
        }
        if (fragment != null) pairs = Pairs(this).also { it.link(functions, properties) }
        declared = true
    }

    /** The class behind the `expect` class [id], null if the source set does not know it. */
    fun standing(id: String): ClassSymbol? = if (id !in actual) null else when (val c = classes[id] ?: aliases[id]) {
        is SourceClass -> c
        is AliasSymbol -> c.target.let { if (it is ClassType && !it.nullable) it.symbol else decline("alias behind an expect class") }
        else -> decline("expect without actual")
    }

    /** What stands behind the `expect` declarations. */
    internal var pairs: Pairs? = null
        private set

    /** The classes of the module that hide one of the library. */
    val hiding: List<String> by lazy(LazyThreadSafetyMode.NONE) {
        classes.values.filter { it.outer == null && library.base.hasClass(it.jvmName) }.map { it.jvmName } + java?.hiding().orEmpty()
    }

    fun add(c: SourceClass) {
        if (classes.put(c.id, c) != null || c.id in aliases) decline("redeclaration")
    }

    fun add(a: AliasSymbol) {
        if (aliases.put(a.id, a) != null || a.id in classes) decline("redeclaration")
    }

    /** The names of all functions and properties, those in bodies included. */
    val callables: Set<String> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        val names = HashSet<String>()
        for (f in files) names.addAll(f.callables)
        for (c in allClasses()) names.addAll(c.memberNames)
        names
    }

    fun hasPackage(name: String) = name in packages || library.hasPackage(name)
    private val importedFunctions = ConcurrentHashMap<String, List<FunctionSymbol>>()
    private val importedProperties = ConcurrentHashMap<String, List<PropertySymbol>>()
    fun defaultFunctions(name: String): List<FunctionSymbol> = importedFunctions.getOrPut(name) { defaultImports.flatMap { functions(it, name) } }
    fun defaultProperties(name: String): List<PropertySymbol> = importedProperties.getOrPut(name) { defaultImports.flatMap { properties(it, name) } }

    private val getterNames = ConcurrentHashMap<String, List<String>>()

    /** What Java can call the getter of a property. */
    fun getters(name: String): List<String> = getterNames[name] ?: (if (name.isEmpty() || !Character.isJavaIdentifierStart(name[0])) emptyList() else possibleGetMethodNames(Name.identifier(name)).map { it.identifier }).also { getterNames[name] = it }

    private val readerNames = ConcurrentHashMap<String, List<String>>()

    /** The same, and the name that a property with a letter outside ASCII in front would have. */
    fun readers(name: String): List<String> = readerNames[name] ?: (getters(name) + ("get" + name.replaceFirstChar { it.uppercaseChar() })).distinct().also { readerNames[name] = it }

    /** The names of all functions and properties outside of classes, of which most that code asks for are none. */
    private val ownNames = HashSet<String>()

    /** The declarations of the module's own sources, over all files of a package. */
    fun ownFunctions(pack: String, name: String): List<FunctionSymbol> = if (name !in ownNames) emptyList() else functions["$pack/$name"].orEmpty()
    fun ownProperties(pack: String, name: String): List<PropertySymbol> = if (name !in ownNames) emptyList() else properties["$pack/$name"].orEmpty()
    fun ownClass(pack: String, name: String): SourceClass? = classes["$pack/$name"]

    /** The direct subclasses of the sealed classes, by name. */
    val inheritors: Map<ClassSymbol, List<SourceClass>> by lazy(LazyThreadSafetyMode.NONE) {
        val result = HashMap<ClassSymbol, ArrayList<SourceClass>>()
        for (c in allClasses().sortedBy { it.id.removePrefix("/") }) for (t in c.supertypes) if (t.symbol.modality == Modality.SEALED && t.symbol !== c) result.getOrPut(t.symbol) { ArrayList() }.add(c)
        result
    }

    fun functions(pack: String, name: String): List<FunctionSymbol> = merged(ownFunctions(pack, name), library.packageScope(pack).functions(name)) { own, f ->
        matches(own, Subst.NONE, f, Subst.NONE) && own.params.indices.all { own.params[it].let { p -> p.name == f.params[it].name && p.default == f.params[it].default && (p.vararg == null) == (f.params[it].vararg == null) } }
    }
    fun properties(pack: String, name: String): List<PropertySymbol> = merged(ownProperties(pack, name), library.packageScope(pack).properties(name)) { own, p -> matchesProperty(own, Subst.NONE, p, Subst.NONE) }

    /** A declaration of the module replaces the same one of a library. */
    private inline fun <S : CallableSymbol> merged(own: List<S>, others: List<S>, same: (S, S) -> Boolean): List<S> =
        if (own.isEmpty()) others else if (others.isEmpty()) own
        else own + others.filter { o -> own.none { it.visibility == Visibility.PUBLIC && it.hidden == o.hidden && it.contexts == 0 && same(it, o) } }
    fun classifier(pack: String, name: String): Any? {
        val id = "$pack/$name"
        return classes[id] ?: aliases[id] ?: (if (pack.isEmpty()) library.classOrNull(name) else library.classOrNull(id)) ?: library.packageScope(pack).alias(name)
    }

    /** `a/b/C/D` for a class nested in a class of package `a.b`. */
    fun classifierByPath(path: String): Any? {
        if (!declared) return find(path)
        val hit = paths[path] ?: (find(path) ?: Unit).also { paths[path] = it }
        return if (hit === Unit) null else hit
    }

    private val paths = ConcurrentHashMap<String, Any>()

    /** Whether all classes of the module are known. */
    private var declared = false

    private fun find(path: String): Any? {
        val parts = path.split('/')
        for (split in parts.lastIndex downTo 0) {
            val pack = parts.subList(0, split).joinToString("/")
            if (split > 0 && !hasPackage(pack)) continue
            var found = classifier(pack, parts[split]) ?: continue
            for (i in split + 1..parts.lastIndex) found = (found as? ClassSymbol)?.classifier(parts[i]) ?: return null
            return found
        }
        return null
    }

    fun classifier(name: String, from: Scope?): Any? {
        var s = from
        while (s != null) {
            s.classifier(name)?.let { return it }
            s = s.parent
        }
        return null
    }

    // ---- types ----

    /** The type at [type] with the annotations and the `suspend` of [modifiers], which belongs to a function type right behind it. */
    private fun modifiedType(file: SourceFile, modifiers: Int, type: Int, scope: Scope): Type {
        val ast = file.ast
        if (modifiers < 0) return typeOf(file, type, scope)
        val entries = ast.children(modifiers, ANNOTATION_ENTRY)
        val composes = library.composes && entries.any { annotationClass(file, it, scope)?.id == COMPOSABLE }
        val suspends = ast.children(modifiers, KW_SUSPEND).size
        var count = 0
        ast.each(modifiers) { count++ }
        if (suspends > 1 || suspends == 1 && ast.kind(type) != FUNCTION_TYPE || entries.size + suspends != count) decline("type modifier")
        val notes = entries.map {
            if (ast.has(it, ANNOTATION_TARGET)) decline("type modifier")
            if (unchecked && annotationName(ast, it) == "UnsafeVariance") return Builtins.any
            if (annotationClass(file, it, scope)?.let(::isScopeMarker) == true) decline("scope marker on a type")
            file.bodies.typeAnnotation(file, it, scope)
        }
        if (notes.size > 1 && entries.mapTo(HashSet()) { annotationName(ast, it) }.size != notes.size) decline("repeated annotation")
        if (composes) return composableType(file, type, scope, suspends, notes)
        val result = typeOf(file, type, scope, suspends = suspends > 0)
        return if (notes.isEmpty()) result else annotated(result, notes)
    }

    /** A function type with `@Composable` among its [notes]. The annotation can stand before the parentheses of one that can be null. */
    private fun composableType(file: SourceFile, type: Int, scope: Scope, suspends: Int, notes: List<TypeAnnotation>): Type {
        val ast = file.ast
        var inner = type
        var nullable = false
        while (ast.kind(inner) != FUNCTION_TYPE) {
            if (ast.kind(inner) != NULLABLE_TYPE && ast.kind(inner) != TYPE_REFERENCE || ast.has(inner, MODIFIER_LIST)) decline("composable type that is no function type")
            nullable = nullable || ast.kind(inner) == NULLABLE_TYPE
            var next = -1
            ast.each(inner) { if (ast.kind(it) != QUEST) next = it }
            inner = next
        }
        if (suspends > 0) decline("composable suspend function")
        val t = typeOf(file, inner, scope) as ClassType
        val result = ClassType(library.composableFunction(t.args.size - 1), t.args, nullable, t.ext, contexts = t.contexts)
        val others = notes.filter { it.note?.id != COMPOSABLE }
        return if (others.isEmpty()) result else annotated(result, others)
    }

    /** Set while the variance rules look at a type, which skip what has `@UnsafeVariance`. */
    var unchecked = false

    fun typeOf(file: SourceFile, n: Int, scope: Scope, suspends: Boolean = false): Type {
        val ast = file.ast
        if (n < 0) decline("absent type")
        when (ast.kind(n)) {
            TYPE_REFERENCE, 0 -> return modifiedType(file, ast.child(n, MODIFIER_LIST), ast.last(n), scope)
            NULLABLE_TYPE -> {
                var inner = -1
                ast.each(n) { if (ast.kind(it) != QUEST && ast.kind(it) != MODIFIER_LIST) inner = it }
                return modifiedType(file, ast.child(n, MODIFIER_LIST), inner, scope).also { if (it is ParamType && it.definite) decline("intersection type that can be null") }.with(true)
            }
            USER_TYPE -> return userType(file, n, scope)
            FUNCTION_TYPE -> {
                val inputs = ArrayList<Arg>()
                for (list in ast.children(n, CONTEXT_PARAMETER_LIST) + ast.children(n, CONTEXT_RECEIVER_LIST)) ast.each(list) {
                    if (ast.kind(it) == KW_CONTEXT) return@each
                    if (ast.kind(it) != CONTEXT_RECEIVER && ast.kind(it) != VALUE_PARAMETER || ast.has(it, IDENTIFIER) || ast.has(it, MODIFIER_LIST)) decline("form of a context list")
                    inputs.add(Arg(Variance.INV, typeOf(file, ast.child(it, TYPE_REFERENCE), scope).also(::contextual)))
                }
                val contexts = inputs.size
                if (contexts == 0 && (ast.has(n, CONTEXT_PARAMETER_LIST) || ast.has(n, CONTEXT_RECEIVER_LIST))) decline("form of a context list")
                val receiver = ast.child(n, FUNCTION_TYPE_RECEIVER)
                if (receiver >= 0) inputs.add(Arg(Variance.INV, typeOf(file, ast.child(receiver, TYPE_REFERENCE), scope)))
                ast.each(ast.child(n, VALUE_PARAMETER_LIST)) { inputs.add(Arg(Variance.INV, typeOf(file, ast.child(it, TYPE_REFERENCE), scope), ast.name(it).ifEmpty { null })) }
                if (inputs.size > MOST_INPUTS) decline("large function type")
                val named = ast.children(ast.child(n, VALUE_PARAMETER_LIST), VALUE_PARAMETER).map { ast.name(it) }.filter { it.isNotEmpty() }
                if (named.toSet().size != named.size) decline("parameter names of a function type")
                val result = typeOf(file, ast.last(n), scope)
                val symbol = library.classOrNull((if (suspends) "kotlin/coroutines/SuspendFunction" else "kotlin/Function") + inputs.size)!!
                return ClassType(symbol, inputs + Arg(Variance.INV, result), false, receiver >= 0, contexts = contexts)
            }
            INTERSECTION_TYPE -> {
                val left = typeOf(file, n + 1, scope)
                val right = typeOf(file, ast.last(n), scope)
                if (left !is ParamType || left.nullable || left.definite || right != Builtins.any || left.param.bounds.any { !admitsNull(it) }) decline("intersection type")
                return definite(left)
            }
            else -> decline("type ${kindNames[ast.kind(n)]}")
        }
    }

    /** The class, alias or type parameter that a type names, without its arguments. */
    fun named(file: SourceFile, n: Int, scope: Scope): Any? = named(file.ast, chain(file.ast, n), scope)

    /** The parts of a type with dots in its name, outermost first. */
    private fun chain(ast: Ast, n: Int): List<Int> {
        val names = ArrayList<Int>()
        var level = n
        while (level >= 0) {
            names.add(0, level)
            level = ast.child(level, USER_TYPE)
        }
        return names
    }

    /** The first name can mean something in several scopes. The closest one where the others follow counts. */
    private fun named(ast: Ast, names: List<Int>, scope: Scope): Any? {
        fun name(i: Int) = ast.name(ast.child(names[i], REFERENCE_EXPRESSION))
        fun inside(outer: Any?, from: Int): Any? {
            var found = outer
            for (i in from until names.size) found = when (found) {
                is AliasSymbol -> decline("qualified type")
                is ClassSymbol -> found.classifier(name(i))
                else -> return null
            }
            return found
        }
        var s: Scope? = scope
        while (s != null) {
            inside(s.classifier(name(0)), 1)?.let { return it }
            s = s.parent
        }
        if (names.size == 1) return null
        var pack = name(0)
        var at = 1
        while (at < names.lastIndex && classifier(pack, name(at)) == null) pack += "/" + name(at++)
        return inside(classifier(pack, name(at)), at + 1)
    }

    private fun userType(file: SourceFile, n: Int, scope: Scope): Type {
        val ast = file.ast
        val names = chain(ast, n)
        val found = named(ast, names, scope) ?: decline("unresolved type: ${ast.name(ast.child(names.last(), REFERENCE_EXPRESSION))}")
        written(ast, names, found)
        // Own arguments come first, then those of the outer classes.
        val args = ArrayList<Arg>()
        for (i in names.lastIndex downTo 0) for (p in ast.children(ast.child(names[i], TYPE_ARGUMENT_LIST), TYPE_PROJECTION)) args.add(projection(file, p, scope))
        return instantiate(found, args, scope, file).also { if (it.hasEmptyArray()) decline("array of Nothing"); mentioned(file, n, found, it) }
    }

    /** Every part of a name has as many arguments as its class has parameters of its own, and only an inner class can follow one with arguments. */
    private fun written(ast: Ast, names: List<Int>, found: Any) {
        var c = found as? ClassSymbol
        for (i in names.lastIndex downTo 0) {
            val count = ast.child(names[i], TYPE_ARGUMENT_LIST).let { if (it < 0) 0 else ast.children(it, TYPE_PROJECTION).size }
            if (count > 0 && (i < names.lastIndex || c != null)) {
                if (c == null || count != c.params.size - (if (c.inner) c.outer!!.params.size else 0)) decline("type argument count")
            }
            c = c?.let { if (it.inner) it.outer else null }
        }
    }

    private fun mentioned(file: SourceFile, n: Int, found: Any, type: Type) {
        val ast = file.ast
        val needed = if (found is AliasSymbol) found.optIn + ArrayList<String>().also { markers(type, it) } else (found as? ClassSymbol)?.optIn.orEmpty()
        if (needed.isNotEmpty()) checkUse(file, n, Needs(emptyList(), needed))
        val c = type.classType?.symbol
        if (c?.kind == ClassKind.ANNOTATION && (c.id == "kotlin/OptIn" || c.id == "kotlin/RequiresOptIn" || c.optionalTargets != null || markerLevel(c) != null) && ast.kind(ast.parent(ast.parent(ast.parent(n)))) != ANNOTATION_ENTRY) decline("annotation class that can only annotate")
    }

    private fun projection(file: SourceFile, p: Int, scope: Scope): Arg {
        val ast = file.ast
        if (ast.has(p, MUL)) return Arg(Variance.STAR, Builtins.anyOrNull)
        val modifiers = ast.child(p, MODIFIER_LIST)
        if (modifiers >= 0 && ast.first(modifiers) != ast.last(modifiers)) decline("projection modifiers")
        val type = typeOf(file, ast.child(p, TYPE_REFERENCE), scope)
        return Arg(if (ast.has(modifiers, KW_IN)) Variance.IN else if (ast.has(modifiers, KW_OUT)) Variance.OUT else Variance.INV, type)
    }

    fun instantiate(found: Any, args: List<Arg>, scope: Scope, file: SourceFile): Type = when (found) {
        is TypeParam -> if (args.isEmpty()) found.type else decline("type parameter with arguments")
        is AliasSymbol -> {
            if (!visible(found, scope, file)) decline("invisible type")
            if (args.size != found.params.size) decline("type argument count")
            val target = if (args.all { it.variance == Variance.INV }) Subst.of(found.params, args.map { it.type })(found.target) else project(found.target, found.params.zip(args).toMap())
            // The alias of the alias is no longer of interest.
            if (target is ClassType) ClassType(target.symbol, target.args, target.nullable, target.ext, Written(found, args, false, target.notes), target.contexts) else target
        }
        is ClassSymbol -> {
            if (!visible(found, scope, file)) decline("invisible type")
            var full = args
            if (args.size < found.params.size && found.inner) {
                full = args + (generateSequence(found.outer) { if (it.inner) it.outer else null }.firstNotNullOfOrNull { outer -> if (args.size + outer.params.size == found.params.size) argumentsWithin(outer, scope) else null } ?: decline("type argument count"))
            }
            if (full.size != found.params.size) decline("type argument count")
            for (i in full.indices) checkProjection(found.params[i], full[i])
            if (full.isEmpty()) found.plain(false) else ClassType(found, full, false)
        }
        else -> decline("classifier")
    }

    private fun checkProjection(p: TypeParam, a: Arg) {
        if (a.variance == Variance.IN && p.variance == Variance.OUT || a.variance == Variance.OUT && p.variance == Variance.IN) decline("conflicting projection")
    }

    /** What an alias stands for whose arguments are projections. Its parameters have to be type arguments then. */
    private fun project(t: Type, given: Map<TypeParam, Arg>): Type = when (t) {
        is ClassType -> if (t.args.isEmpty()) t else ClassType(t.symbol, t.args.mapIndexed { i, a ->
            val p = (a.type as? ParamType)?.takeIf { a.variance != Variance.STAR && it.param in given }
            val g = p?.let { given.getValue(it.param) }
            when {
                a.variance == Variance.STAR -> a
                g == null -> Arg(a.variance, project(a.type, given), a.name)
                p.definite || p.nullable && g.variance == Variance.STAR -> decline("projection in alias")
                g.variance == Variance.STAR -> g
                g.variance == Variance.INV || g.variance == a.variance -> Arg(a.variance, g.type.let { if (p.nullable) it.with(true) else it }, a.name)
                a.variance == Variance.INV -> Arg(g.variance, g.type.let { if (p.nullable) it.with(true) else it }, a.name)
                else -> decline("projection in alias")
            }.also { checkProjection(t.symbol.params[i], it) }
        }, t.nullable, t.ext, t.written, t.contexts)
        is ParamType -> if (t.param in given) decline("projection in alias") else t
        else -> decline("projection in alias")
    }

    /** The type arguments that a class has where it is around the code or a superclass of the innermost class there. */
    private fun argumentsWithin(outer: ClassSymbol, scope: Scope): List<Arg>? {
        var s: Scope? = scope
        var inside = false
        while (s != null) {
            if (s is ClassScope) {
                s.symbol.ancestry[outer]?.let { return if (s.static || inside && s.symbol !== outer) null else if (s.symbol === outer) outer.self.args else it.args }
                inside = true
            }
            s = s.parent
        }
        return null
    }

    private val befriended = ConcurrentHashMap<String, Boolean>()

    /** Whether a class file belongs to a module that shares its internal declarations with this one. */
    private fun isFriend(name: String): Boolean = options.friends.isNotEmpty() && befriended.getOrPut(name) { library.path.home("$name.class") in options.friends }

    /** Whether the declaration is in this module or in a friend. */
    fun isOwn(c: ClassSymbol): Boolean = c is SourceClass || c is JavaClass && c.fromSource || (c.origin == Origin.KOTLIN || c.origin == Origin.JAVA) && isFriend(c.jvmName)
    fun isOwn(s: CallableSymbol): Boolean = s.origin == Origin.SOURCE || s.owner?.let { isOwn(it) } ?: (s.origin == Origin.KOTLIN && isFriend(s.jvmOwner))

    /** Whether code in [scope] may name the class. */
    fun visible(c: ClassSymbol, scope: Scope, file: SourceFile): Boolean = when (c.visibility) {
        Visibility.PRIVATE -> if (c.outer == null) c is SourceClass && c.file === file else enclosing(scope).any { it === c.outer || outermost(it) === outermost(c) && inside(it, c.outer!!.sharer) }
        Visibility.PROTECTED -> enclosing(scope).any { it.ancestry.containsKey(c.outer!!) }
        Visibility.INTERNAL -> isOwn(c)
        Visibility.PACKAGE -> c.pack == file.pack
        else -> c.outer == null || visible(c.outer!!, scope, file)
    }

    fun visible(a: AliasSymbol, scope: Scope, file: SourceFile): Boolean {
        val owner = a.owner
        return when (a.visibility) {
            Visibility.PUBLIC -> true
            Visibility.INTERNAL -> a.file != null || options.friends.isNotEmpty() && decline("internal alias of another module")
            Visibility.PRIVATE -> if (owner == null) a.file === file else enclosing(scope).any { it === owner || outermost(it) === outermost(owner) && inside(it, owner.sharer) }
            Visibility.PROTECTED -> enclosing(scope).any { owner!! in it.ancestry }
            else -> false
        } && (owner == null || visible(owner, scope, file))
    }

    fun alias(file: SourceFile, n: Int, prefix: String, scope: Scope): AliasSymbol {
        val params = typeParams(file, n, scope)
        val inner = if (params.isEmpty()) scope else ParamScope(params, scope)
        if (fragment == null && file.ast.modifier(n, KW_ACTUAL)) decline("expect or actual")
        return AliasSymbol(prefix + file.ast.name(n), params) { typeOf(file, file.ast.child(n, TYPE_REFERENCE), inner) }.also {
            it.visibility = visibility(file.ast, n)
            it.file = file
            it.node = n
            it.needs = { markers(file, n, scope) }
            it.marks = { scopeMarkers(file, n, scope) }
        }
    }

    private fun outermost(c: ClassSymbol): ClassSymbol = c.outer?.let { outermost(it) } ?: c
    private fun inside(c: ClassSymbol, outer: ClassSymbol): Boolean = c === outer || c.outer?.let { inside(it, outer) } ?: false

    fun enclosing(scope: Scope): List<ClassSymbol> {
        val result = ArrayList<ClassSymbol>()
        var s: Scope? = scope
        while (s != null) {
            if (s is ClassScope) {
                result.add(s.symbol)
                s.symbol.companion?.let { result.add(it) }
            }
            s = s.parent
        }
        return result
    }

    fun typeParams(file: SourceFile, n: Int, scope: Scope): List<TypeParam> {
        val ast = file.ast
        val nodes = ast.children(ast.child(n, TYPE_PARAMETER_LIST), TYPE_PARAMETER)
        if (nodes.isEmpty()) return emptyList()
        val params = nodes.map {
            val variance = if (ast.modifier(it, KW_IN)) Variance.IN else if (ast.modifier(it, KW_OUT)) Variance.OUT else Variance.INV
            var modifiers = 0
            ast.each(ast.child(it, MODIFIER_LIST)) { m -> if (ast.kind(m) == ANNOTATION_ENTRY) { if (annotationName(ast, m) != "Suppress") decline("type parameter annotation") } else if (++modifiers > 1 || ast.kind(m) != (if (ast.kind(n) == CLASS) KW_IN else KW_REIFIED) && (ast.kind(n) != CLASS || ast.kind(m) != KW_OUT)) decline("type parameter modifier") }
            if (ast.name(it).let { name -> (name in required || name in known) && ast.annotations.any { a -> annotationName(ast, a) == name } }) decline("annotation name taken")
            TypeParam(ast.name(it), variance, ast.modifier(it, KW_REIFIED))
        }
        if (params.mapTo(HashSet()) { it.name }.size != params.size) decline("redeclaration")
        val inner = ParamScope(params, scope)
        val constraints = ast.children(ast.child(n, TYPE_CONSTRAINT_LIST), TYPE_CONSTRAINT)
        if (constraints.any { c -> (c until ast.next(c)).any { ast.kind(it) == ANNOTATION_ENTRY } }) decline("annotation of a bound")
        for ((i, p) in params.withIndex()) {
            p.bounded = ast.has(nodes[i], TYPE_REFERENCE) || constraints.any { ast.name(ast.child(it, REFERENCE_EXPRESSION)) == p.name }
            p.boundsBy {
                val bounds = ArrayList<Type>()
                ast.child(nodes[i], TYPE_REFERENCE).let { if (it >= 0) bounds.add(typeOf(file, it, inner)) }
                for (c in constraints) if (ast.name(ast.child(c, REFERENCE_EXPRESSION)) == p.name) bounds.add(typeOf(file, ast.child(c, TYPE_REFERENCE), inner))
                checkBounds(bounds)
                if (bounds.any { it is ParamType && it.param === p }) decline("cyclic bound")
                bounds.ifEmpty { listOf(Builtins.anyOrNull) }
            }
        }
        for (c in constraints) if (params.none { it.name == ast.name(ast.child(c, REFERENCE_EXPRESSION)) }) decline("foreign constraint")
        return params
    }

    // ---- declarations ----

    fun visibility(ast: Ast, n: Int): Visibility {
        val m = ast.child(n, MODIFIER_LIST)
        if (m < 0) return Visibility.PUBLIC
        return when {
            ast.has(m, KW_PRIVATE) -> Visibility.PRIVATE
            ast.has(m, KW_PROTECTED) -> Visibility.PROTECTED
            ast.has(m, KW_INTERNAL) -> Visibility.INTERNAL
            else -> Visibility.PUBLIC
        }
    }

    private fun explicitVisibility(ast: Ast, n: Int): Boolean {
        val m = ast.child(n, MODIFIER_LIST)
        return m >= 0 && (ast.has(m, KW_PRIVATE) || ast.has(m, KW_PROTECTED) || ast.has(m, KW_INTERNAL) || ast.has(m, KW_PUBLIC))
    }

    fun modality(ast: Ast, n: Int, owner: SourceClass?, hasBody: Boolean): Modality {
        val m = ast.child(n, MODIFIER_LIST)
        return when {
            ast.has(m, KW_FINAL) || owner == null -> Modality.FINAL
            ast.has(m, KW_ABSTRACT) -> Modality.ABSTRACT
            ast.has(m, KW_PRIVATE) -> Modality.FINAL
            owner.kind == ClassKind.INTERFACE -> if (hasBody || owner.isExpect && ast.has(m, KW_OPEN)) Modality.OPEN else Modality.ABSTRACT
            ast.has(m, KW_OPEN) || ast.has(m, KW_OVERRIDE) -> Modality.OPEN
            else -> Modality.FINAL
        }
    }

    private fun checkModifiers(ast: Ast, n: Int) {
        ast.each(ast.child(n, MODIFIER_LIST)) {
            when (ast.kind(it)) {
                KW_SUSPEND -> if (ast.kind(n) != FUNCTION) decline("suspend modifier")
                KW_EXPECT -> if (fragment == null || ast.kind(ast.parent(n)) == CLASS_BODY) decline("expect or actual")
                KW_ACTUAL -> if (fragment == null) decline("expect or actual")
                KW_EXTERNAL -> if (ast.kind(n) != FUNCTION) decline("external")
                CONTEXT_PARAMETER_LIST -> if (ast.kind(n) != FUNCTION && ast.kind(n) != PROPERTY) decline("context parameters")
                CONTEXT_RECEIVER_LIST -> decline("context receivers")
                KW_COMPANION -> if (ast.kind(n) != OBJECT_DECLARATION) decline("companion member")
            }
        }
    }

    /** The context parameters of a declaration. */
    private fun contexts(file: SourceFile, n: Int, scope: Scope): List<Param> {
        val ast = file.ast
        val lists = ast.children(ast.child(n, MODIFIER_LIST), CONTEXT_PARAMETER_LIST)
        if (lists.isEmpty()) return emptyList()
        if (lists.size > 1) decline("several context lists")
        return ast.children(lists[0], VALUE_PARAMETER).map {
            if (ast.name(it).isEmpty() || ast.has(it, MODIFIER_LIST) || ast.has(it, EQ) || ast.has(it, KW_VAL) || ast.has(it, KW_VAR)) decline("form of a context parameter")
            param(file, it, scope).also { p -> contextual(p.type) }
        }.also { if (it.isEmpty() || ast.has(lists[0], CONTEXT_RECEIVER)) decline("form of a context list") }
    }

    private fun contextual(t: Type) { if (t.isClass("kotlin/coroutines/CoroutineContext")) decline("coroutine context as a context parameter") }

    /** The declared type of a function or property. Only an alias of `Nothing` cannot be one. */
    fun declaredType(file: SourceFile, n: Int, scope: Scope): Type = typeOf(file, n, scope).also {
        if (it is ClassType && it.symbol === Builtins.nothing.symbol && !it.nullable && file.ast.raw(n).substringAfterLast('.').trim() != "Nothing") decline("alias of Nothing")
    }

    private fun param(file: SourceFile, n: Int, scope: Scope): Param {
        val ast = file.ast
        val type = typeOf(file, ast.child(n, TYPE_REFERENCE), scope)
        val vararg = ast.modifier(n, KW_VARARG)
        val whole = if (!vararg) type else arrayOf(type)
        return Param(ast.name(n), whole, ast.has(n, EQ), if (vararg) type else null, ast.modifier(n, KW_CROSSINLINE), ast.modifier(n, KW_NOINLINE)).also {
            it.node = n
            if (library.composes) it.silent = ast.children(ast.child(ast.child(n, TYPE_REFERENCE), MODIFIER_LIST), ANNOTATION_ENTRY).any { a -> annotationClass(file, a, scope)?.id == SILENT }
        }
    }

    fun arrayOf(element: Type): Type {
        if (element is ClassType && !element.nullable && (element.symbol.id in primitives || element.symbol.id in unsignedIntegers)) return library.classOrNull(element.symbol.id + "Array")!!.plain(false)
        return Builtins.array(element, Variance.OUT)
    }

    /** Annotations with a meaning the compiler has to give them, or none at run time. Others need output it does not write. */
    fun checkAnnotation(ast: Ast, n: Int): String = annotationName(ast, n).also {
        if (it == "Deprecated") deprecation(ast, n)
        if (it == "Suppress") for (a in ast.children(ast.child(n, VALUE_ARGUMENT_LIST), VALUE_ARGUMENT)) if (!plainText(ast, ast.last(a))) decline("annotation argument")
        if (it == "JvmName") stringArgument(ast, n).let { name -> if (name.isNullOrEmpty() || name.any { c -> c in ".;[]/<>:\\" }) decline("illegal JVM name") }
    }

    /** Checks where `@Deprecated` stands. A level other than the default changes how uses resolve, so that only some declarations can have it. */
    private fun deprecation(ast: Ast, n: Int) {
        val of = ast.parent(ast.parent(n))
        // On a parameter that declares a property, it is about the property.
        val on = if (ast.kind(of) == VALUE_PARAMETER && (ast.has(of, KW_VAL) || ast.has(of, KW_VAR))) PROPERTY else ast.kind(of)
        val fine = when (deprecationLevel(ast, n)) {
            "ERROR" -> on in setOf(FUNCTION, PROPERTY, CLASS, OBJECT_DECLARATION, ENUM_ENTRY, PRIMARY_CONSTRUCTOR, SECONDARY_CONSTRUCTOR, PROPERTY_ACCESSOR)
            "HIDDEN" -> on in setOf(FUNCTION, PROPERTY, CLASS, OBJECT_DECLARATION, SECONDARY_CONSTRUCTOR) && !ast.has(n, ANNOTATION_TARGET)
            else -> true
        }
        if (!fine) decline("deprecation")
    }

    /** The level of a `@Deprecated` annotation. It has to be known before names resolve. What the names mean is checked with the other arguments. */
    fun deprecationLevel(ast: Ast, n: Int): String {
        for ((i, a) in ast.children(ast.child(n, VALUE_ARGUMENT_LIST), VALUE_ARGUMENT).withIndex()) {
            val name = ast.child(a, VALUE_ARGUMENT_NAME).let { if (it < 0) null else ast.name(ast.last(it)) }
            if (ast.has(a, MUL)) decline("deprecation")
            if (if (name == null) i != 2 else name != "level") continue
            var e = ast.last(a)
            if (ast.kind(e) == DOT_QUALIFIED_EXPRESSION) e = ast.last(e)
            return (if (ast.kind(e) == REFERENCE_EXPRESSION) ast.name(e) else "").takeIf { it == "WARNING" || it == "ERROR" || it == "HIDDEN" } ?: decline("deprecation")
        }
        return "WARNING"
    }

    private fun plainText(ast: Ast, n: Int): Boolean {
        if (ast.kind(n) != STRING_TEMPLATE) return false
        ast.each(n) { if (ast.kind(it) != LITERAL_STRING_TEMPLATE_ENTRY && ast.kind(it) != ESCAPE_STRING_TEMPLATE_ENTRY) return false }
        return true
    }

    /** The annotations of the declaration itself that go by a name the compiler knows. The others are resolved later. */
    fun annotations(ast: Ast, n: Int): Map<String, Int> {
        val list = ast.child(n, MODIFIER_LIST)
        if (list < 0 || !ast.has(list, ANNOTATION_ENTRY)) return emptyMap()
        val result = LinkedHashMap<String, Int>()
        for (a in ast.children(list, ANNOTATION_ENTRY)) {
            val name = annotationName(ast, a)
            if (name in ignoredAnnotations || name in jvmAnnotations) if (!ast.has(a, ANNOTATION_TARGET) || name == "Deprecated" && site(ast, a) == "all") result[checkAnnotation(ast, a)] = a
        }
        return result
    }

    private fun hides(ast: Ast, notes: Map<String, Int>) = notes["Deprecated"].let { it != null && deprecationLevel(ast, it) == "HIDDEN" }

    fun hidden(ast: Ast, n: Int): Boolean = hides(ast, annotations(ast, n))

    /** The annotations that the class file and the metadata keep. */
    private fun notes(ast: Ast, n: Int): List<Note> = annotations(ast, n).mapNotNull { (name, a) -> note(ast, name, a) }

    fun note(ast: Ast, name: String, a: Int): Note? = when (name) {
        "Deprecated" -> Note("kotlin/Deprecated", true, listOf("level" to EntryValue(library.classOrNull("kotlin/DeprecationLevel")!!, deprecationLevel(ast, a))))
        "JvmName" -> Note("kotlin/jvm/JvmName", false, arguments(ast, a, listOf("name")))
        "JvmStatic" -> Note("kotlin/jvm/JvmStatic", true, emptyList())
        "JvmOverloads" -> Note("kotlin/jvm/JvmOverloads", false, emptyList())
        else -> null
    }

    private fun arguments(ast: Ast, n: Int, names: List<String>): List<Pair<String, Any>> =
        ast.children(ast.child(n, VALUE_ARGUMENT_LIST), VALUE_ARGUMENT).mapIndexed { i, a ->
            val given = ast.child(a, VALUE_ARGUMENT_NAME)
            (if (given < 0) names[i] else ast.name(ast.last(given))) to text(ast, ast.last(a))
        }

    private fun text(ast: Ast, n: Int): String = buildString {
        ast.each(n) { if (ast.kind(it) == LITERAL_STRING_TEMPLATE_ENTRY) append(ast.raw(it)) else append(escape(ast.raw(it))) }
    }

    /** The types that a method throws are resolved later. */
    fun traits(names: Collection<String>): Traits? {
        if ("JvmStatic" !in names && "JvmOverloads" !in names && "Synchronized" !in names && "Throws" !in names && "JvmSynthetic" !in names) return null
        return Traits().also { it.static = "JvmStatic" in names; it.overloads = "JvmOverloads" in names; it.synchronized = "Synchronized" in names; it.synthetic = "JvmSynthetic" in names }
    }

    /** The annotations of an accessor, which can stand at the property as well. */
    /** What `@JvmName` calls an accessor. */
    fun givenName(p: PropertySymbol, setter: Boolean): String? = accessorAnnotations(p, setter)["JvmName"]?.let { stringArgument(p.file!!.ast, it) ?: decline("JvmName argument") }

    private fun accessorAnnotations(p: PropertySymbol, setter: Boolean): Map<String, Int> {
        val ast = p.file!!.ast
        val result = LinkedHashMap<String, Int>()
        val own = if (setter) p.setterNode else p.getterNode
        if (own >= 0) result.putAll(annotations(ast, own))
        val list = if (p.node >= 0) ast.child(p.node, MODIFIER_LIST) else -1
        if (list >= 0 && ast.has(list, ANNOTATION_ENTRY)) for (a in ast.children(list, ANNOTATION_ENTRY)) {
            val name = annotationName(ast, a)
            val site = site(ast, a)
            if (name in jvmAnnotations && (site == (if (setter) "set" else "get") || site == null && name == "JvmStatic")) result[checkAnnotation(ast, a)] = a
        }
        return result
    }

    fun annotate(p: PropertySymbol, ast: Ast, n: Int) {
        val all = annotations(ast, n)
        p.jvmField = "JvmField" in all
        p.notes = notes(ast, n)
    }

    fun function(file: SourceFile, n: Int, owner: SourceClass?, scope: Scope): FunctionSymbol {
        val ast = file.ast
        checkModifiers(ast, n)
        val f = FunctionSymbol(ast.name(n))
        f.file = file
        f.node = n
        f.owner = owner
        f.pack = file.pack
        f.typeParams = typeParams(file, n, scope).onEach { it.owner = f }
        val inner = if (f.typeParams.isEmpty()) scope else ParamScope(f.typeParams, scope)
        val list = ast.child(n, VALUE_PARAMETER_LIST)
        var result = -1
        ast.each(n) {
            if (ast.kind(it) == TYPE_REFERENCE) {
                if (it < list) f.receiver = typeOf(file, it, inner) else result = it
            }
        }
        val contexts = contexts(file, n, inner)
        f.contexts = contexts.size
        f.params = contexts + ast.children(list, VALUE_PARAMETER).map { param(file, it, inner) }
        val names = f.params.map { it.name }.filter { it != "_" }
        if (names.toSet().size != names.size) decline("redeclaration")
        if (f.params.count { it.vararg != null } > 1) decline("several varargs")
        val body = ast.child(n, BLOCK)
        val hasBody = body >= 0 || ast.has(n, EQ)
        if (contractCall(ast, body) >= 0) f.contracted = lazy(LazyThreadSafetyMode.PUBLICATION) { file.bodies.contract(f) }
        f.isOverride = ast.modifier(n, KW_OVERRIDE)
        f.isExpect = owner?.isExpect ?: ast.modifier(n, KW_EXPECT)
        f.isActual = ast.modifier(n, KW_ACTUAL)
        f.visibility = visibility(ast, n)
        f.modality = modality(ast, n, owner, hasBody)
        f.isOperator = ast.modifier(n, KW_OPERATOR)
        f.isInfix = ast.modifier(n, KW_INFIX)
        f.isInline = ast.modifier(n, KW_INLINE)
        f.isTailrec = ast.modifier(n, KW_TAILREC)
        f.isSuspend = ast.modifier(n, KW_SUSPEND)
        f.isExternal = ast.modifier(n, KW_EXTERNAL)
        f.jvmOwner = owner?.jvmName ?: file.multifile?.takeIf { f.visibility != Visibility.PRIVATE } ?: file.facade
        f.notes = notes(ast, n)
        val notes = annotations(ast, n)
        f.hidden = hides(ast, notes)
        notes["JvmName"]?.let { f.jvmName = stringArgument(ast, it) ?: decline("JvmName argument"); f.explicitName = true }
        f.traits = traits(notes.keys)
        when {
            result >= 0 -> f.result = declaredType(file, result, inner)
            body >= 0 || !hasBody -> f.result = Builtins.unit
            else -> f.infer { file.bodies.inferResult(f) }
        }
        f.scope = inner
        if (f.isOverride && owner != null) inheritFlags(f, owner, ast, n)
        f.published = published(file, n, scope)
        if (library.composes) f.composition = composition(file, ast.children(ast.child(n, MODIFIER_LIST), ANNOTATION_ENTRY), scope)
        if (f.visibility == Visibility.INTERNAL && owner != null && "JvmName" !in notes && !f.published) f.jvmName = f.name + "\$" + sanitize(name)
        return f
    }

    /** What the annotations of a declaration tell the Compose plugin, null if they do not make it composable. */
    private fun composition(file: SourceFile, entries: List<Int>, scope: Scope): Composition? =
        if (entries.isEmpty()) null else Composition.of(entries.mapNotNullTo(HashSet()) { annotationClass(file, it, scope)?.id })

    private fun inheritFlags(f: FunctionSymbol, owner: SourceClass, ast: Ast, n: Int) {
        for (parent in owner.supertypes) for (m in parent.symbol.allFunctions(f.name)) {
            if (!overrides(f, Subst.NONE, m.symbol, substOf(parent).let { s -> substOf(s(m.owner) as ClassType) })) continue
            f.isOperator = f.isOperator || m.symbol.isOperator
            f.isInfix = f.isInfix || m.symbol.isInfix
            if (!explicitVisibility(ast, n)) f.visibility = m.symbol.visibility
            // An internal member has a mangled name, which an override that others can see does not take.
            val widened = m.symbol.visibility == Visibility.INTERNAL && f.visibility != Visibility.INTERNAL
            if (!widened && (m.symbol.origin != Origin.JAVA || m.symbol.jvmName != f.name)) f.jvmName = m.symbol.jvmName
        }
    }

    fun property(file: SourceFile, n: Int, owner: SourceClass?, scope: Scope): PropertySymbol {
        val ast = file.ast
        checkModifiers(ast, n)
        val p = PropertySymbol(ast.name(n))
        p.file = file
        p.node = n
        p.owner = owner
        p.pack = file.pack
        p.typeParams = typeParams(file, n, scope).onEach { it.owner = p }
        val inner = if (p.typeParams.isEmpty()) scope else ParamScope(p.typeParams, scope)
        p.scope = inner
        val name = ast.child(n, IDENTIFIER)
        val colon = ast.child(n, COLON)
        var declared = -1
        // The receiver precedes the name. The declared type follows the colon.
        ast.each(n) { if (ast.kind(it) == TYPE_REFERENCE) if (it < name) p.receiver = typeOf(file, it, inner) else if (it > colon && colon >= 0) declared = it }
        p.contextParams = contexts(file, n, inner)
        p.isVar = ast.has(n, KW_VAR)
        p.isConst = ast.modifier(n, KW_CONST)
        p.isLateinit = ast.modifier(n, KW_LATEINIT)
        p.isOverride = ast.modifier(n, KW_OVERRIDE)
        p.isExpect = owner?.isExpect ?: ast.modifier(n, KW_EXPECT)
        p.isActual = ast.modifier(n, KW_ACTUAL)
        val delegate = ast.child(n, PROPERTY_DELEGATE)
        val accessors = ast.children(n, PROPERTY_ACCESSOR)
        val getter = accessors.find { ast.has(it, KW_GET) } ?: -1
        val setter = accessors.find { ast.has(it, KW_SET) } ?: -1
        fun hasBody(a: Int) = a >= 0 && (ast.has(a, BLOCK) || ast.has(a, EQ))
        p.delegated = delegate >= 0
        p.customGetter = hasBody(getter)
        if (hasBody(setter)) p.customSetter = ast.name(ast.child(ast.child(setter, VALUE_PARAMETER_LIST), VALUE_PARAMETER))
        p.visibility = visibility(ast, n)
        val initialized = ast.has(n, EQ)
        p.modality = modality(ast, n, owner, p.customGetter || hasBody(setter) || p.delegated)
        p.setterVisibility = if (setter >= 0 && explicitVisibility(ast, setter)) visibility(ast, setter) else p.visibility
        accessors.forEach { checkModifiers(ast, it) }
        p.isInline = ast.modifier(n, KW_INLINE) || getter >= 0 && ast.modifier(getter, KW_INLINE)
        p.setterInline = p.isVar && ast.modifier(n, KW_INLINE) || setter >= 0 && ast.modifier(setter, KW_INLINE)
        p.explicitField = ast.has(n, BACKING_FIELD)
        val notes = annotations(ast, n)
        p.hidden = hides(ast, notes)
        if ("JvmName" in notes) decline("JVM annotation")
        annotate(p, ast, n)
        // An extension has no field, and a getter that gives the property its type sees none. The name means whatever else has it there.
        val extends = p.receiver != null
        val elsewhere = extends || !initialized && !ast.has(n, TYPE_REFERENCE) && getter >= 0 && !ast.has(getter, TYPE_REFERENCE)
        p.hasField = !p.isExpect && !p.delegated && !p.explicitField && p.modality != Modality.ABSTRACT && owner?.kind != ClassKind.INTERFACE &&
            (initialized || !p.customGetter || p.isVar && !hasBody(setter) || mentionsField(ast, getter, elsewhere) || mentionsField(ast, setter, extends))
        if (initialized && p.customGetter && !(p.isVar && !hasBody(setter)) && !mentionsField(ast, getter, elsewhere) && !mentionsField(ast, setter, extends)) decline("initializer without a field")
        p.getterNode = getter
        if (getter >= 0 && contractCall(ast, ast.child(getter, BLOCK)) >= 0) p.contracted = lazy(LazyThreadSafetyMode.PUBLICATION) { file.bodies.contract(p) }
        p.setterNode = setter
        when {
            declared >= 0 -> p.type = declaredType(file, declared, inner)
            getter >= 0 && ast.has(getter, TYPE_REFERENCE) -> p.type = declaredType(file, ast.child(getter, TYPE_REFERENCE), inner)
            initialized || p.delegated || p.customGetter && ast.has(getter, EQ) -> p.infer { file.bodies.inferType(p) }
            else -> decline("property without a type")
        }
        if (p.isOverride && owner != null && !explicitVisibility(ast, n)) {
            for (parent in owner.supertypes) for (m in parent.symbol.allProperties(p.name)) {
                p.visibility = m.symbol.visibility
                if (setter < 0 || !explicitVisibility(ast, setter)) p.setterVisibility = if (m.symbol.isVar) m.symbol.setterVisibility else p.visibility
            }
        }
        if (library.composes) {
            val entries = ast.children(ast.child(n, MODIFIER_LIST), ANNOTATION_ENTRY).filter { site(ast, it) == "get" } + if (getter < 0) emptyList() else ast.children(ast.child(getter, MODIFIER_LIST), ANNOTATION_ENTRY)
            p.composition = composition(file, entries, scope)
        }
        names(p, owner?.jvmName ?: file.facade)
        if (owner == null && p.visibility != Visibility.PRIVATE) p.jvmOwner = file.multifile ?: file.facade
        return p
    }

    private fun mentionsField(ast: Ast, n: Int, elsewhere: Boolean): Boolean {
        if (n < 0) return false
        if (elsewhere) return false
        var found = false
        for (i in n until ast.next(n)) {
            if (ast.kind(i) in named && ast.name(i) == "field") decline("variable with the name of a backing field")
            if (ast.kind(i) != REFERENCE_EXPRESSION || ast.name(i) != "field") continue
            val parent = ast.parent(i)
            if (ast.kind(parent) in selections && ast.first(parent) != i || ast.kind(parent) == VALUE_ARGUMENT_NAME) continue
            // An accessor of another property inside has a field of its own.
            if (generateSequence(parent) { ast.parent(it) }.first { ast.kind(it) == PROPERTY_ACCESSOR || it <= n } == n) found = true
        }
        return found
    }

    /** Fills in the accessor and field names of a source property. */
    fun names(p: PropertySymbol, holder: String) {
        val owner = p.owner as SourceClass?
        p.jvmOwner = holder
        p.published = published(p.file!!, p.node, p.scope ?: owner!!.outside)
        val suffix = if (p.visibility == Visibility.INTERNAL && owner != null && !p.published) "\$" + sanitize(name) else ""
        val special = if (p.isOverride && owner != null) owner.supertypes.sortedBy { it.symbol.isInterface }.firstNotNullOfOrNull { parent ->
            parent.symbol.allProperties(p.name).firstOrNull()?.symbol?.takeIf { it.origin != Origin.BUILTIN && (it.visibility != Visibility.INTERNAL || p.visibility == Visibility.INTERNAL) }?.getter?.base
        } else null
        fun method(base: String, setter: Boolean): Accessor {
            val notes = accessorAnnotations(p, setter)
            val name = givenName(p, setter)
            val own = if (name == null) accessor(p, base, setter) else Accessor(name, null)
            val part = if (name == null && (if (setter) p.setterVisibility else p.visibility) == Visibility.PRIVATE) p.partSuffix else ""
            return (if (part == "") own else Accessor(own.base, null) { own.name + part }).also { it.traits = traits(notes.keys) }
        }
        val plain = !p.customGetter && p.visibility == Visibility.PRIVATE && !p.delegated && p.hasField
        if (!p.isConst && !p.jvmField) {
            // Only Java could call the getter of what a value class holds.
            if (!plain && !(p.onValue && p.param != null && p.visibility != Visibility.PUBLIC)) p.getter = method(special ?: if (owner?.record == true) p.name else JvmAbi.getterName(p.name) + suffix, setter = false)
            val setterSuffix = if (p.setterVisibility == Visibility.INTERNAL && owner != null && !p.published) "\$" + sanitize(name) else ""
            if (p.isVar && !(p.setterVisibility == Visibility.PRIVATE && p.setterNode.let { it < 0 || !(p.file!!.ast.has(it, BLOCK) || p.file!!.ast.has(it, EQ)) } && !p.delegated))
                p.setter = method(JvmAbi.setterName(p.name) + setterSuffix, setter = true)
        }
        if (p.hasField) {
            p.fieldName = p.name
            // A companion keeps its state in static fields of the class around it.
            val moved = owner != null && owner.companionObject && (p.jvmField || !owner.outer!!.isInterface)
            p.fieldOwner = if (moved) owner.outer!!.jvmName else holder
            p.fieldStatic = owner == null || owner.isObject
        }
    }
}

private val named = KindSet(VALUE_PARAMETER, PROPERTY, DESTRUCTURING_DECLARATION_ENTRY, FUNCTION, CLASS, OBJECT_DECLARATION)
private val selections = KindSet(DOT_QUALIFIED_EXPRESSION, SAFE_ACCESS_EXPRESSION, CALLABLE_REFERENCE_EXPRESSION)
private val ignoredAnnotations = setOf("Suppress", "OptIn", "UnsafeVariance", "Deprecated")
private val fileSerials = setOf("UseSerializers", "UseContextualSerialization", "ContextualSerialization")
private val jvmAnnotations = setOf("JvmName", "JvmStatic", "JvmField", "JvmOverloads", "Throws", "Synchronized", "Volatile", "Transient", "JvmInline", "JvmRecord", "JvmSynthetic", "JvmMultifileClass")

/** Those that K2 knows by another name too, because it does not look for them before it resolves types. */
private val aliasable = setOf("JvmStatic", "JvmField", "JvmOverloads", "JvmName", "JvmSynthetic")

private val atomicNames = mapOf("load" to "get", "store" to "set", "exchange" to "getAndSet", "compareAndSet" to "compareAndSet", "fetchAndAdd" to "getAndAdd", "addAndFetch" to "addAndGet")

/** The JVM name of a builtin function whose Java counterpart is called something else. */
internal fun builtinName(f: FunctionSymbol): String? = when (f.owner?.id) {
    "kotlin/Number" -> when (f.name) {
        "toInt" -> "intValue"; "toLong" -> "longValue"; "toShort" -> "shortValue"; "toByte" -> "byteValue"
        "toFloat" -> "floatValue"; "toDouble" -> "doubleValue"; "toChar" -> "toChar"
        else -> null
    }
    "kotlin/CharSequence", "kotlin/String" -> if (f.name == "get") "charAt" else null
    "kotlin/collections/MutableList" -> if (f.name == "removeAt") "remove" else null
    else -> if (f.owner?.id?.startsWith("kotlin/concurrent/atomics/") == true) atomicNames[f.name.removeSuffix("At")] else null
}

/** The type of an `is` test. Its arguments must follow from the type of the value, because they are gone at run time. */
internal fun Module.typeOfErased(file: SourceFile, n: Int, scope: Scope, tested: Expr): Type {
    val value = tested.type
    typeWithout(file, n, scope)?.let { return completed(it, tested) }
    val t = typeOf(file, n, scope)
    if (t is ParamType) { if (!t.param.reified) decline("test of an erased type"); return t }
    if (t !is ClassType) decline("test type")
    if (t.args.all { it.variance == Variance.STAR }) return t
    // A value of `MutableList<out Int>` can be a list of a subclass.
    if (value is ClassType && value.args.withIndex().any { (i, v) -> v.variance != Variance.INV && v.variance != Variance.STAR && value.symbol.params[i].variance == Variance.INV }) decline("test of an erased type")
    val infer = Infer()
    val vars = t.symbol.params.map { InferVar(it) }
    val open = ClassType(t.symbol, vars.map { Arg(Variance.INV, it.type) }, false)
    if (!infer.sub(open, value.with(true))) decline("test of an erased type")
    for ((i, v) in vars.withIndex()) if (t.args[i].variance != Variance.INV || infer.solve(v) != t.args[i].type) decline("test of an erased type")
    return t
}

/** The generic class that `is List` or `as List` names without type arguments, or null if the type is complete. */
internal fun Module.typeWithout(file: SourceFile, n: Int, scope: Scope): ClassSymbol? {
    val ast = file.ast
    val nullable = ast.child(n, NULLABLE_TYPE)
    val type = ast.child(if (nullable >= 0) nullable else n, USER_TYPE)
    if (type < 0 || ast.has(n, MODIFIER_LIST) || (type until ast.next(type)).any { ast.kind(it) == TYPE_ARGUMENT_LIST }) return null
    val c = when (val found = named(file, type, scope)) {
        is ClassSymbol -> found
        // `ArrayList` is an alias of the class in Java.
        is AliasSymbol -> found.target.let { t -> if (t is ClassType && !t.nullable && t.args.isNotEmpty() && t.args == found.params.map { Arg(Variance.INV, it.type) }) t.symbol else return null }
        else -> return null
    }
    if (c.params.isEmpty() || c.inner && c.outer!!.params.isNotEmpty()) return null
    if (!visible(c, scope, file)) decline("invisible type")
    checkUse(file, n, Needs(emptyList(), c.optIn))
    return c
}

/** The type of the class whose arguments all follow from those of the value. */
internal fun completed(c: ClassSymbol, e: Expr): ClassType {
    val found = completed(c, e.type)
    // Several types can be known of a variable. They have to agree.
    val declared = if (e is GetLocal) e.local.type else if (e is GetProp) e.declared else if (e is ThisRef) e.owner.self else e.type
    if (e.type != declared && completed(c, declared ?: decline("type argument count")) != found) decline("type argument count")
    return found
}

private fun completed(c: ClassSymbol, value: Type): ClassType {
    val from = (if (value is FlexType) value.lower else value) as? ClassType ?: decline("type argument count")
    val view = if (c === from.symbol) c.self else c.ancestry[from.symbol] ?: decline("type argument count")
    val found = HashMap<TypeParam, Arg>()
    // What an argument says nothing about can still follow from another one.
    fun match(a: Arg, b: Arg) {
        val star = b.variance == Variance.STAR
        val p = a.type
        when {
            a.variance == Variance.STAR || !mentions(p, c) -> return
            a.variance == b.variance && a.variance != Variance.INV -> match(Arg(Variance.INV, p), Arg(Variance.INV, b.type))
            a.variance != Variance.INV -> return
            p.nullable && !star -> if (b.type.nullable) match(Arg(a.variance, p.with(false)), Arg(b.variance, b.type.with(false)))
            p is ParamType && p.param in c.params -> {
                if (p.definite) decline("type argument count")
                if (found.put(p.param, b).let { it != null && it != b }) decline("type argument count")
            }
            // A class of Java hands its type parameter on, with whatever that stands for.
            p is FlexType -> {
                val q = (p.lower as? ParamType)?.takeIf { it.param in c.params && !it.definite && !it.nullable } ?: decline("type argument count")
                if (found.put(q.param, b).let { it != null && it != b }) decline("type argument count")
            }
            b.variance != Variance.INV || b.type.nullable -> return
            p is ClassType -> (b.type as? ClassType)?.takeIf { it.symbol === p.symbol }?.let { t -> for (i in p.args.indices) match(p.args[i], t.args[i]) }
            else -> decline("type argument count")
        }
    }
    for (i in view.args.indices) match(view.args[i], from.args[i])
    return ClassType(c, c.params.map { found[it] ?: decline("type argument count") }, false)
}

private fun mentions(t: Type, c: ClassSymbol): Boolean = t is ParamType && t.param in c.params || t is ClassType && t.args.any { mentions(it.type, c) } || t is FlexType && mentions(t.lower, c)

private fun known(t: ClassType): Boolean = t.args.all { a -> a.variance == Variance.STAR || a.type.let { it is ClassType && known(it) || it is ParamType && it.param.reified } }

/** Resolves a body when a declaration without a type needs it. */
interface BodyInference {
    fun inferResult(f: FunctionSymbol): Type
    fun typeAnnotation(file: SourceFile, n: Int, scope: Scope): TypeAnnotation
    fun inferType(p: PropertySymbol): Type

    /** Whether the body that is being resolved is the one that gives the property its type. */
    fun isInferring(p: PropertySymbol): Boolean
    fun contract(f: FunctionSymbol): Contract
    fun contract(p: PropertySymbol): Contract
}
