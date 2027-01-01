package org.jetbrains.kotlin.direct

import java.lang.invoke.LambdaMetafactory
import org.jetbrains.org.objectweb.asm.FieldVisitor
import org.jetbrains.org.objectweb.asm.Handle
import org.jetbrains.org.objectweb.asm.Label
import org.jetbrains.org.objectweb.asm.MethodVisitor
import org.jetbrains.org.objectweb.asm.Opcodes
import org.jetbrains.org.objectweb.asm.Type as AsmType
import org.jetbrains.org.objectweb.asm.tree.AbstractInsnNode
import org.jetbrains.org.objectweb.asm.tree.ClassNode
import org.jetbrains.org.objectweb.asm.tree.FieldInsnNode
import org.jetbrains.org.objectweb.asm.tree.InsnNode
import org.jetbrains.org.objectweb.asm.tree.MethodInsnNode
import org.jetbrains.org.objectweb.asm.tree.MethodNode
import org.jetbrains.org.objectweb.asm.tree.VarInsnNode

/** The class of the standard library for a reference to a functional interface constructor. */
private const val CREATOR = "FunInterfaceConstructorReference"

/** What the method for function types with many parameters takes and returns. */
internal const val PACKED = "([Ljava/lang/Object;)Ljava/lang/Object;"
private const val STATIC = Opcodes.ACC_STATIC
private const val FINAL = Opcodes.ACC_FINAL

/** The methods of every object that no class can have again. */
private val finals = setOf("getClass()Ljava/lang/Class;", "notify()V", "notifyAll()V", "wait()V", "wait(J)V", "wait(JI)V")
private const val PUBLIC = Opcodes.ACC_PUBLIC
private const val SYNTHETIC = Opcodes.ACC_SYNTHETIC

/**
 * Writes the classes of a module whose files [resolved] have their bodies.
 * Those of one source file are the work of one thread. If there are [before],
 * only the files at the places [outdated] get new ones.
 */
internal class ModuleEmitter(val module: Module, val version: Int, private val resolved: Collection<SourceFile>, private val before: Compiled? = null, private val outdated: Set<Int> = emptySet()) {
    val hierarchy = Hierarchy(module)
    val plans = InlinePlans(module)
    val closures = Closures(plans)
    val serialization: Serialization? = if (module.options.serialization) Serialization(module) else null

    /** The classes of the whole module, known when each has its members. */
    private val gens = LinkedHashMap<String, ClassGen>()
    fun written(name: String): ClassGen? = gens[name]

    /** The names of the classes that stay as they are. */
    private val kept = HashSet<String>().apply { if (before != null) module.files.forEachIndexed { i, file -> if (i !in outdated) addAll(before.known.getValue(file.ast.file).classes) } }

    /** The declarations of a class that stays as it is, or null for any other. */
    fun kept(name: String): ClassFile? = if (name in kept) before!!.header(name) else null

    /** The next compilation with the same [key] can take over what it does not change. */
    fun emit(crew: Crew, key: Any?, inquiries: Inquiries?): Compiled {
        if (module.options.compose) compose(module, resolved, crew)
        for (file in module.files) {
            for (f in file.functions) if (f.isInline) plans.analyze(f)
            file.properties.forEach(plans::analyze)
            if (file.isFacade) renameFields(file.facade, file.properties)
        }
        for (c in module.allClasses() + module.localClasses.flatMap { it.within }) {
            header(c)
            for (k in listOf(c) + c.entryClasses.values) renameFields(k.jvmName, listOfNotNull(k, (k.companion as SourceClass?)?.takeIf { it.movesFields }).flatMap { it.allDeclaredProperties })
            for (f in c.allDeclaredFunctions) if (f.isInline) plans.analyze(f)
            c.allDeclaredProperties.forEach(plans::analyze)
        }
        closures.run(resolved)
        val parts = crew.map(if (before == null) module.files else module.files.filterIndexed { i, _ -> i in outdated }, { it.ast.size }) { FileEmitter(this, it).also(FileEmitter::write) }
        for (part in parts) for (gen in part.gens.values) if (gen.name in kept || gens.put(gen.name, gen) != null) decline("two classes with one name")
        // Several files can ask for the same accessor.
        val asked = parts.flatMapTo(LinkedHashSet()) { part -> part.asked.map { (what, name) -> what to name } }
        for ((what, name) in asked) (gens[what.first] ?: decline("accessor in a missing class")).accessor(name, what.second)
        for (part in parts) for ((what, _) in part.asked) part.expand(gens.getValue(what.first).file)
        for (gen in gens.values) gen.openUp()
        val done = HashMap<String, ByteArray>()
        val waiting = parts.flatMap { it.waiting }.associateByTo(LinkedHashMap()) { it.gen.name }
        fun fill(c: Waiting) {
            c.part.fill(c) { name ->
                done.getOrPut(name) {
                    waiting.remove(name)?.let(::fill)
                    gens[name]?.finish() ?: if (name in kept) before!!.classes.getValue("$name.class") else decline("class of an inline function is missing")
                }
            }
        }
        while (waiting.isNotEmpty()) fill(waiting.remove(waiting.keys.first())!!)
        for (part in parts) for (gen in part.gens.values) if (gens.putIfAbsent(gen.name, gen) == null && gen.name in kept) decline("two classes with one name")
        val all = gens.values.toList()
        if (version < Opcodes.V11) all.forEach(::checkAccess)
        val result = LinkedHashMap<String, ByteArray>()
        for (name in kept) result["$name.class"] = before!!.classes.getValue("$name.class")
        val hidden = all.any { Parentheses.isHidden(it.name) }
        if (hidden && module.files.any { Parentheses.isHidden(it.ast.text) }) decline("private character beside a parenthesis in a class name")
        val shared = all.filter { it.shared != null }.groupBy { it.file.multifile!! }
        for ((gen, bytes) in all zip crew.map(all, { it.declared.size }) { done[it.name] ?: it.finish() }) result[gen.name + ".class"] = bytes
        for ((name, parts) in shared) {
            if (result.put("$name.class", multifileClass(name, version, parts.sortedBy { it.name }) { result.getValue(it.name + ".class") }) != null) decline("two classes with one name")
        }
        val shown = if (hidden) result.entries.associateTo(LinkedHashMap()) { (name, bytes) -> Parentheses.show(name) to Parentheses.show(bytes) } else result
        shown["META-INF/${fileName(module.name)}.kotlin_module"] = moduleFile(module.files.filter { it.isFacade })
        // All files of such a class have a part in it.
        for (same in module.files.filter { it.multifile != null }.groupBy { it.multifile }.values) for (file in same) file.expands += same - file
        val made = parts.associateBy { it.file }
        val files = module.files.map { file ->
            val part = made[file] ?: return@map before!!.known.getValue(file.ast.file)
            CompiledFile(file.ast, file.fragment?.name, part.gens.keys + listOfNotNull(file.multifile?.takeIf(shared::containsKey)), file.expands.mapTo(HashSet(0)) { it.ast.file })
        }
        return Compiled(shown, key.takeIf { !hidden }, inquiries, files)
    }

    /** Before Java 11 a class could not use the private members of another one. */
    private fun checkAccess(gen: ClassGen) {
        for ((owner, member) in gen.cw.foreign) {
            var holder: String? = owner
            while (holder != null) {
                val access = gens[holder]?.declared?.get(member)
                if (access != null) { if (access and Opcodes.ACC_PRIVATE != 0) decline("private member of another class $owner $member"); break }
                holder = hierarchy.superName(holder)
            }
        }
    }

    /**
     * Two fields of the class [holder] can share a name when one moved there
     * from the companion, and extension properties of one name have delegates of
     * one name. A field that is not public gives way.
     */
    private fun renameFields(holder: String, properties: List<PropertySymbol>) {
        val fields = properties.mapNotNull { p -> p.delegateField ?: p.takeIf { it.hasField } }.filter { it.fieldOwner == holder }
        fun open(p: PropertySymbol) = p.isConst || p.jvmField || p.isLateinit && p.setterVisibility != Visibility.PRIVATE
        for ((_, same) in fields.groupBy { it.fieldName }) {
            if (same.size == 1) continue
            same.sortedBy { if (open(it)) 0 else if (it.fieldStatic) 1 else 2 }.forEachIndexed { i, p -> if (i > 0 && !open(p)) p.fieldName = "${p.fieldName}$$i" }
        }
    }

    fun header(c: SourceClass) {
        hierarchy.add(c.jvmName, superName(c), interfaces(c), c.isInterface)
        for (k in c.entryClasses.values) hierarchy.add(k.jvmName, c.jvmName, emptyList(), false)
    }

    fun superName(c: SourceClass) = c.supertypes.firstOrNull { !it.symbol.isInterface }?.takeIf { !c.isInterface }?.symbol?.jvmName ?: "java/lang/Object"
    /** The interfaces of a class, with the markers that Java types need to tell a Kotlin collection from a mutable one and a suspend function from another. */
    fun interfaces(c: SourceClass): List<String> = c.supertypes.filter { it.symbol.isInterface }.map { it.symbol.jvmName } .let { (it + markers(c)).distinct() }

    fun markers(c: SourceClass): List<String> = c.supertypes.filter { it.symbol.isInterface }.mapNotNull { if (it.symbol.isSuspendFunction) SUSPEND_FUNCTION else marker(it.symbol.id) }.distinct()

    private fun marker(id: String): String? {
        val name = id.removePrefix("kotlin/collections/")
        if (name == id) return null
        val markers = "kotlin/jvm/internal/markers/"
        return when (name) {
            "Iterable", "Collection", "List", "Set", "Map", "Map.Entry", "Iterator", "ListIterator" -> markers + "KMappedMarker"
            "MutableMap.MutableEntry" -> markers + "KMutableMap\$Entry"
            else -> if (name.startsWith("Mutable")) markers + "K" + name else null
        }
    }
}

/** A copy [gen] of the local class [of] for one call of the inline function that declares it. It waits until the class is written. */
internal class Waiting(val part: FileEmitter, val of: SourceClass, val gen: ClassGen, val method: MethodGen, val types: Map<String, Type>)

/** Whose state a class keeps: that of a suspend function that other modules can have a copy of, or of any other. */
internal enum class Keeps { PUBLIC, OWN }

/** Writes the classes that come from one source file. */
internal class FileEmitter(private val whole: ModuleEmitter, val file: SourceFile) {
    val module = whole.module
    val hierarchy = whole.hierarchy
    val plans = whole.plans
    val closures = whole.closures
    val serialization = whole.serialization
    private val emitters = HashMap<SourceClass, SerialEmitter>()
    private val stable = if (module.options.compose) StabilityMarks(file).find() else emptyMap()

    /** What the Compose plugin tells its runtime about a class, null if that is nothing. */
    fun mark(c: SourceClass): StableMark? = stable[c]

    /** Writes what the serialization plugin adds, null for a class that it leaves alone. */
    fun serial(c: SourceClass): SerialEmitter? = serialization?.takeIf { it.serializable(c) }?.let { emitters.getOrPut(c) { SerialEmitter(this, it, c) } }
    private val version = whole.version

    /** Whether the classes of the file may use the private members of each other. */
    val nests = version >= Opcodes.V11

    /** Whether the JVM has an instruction that joins strings. */
    val joins = version >= Opcodes.V9
    val gens = LinkedHashMap<String, ClassGen>()
    private val files = HashMap<String, ClassInfo?>()
    private val serials = HashMap<String, Int>()

    /** The other members of the nest by the name of its host. */
    val members = HashMap<String, LinkedHashSet<String>>()

    /** Constants of the companion objects of interfaces. */
    val constants = ArrayList<PropertySymbol>()

    /** What the classes of the file ask for, by the class that has it, which can be in another file. */
    val asked = LinkedHashMap<Pair<String, Access>, String>()

    /** The class and method that hold each local function. */
    val homes = HashMap<FunctionSymbol, String>()
    val homeNames = HashMap<FunctionSymbol, String>()

    /** Remembers that [other] has something for this file. */
    fun expand(other: SourceFile) { if (other !== file) file.expands.add(other) }

    fun gen(name: String): ClassGen = gens[name] ?: decline("class not yet written")
    fun classFile(name: String): ClassInfo? = files.getOrPut(name) { module.library.classFile(name) }
    fun isInterface(name: String) = hierarchy.isInterface(name)

    fun write() {
        if (file.isFacade) facade()
        for (c in file.allClasses()) sourceClass(c)
        for (p in constants) gens.getValue(p.owner!!.outer!!.jvmName).field(p, true)
        writeEntryLists()
    }

    private fun superName(c: SourceClass) = whole.superName(c)
    private fun interfaces(c: SourceClass) = whole.interfaces(c)
    private fun markers(c: SourceClass) = whole.markers(c)

    /** Numbers the classes that share a name. */
    private fun serial(name: String): Int = serials.merge(name, 1, Int::plus)!!

    /** The classes of a file form one nest, in which each may use the private members of the others. */
    private fun host(file: SourceFile): String = if (file.isFacade) file.facade else file.classes[0].jvmName
    private fun host(c: SourceClass): String = host(c.file)

    fun open(name: String, file: SourceFile, symbol: SourceClass?, access: Int, superName: String, interfaces: List<String>, generic: String? = null): ClassGen {
        val gen = ClassGen(this, name, file, symbol, access and Opcodes.ACC_INTERFACE != 0)
        val old = if (symbol != null && symbol.notes.any { it.id == "kotlin/Deprecated" }) Opcodes.ACC_DEPRECATED else 0
        gen.travels = symbol in travelling
        if (gens.put(name, gen) != null) decline("two classes with one name")
        val signature = if (symbol == null) generic else symbol.let { c -> SignatureWriter().classSignature(c, c.supertypes.firstOrNull { !it.symbol.isInterface }?.takeIf { !c.isInterface }, c.supertypes.filter { it.symbol.isInterface }, markers(c)) }
        gen.cw.visit(version, access or old, name, signature, superName, interfaces.toTypedArray())
        if (version >= Opcodes.V17 && symbol?.modality == Modality.SEALED) for (k in symbol.sealedInheritors!!) gen.cw.visitPermittedSubclass(k.jvmName)
        gen.cw.visitSource(java.io.File(file.ast.file).name, null)
        return gen
    }

    /** A class the compiler adds beside the one that needs it. */
    fun synthetic(beside: ClassGen, from: MethodGen, base: String, superName: String, interfaces: List<String>, own: String? = null, access: Int = SYNTHETIC, signature: String? = null): ClassGen =
        synthetic(beside, from.travels, base, superName, interfaces, own, access, signature)

    private fun synthetic(beside: ClassGen, travels: Boolean, base: String, superName: String, interfaces: List<String>, own: String?, access: Int, signature: String? = null): ClassGen {
        val name = own?.takeIf { it !in gens } ?: generateSequence { "$base$${serial("$base$$")}" }.first { it !in gens && !beside.file.localNames.isTaken(it) }
        hierarchy.add(name, superName, interfaces, false)
        val gen = open(name, beside.file, null, FINAL or Opcodes.ACC_SUPER or access or if (travels) PUBLIC else 0, superName, interfaces, signature)
        gen.travels = travels
        gen.isSynthetic = access and SYNTHETIC != 0
        gen.within = beside.symbol ?: beside.within
        join(gen, beside.host!!)
        return gen
    }

    /** A class for the instances of an annotation class. */
    fun annotationClass(beside: ClassGen, name: String, annotation: String): ClassGen {
        hierarchy.add(name, "java/lang/Object", listOf(annotation), false)
        return open(name, beside.file, null, PUBLIC or FINAL or SYNTHETIC or Opcodes.ACC_SUPER, "java/lang/Object", listOf(annotation)).also { join(it, beside.host!!) }
    }

    /** The name of a static method of the class [by] for an instruction that only this class can have. */
    fun accessor(by: String, a: Access): String = asked.getOrPut(by to a) {
        "access$" + when (a.opcode) {
            Opcodes.GETFIELD, Opcodes.GETSTATIC -> org.jetbrains.kotlin.load.java.JvmAbi.getterName(a.name) + a.suffix
            Opcodes.PUTFIELD, Opcodes.PUTSTATIC -> org.jetbrains.kotlin.load.java.JvmAbi.setterName(a.name) + a.suffix
            Opcodes.INVOKESPECIAL -> if (a.name == "<init>") "new" else a.name + "\$s" + a.holder.substringAfterLast('/').substringAfterLast('$').hashCode()
            else -> a.name
        }
    }

    /** Whether the class needs the actual types of the inline function that makes it. */
    fun reifies(name: String): Boolean = gens[name]?.reifies == true

    private fun accessOf(file: ClassInfo, member: String): Int? =
        if ('(' in member) file.methods.find { it.name + it.desc == member }?.access else file.fields.find { it.name + it.desc == member }?.access

    /**
     * The class that has a member which code in another module could not use,
     * or null if it could. [from] is the class that uses the member.
     */
    fun shut(owner: String, name: String, desc: String, from: ClassGen): ClassGen? {
        var holder: String = owner
        while (true) {
            val gen = whole.written(holder)
            if (gen == null) {
                val kept = whole.kept(holder)
                val file = kept ?: classFile(holder) ?: return null
                val access = accessOf(file, name + desc)
                // It would need another method now.
                if (kept != null && access != null && access and PUBLIC == 0) decline("member of a class that stays as it is")
                // A class without a source is copied as a whole, and the copy inherits the member too.
                if (access != null && access and Opcodes.ACC_PROTECTED != 0 && name != "<init>" && (owner != from.name || from.symbol != null)) decline("protected member in an inline function")
                if (access != null) return null
                holder = file.superName ?: return null
                continue
            }
            val access = gen.declared[name + desc]
            if (access != null) return gen.takeIf { access and PUBLIC == 0 && !(gen.travels && (gen === from || access and Opcodes.ACC_PRIVATE == 0)) }?.also { expand(it.file) }
            holder = hierarchy.superName(holder) ?: return null
        }
    }

    fun travel(l: Local): String { val d = slotDesc(l.type); return if (closures.isCell(l)) refDesc(d) else d }

    /** Descriptor of a constructor with what a local class captures. */
    fun constructorDesc(f: FunctionSymbol): String {
        val desc = f.desc()
        val c = f.owner as? SourceClass ?: return desc
        if (c.home == null) return desc
        val body = closures.of(c) ?: decline("local class is not declared")
        val own = desc.substring(1, desc.indexOf(')'))
        val outer = if (c.needsThis) "L${body.parent!!.cls!!.jvmName};" else ""
        return "($outer$own" + body.captures.joinToString("") { travel(it) } + ")V"
    }

    fun localDesc(f: FunctionSymbol): String {
        val b = closures.of(f)
        return "(" + (if (b.usesThis) "L${b.cls!!.jvmName};" else "") + b.captures.joinToString("") { travel(it) } + f.desc().substring(1)
    }

    // ---- facades ----

    private fun facade() {
        val gen = open(file.facade, file, null, (if (file.multifile == null) PUBLIC else SYNTHETIC) or FINAL or Opcodes.ACC_SUPER, "java/lang/Object", emptyList())
        for (n in file.notes) write(n) { d, visible -> gen.cw.visitAnnotation(d, visible) }
        join(gen, host(file))
        for (f in file.functions) gen.function(f)
        entry(gen)
        for (p in file.properties) gen.property(p)
        for (a in file.aliases) if (a.annotated) gen.annotationsOf(a)
        val initialized = file.properties.filter { (it.initial != null && !it.isConst && !isDefault(it, it.initial!!)) || it.delegateField != null }
        val delegated = file in closures.delegated
        if (initialized.isNotEmpty() || delegated) gen.clinit { g ->
            if (delegated) gen.delegatedInit(g)
            for (p in initialized) {
                val field = p.delegateField ?: p
                val d = fieldDesc(field)
                g.arg(field.initial!!, field.type, d)
                g.mv.visitFieldInsn(Opcodes.PUTSTATIC, field.fieldOwner, field.fieldName, d)
            }
        }
    }

    /** The JVM starts a program with the arguments, which a `main` without parameters leaves out, and knows nothing of one that suspends. */
    private fun entry(gen: ClassGen) {
        val whole = file.functions.filter { it.jvmName == "main" && it.result == Builtins.unit && it.inputs.size == 1 && descOf(it.inputs[0]) == "[Ljava/lang/String;" }
        val short = file.functions.filter { it.name == "main" && it.inputs.isEmpty() && it.typeParams.isEmpty() && it.result == Builtins.unit }
        val main = (whole + short).firstOrNull() ?: return
        if ((whole + short).any { it.isSuspend } && (whole.size + short.size > 1 || file.multifile != null)) decline("suspend main beside another one")
        if (main in whole && !main.isSuspend) return
        gen.method(PUBLIC or STATIC or SYNTHETIC, "main", PROGRAM, null, header = Header(null, null, emptyList())) { g ->
            if (main.isSuspend) {
                val captured = if (main in whole) "[Ljava/lang/String;" else ""
                if (main in whole) g.load(OBJECT, 0)
                Implemented("invoke", "($captured)Lkotlin/jvm/functions/Function1;", "($OBJECT)$OBJECT", Handle(Opcodes.H_INVOKESTATIC, gen.name, main.jvmName, raw(main.desc()), false), "($CONTINUATION)$OBJECT", false).write(g.mv)
                g.static("kotlin/coroutines/jvm/internal/RunSuspendKt", "runSuspend", "(Lkotlin/jvm/functions/Function1;)V")
            } else g.static(gen.name, main.jvmName, main.desc())
            g.ret(NONE)
        }
    }

    // ---- classes ----

    /** The method each local class is declared in. */
    private val homeMethods = HashMap<SourceClass, Triple<String?, String, String>>()

    /** Local classes of inline functions. */
    private val travelling = HashSet<SourceClass>()

    fun localClass(c: SourceClass, from: MethodGen) {
        if (from.env.types !== Subst.NONE) decline("local class in an inline function with reified parameters")
        // The file of an inline function writes its classes, also for the others that have its code in place.
        if (c.jvmName in gens || c.file !== file) return
        val all = c.within
        if (from.travels) travelling.addAll(all)
        all.forEach(whole::header)
        val (method, desc) = from.cls.around[from.name + from.desc] ?: (from.name to from.desc)
        homeMethods[c] = Triple(from.cls.name.takeIf { from.cls.symbol == null && !from.cls.isFacade }, method, desc)
        all.forEach(::sourceClass)
    }

    /** The class for the static versions of the methods of an interface. */
    fun defaultImpls(beside: ClassGen): ClassGen = companionOf(beside, "DefaultImpls")
    fun composeDefaults(beside: ClassGen): ClassGen = companionOf(beside, "ComposeDefaultImpls")

    private fun companionOf(beside: ClassGen, short: String): ClassGen {
        val name = beside.name + "$" + short
        hierarchy.add(name, "java/lang/Object", emptyList(), false)
        val gen = open(name, beside.file, null, PUBLIC or FINAL or Opcodes.ACC_SUPER, "java/lang/Object", emptyList())
        gen.known = true
        join(gen, host(beside.symbol!!))
        for (g in listOf(beside, gen)) g.cw.visitInnerClass(name, beside.name, short, PUBLIC or STATIC or FINAL)
        return gen
    }

    /** Makes a class a member of a nest, unless it is the host. */
    private fun join(gen: ClassGen, host: String) {
        gen.host = host
        if (host == gen.name || !nests) return
        members.getOrPut(host) { LinkedHashSet() }.add(gen.name)
        gen.cw.visitNestHost(host)
    }

    fun defaultDesc(f: FunctionSymbol): String = defaultDesc(f, f.desc())

    private fun access(c: SourceClass): Int {
        if (c.kind == ClassKind.ENUM_ENTRY) return FINAL or Opcodes.ACC_SUPER
        var a = if (c.visibility == Visibility.PRIVATE) 0 else PUBLIC
        if (c.isInterface) return a or Opcodes.ACC_INTERFACE or Opcodes.ACC_ABSTRACT or if (c.kind == ClassKind.ANNOTATION) Opcodes.ACC_ANNOTATION else 0
        a = a or Opcodes.ACC_SUPER
        val open = c.kind == ClassKind.ENUM && c.entryClasses.isNotEmpty()
        if (c.modality == Modality.FINAL && !open) a = a or FINAL
        if (c.modality == Modality.ABSTRACT || c.modality == Modality.SEALED || open && leaves(c)) a = a or Opcodes.ACC_ABSTRACT
        if (c.kind == ClassKind.ENUM) a = a or Opcodes.ACC_ENUM
        return a
    }

    /** Whether an enum leaves a member to its entries. */
    private fun leaves(c: SourceClass): Boolean = c.ancestry.keys.any { a -> a.memberNames.any { n -> (c.allFunctions(n) + c.allProperties(n)).any { it.symbol.modality == Modality.ABSTRACT } } }

    private fun sourceClass(c: SourceClass) {
        serialization?.check(c)
        val gen = open(c.jvmName, c.file, c, access(c), superName(c), interfaces(c))
        join(gen, host(c))
        innerClasses(gen, c)
        mark(c)?.note?.let { c.notes += it }
        gen.body(c)
        if (serialization?.hasGenerated(c) == true) serializer(gen, c)
        c.container?.let { container(gen, it) }
        for (k in c.entries) c.entryClasses[k.name]?.let { sourceClass(it) }
    }

    /** The class that writes and reads the instances of [c]. */
    private fun serializer(beside: ClassGen, c: SourceClass) {
        val name = serializerOf(c)
        val parent = SERIAL_INTERNAL + "GeneratedSerializer"
        hierarchy.add(name, "java/lang/Object", listOf(parent), false)
        val access = PUBLIC or FINAL or SYNTHETIC
        val signature = SignatureWriter().classSignature(c, null, listOf(ClassType(serialization!!.needed("GeneratedSerializer"), listOf(Arg(Variance.INV, c.self)), false)), emptyList())
        val gen = open(name, c.file, null, access or Opcodes.ACC_SUPER or Opcodes.ACC_DEPRECATED, "java/lang/Object", listOf(parent), signature)
        gen.serializes = c
        join(gen, host(c))
        for (g in listOf(beside, gen)) g.cw.visitInnerClass(name, c.jvmName, GENERATED, access or STATIC)
        generateSequence(c) { it.outer as SourceClass? }.filter { it.outer != null }.forEach { nested(gen, it) }
        serial(c)!!.serializer(gen)
    }

    /** The class for the repetitions of an annotation, which Java wants as the values of one. */
    private fun container(beside: ClassGen, notes: List<Note>) {
        val name = beside.name + CONTAINER
        hierarchy.add(name, "java/lang/Object", listOf("java/lang/annotation/Annotation"), true)
        val access = PUBLIC or Opcodes.ACC_INTERFACE or Opcodes.ACC_ABSTRACT or Opcodes.ACC_ANNOTATION
        val gen = open(name, beside.file, null, access, "java/lang/Object", listOf("java/lang/annotation/Annotation"))
        gen.known = true
        for (g in listOf(beside, gen)) g.cw.visitInnerClass(name, beside.name, CONTAINER.substring(1), access or STATIC)
        for (n in notes) write(n) { d, visible -> gen.cw.visitAnnotation(d, visible) }
        gen.cw.visitMethod(PUBLIC or Opcodes.ACC_ABSTRACT, "value", "()[L${beside.name};", null, null).visitEnd()
    }

    private fun innerClasses(gen: ClassGen, c: SourceClass) {
        if (c.home != null && c.outer == null) {
            val top = generateSequence(c.home) { it.parent }.last()
            val (own, method, desc) = homeMethods[c]?.takeIf { it.second != "<clinit>" } ?: Triple(null, null, null)
            // The code of a lambda can be in a class of its own.
            val around = own ?: (top.owner as? SourceClass)?.let { if (it.movesFields && it.outer!!.isInterface) it.outer else it }?.jvmName ?: c.file.facade
            gen.cw.visitOuterClass(around, method, desc?.let(::raw))
            val flags = access(c) and Opcodes.ACC_SUPER.inv() or STATIC
            gen.cw.visitInnerClass(c.jvmName, null, c.localName?.ifEmpty { null }, flags)
            gens[around]?.cw?.visitInnerClass(c.jvmName, null, c.localName?.ifEmpty { null }, flags)
        }
        // The class of the code around a local class can itself be nested.
        generateSequence(c.home?.owner as SourceClass?) { it.outer as SourceClass? }.filter { it.outer != null }.forEach { nested(gen, it) }
        var k: SourceClass = c
        while (k.outer != null) { nested(gen, k); k = k.outer as SourceClass }
        if (k !== c && k.home != null) gen.cw.visitInnerClass(k.jvmName, null, k.localName?.ifEmpty { null }, access(k) and Opcodes.ACC_SUPER.inv() or STATIC)
        for (n in c.nestedList) nested(gen, n)
        for (n in c.entryClasses.values) { nested(gen, n); for (k in n.nestedList) nested(gen, k) }
    }

    private fun nested(gen: ClassGen, c: SourceClass) {
        val a = if (c.kind == ClassKind.ENUM_ENTRY) STATIC or FINAL else access(c) and Opcodes.ACC_SUPER.inv() and PUBLIC.inv() or (if (c.inner) 0 else STATIC) or when (c.visibility) {
            // Everything inside an interface is public to the JVM.
            Visibility.PRIVATE -> if (c.outer!!.isInterface) PUBLIC else Opcodes.ACC_PRIVATE
            Visibility.PROTECTED -> Opcodes.ACC_PROTECTED
            else -> PUBLIC
        }
        gen.cw.visitInnerClass(c.jvmName, c.outer!!.jvmName, c.name, a)
    }

    // ---- references ----

    /** The class a reference names as the owner of its target. An array has only a descriptor. */
    private fun holderName(c: ClassSymbol): String = primitiveArrays[c.id] ?: if (c.id == "kotlin/Array") "[$OBJECT" else c.jvmName

    /** A class for `::f`, equal to every other reference to `f`. For a functional interface of Java it is a plain implementation. */
    fun functionReference(e: FunctionRef, beside: ClassGen, from: MethodGen, body: Body?, outer: ClassSymbol?): String {
        val f = e.fn
        val sam = e.sam
        val arity = e.inputs.size + if (e.suspends) 1 else 0
        val (iface, method, erased) = if (sam == null) Triple("kotlin/jvm/functions/Function" + if (arity > 22) "N" else "$arity", "invoke", "(" + OBJECT.repeat(arity) + ")" + OBJECT) else {
            val m = single(sam.symbol) ?: decline("functional interface")
            Triple(sam.symbol.jvmName, m.symbol.binaryName(), m.symbol.desc())
        }
        val parent = if (sam != null) "java/lang/Object" else "kotlin/jvm/internal/" + if (f.intrinsic == "sam") CREATOR else if (e.adapted) "AdaptedFunctionReference" else "FunctionReferenceImpl"
        val types = from.env.types
        val gen = synthetic(beside, from, beside.name + "$" + Parentheses.hide(from.plainName), parent, listOf(iface) + if (e.suspends) listOf(SUSPEND_FUNCTION) else emptyList(), sourceName(e.name),
            signature = if (sam == null) SignatureWriter().functionClass(parent, types(settled(e.type)) as ClassType) else null)
        gen.inside(beside, from.name, from.desc)
        // `toString` of a value that can be null has no method anywhere.
        val nowhere = f.owner == null && f.origin != Origin.SOURCE && f.intrinsic != null
        reachable(f)
        val holder = if (nowhere) "kotlin/jvm/internal/Intrinsics\$Kotlin" else (e.holder ?: f.owner)?.let { holderName(it) } ?: f.home
        val shown = if (f.isConstructor) f else (e.holder?.let { fromDelegate(it, f) } ?: f) as FunctionSymbol
        val fields = if (body == null) emptyList() else gen.capturedFields(body, outer)
        val java = e.holder?.let { javaMethodFor(it, f) }?.let { it.name + it.desc }
        if (f.intrinsic == "sam") gen.creatorConstructor(parent, f.result.classType!!.symbol)
        else gen.referenceConstructor(parent, e.bound != null, if (sam == null) arity else -1, holder, if (f.isConstructor) "<init>" else f.name, java ?: shown.binaryName() + if (f.isHiddenConstructor && f.origin == Origin.SOURCE) raw(shown.desc()).replace(")", "$MARKER)") else raw(shown.desc()), e.flags + if (f.owner == null && !nowhere) 1 else 0, fields)
        val inputs = e.inputs.map { descOf(it.type) }
        // K2 gives a method for value classes another name, which nothing but reflection on the class shows.
        val typed = sam == null && inputs.none { isMarked(it) } && !isMarked(descOf(e.call.type))
        val back = if (e.suspends) OBJECT else if (isUnit(settled(e.call.type))) NONE else boxed(descOf(e.call.type))
        val spec = if (typed) "(" + inputs.joinToString("") + (if (e.suspends) CONTINUATION else "") + ")" + back else erased
        gen.method(PUBLIC or FINAL, method, spec, null) { g ->
            if (body != null) gen.lambdaEnv(g, body, outer, from.env) else g.env = Env(null, null, types)
            var at = 1
            for ((l, d) in e.inputs.zip(paramDescs(spec))) { g.env.slots[l] = Slot(at, d, false); at += sizeOf(d) }
            e.receiver?.let { g.env.slots[it] = Slot(-1, OBJECT, false, "receiver") }
            at = 1
            for ((i, d) in paramDescs(spec).withIndex()) { if (i < e.inputs.size && gen.refusesNull(d, settled(e.inputs[i].type))) gen.check(g, at, if (f.intrinsic == "sam") f.params[i].name else "p$i"); at += sizeOf(d) }
            if (f.isSuspend) return@method g.handOver(e.call, at - if (e.suspends) 1 else 0)
            val to = spec.substringAfter(')')
            g.gen(e.call, to)
            g.ret(to)
        }
        gen.implements(iface, method, spec, erased)
        if (e.bound == null && fields.isEmpty()) gen.singleton()
        return gen.name
    }

    /** A class for a suspend function that calls a normal one. K2 makes a local function for this, and the class is a reference to it. */
    fun suspendConversion(e: SuspendWrap, beside: ClassGen, from: MethodGen): String {
        if (from.env.types !== Subst.NONE) decline("suspend conversion in an inline function with reified parameters")
        val t = settled(e.type).classType!!
        val inputs = t.args.dropLast(1).map { settled(it.type) }
        val function = "kotlin/jvm/functions/Function${inputs.size}"
        val parent = "kotlin/jvm/internal/FunctionReferenceImpl"
        val gen = synthetic(beside, from, beside.name + "$" + Parentheses.hide(from.plainName), parent, listOf("kotlin/jvm/functions/Function${inputs.size + 1}", SUSPEND_FUNCTION))
        val name = "suspendConversion${e.number}"
        gen.referenceConstructor(parent, true, inputs.size + 1, "kotlin/jvm/internal/Intrinsics\$Kotlin", name, "$name(L$function;" + inputs.joinToString("") { raw(descOf(it)) } + CONTINUATION + ")" + OBJECT, 0)
        gen.method(PUBLIC or FINAL, "invoke", "(" + OBJECT.repeat(inputs.size + 1) + ")" + OBJECT, null) { g ->
            g.load(OBJECT, 0)
            g.mv.visitFieldInsn(Opcodes.GETFIELD, g.cls.name, "receiver", OBJECT)
            g.mv.visitTypeInsn(Opcodes.CHECKCAST, function)
            for (i in inputs.indices) g.load(OBJECT, 1 + i)
            g.iface(function, "invoke", "(" + OBJECT.repeat(inputs.size) + ")" + OBJECT)
            g.ret(OBJECT)
        }
        return gen.name
    }

    /**
     * A class for a lambda that can end up in another module, where nobody
     * could call a private method of this one. [spec] is what the lambda
     * itself takes and returns, [erased] what the interface asks for.
     */
    fun lambdaClass(beside: ClassGen, from: MethodGen, parent: String, iface: String, method: String, erased: String, spec: String, e: LambdaExpr, b: Body, outer: ClassSymbol?, signature: String?): String {
        val base = if (beside.symbol == null && !beside.isFacade) beside.name else beside.name + "$" + Parentheses.hide(from.plainName.removeSuffix("\$default"))
        val gen = synthetic(beside, from, base, parent, listOf(iface), sourceName(e, beside, from, base), access = 0, signature = signature)
        gen.inside(beside, from.name, from.desc)
        if (parent == LAMBDA || e.sam != null && module.options.samClasses) gen.literal = Literal(e.frame, method, spec)
        gen.lambda(parent, iface, method, erased, spec, e, b, outer, from.env)
        return gen.name
    }

    /** The name that the place of a reference in the source gives its class, unless an inline function of another file brings the code. */
    private fun sourceName(name: String?): String? = name?.takeIf(file.localNames::isTaken)

    /** The name that the place of a lambda in the source gives its class, unless the code is a copy at some other place. */
    private fun sourceName(e: LambdaExpr, beside: ClassGen, from: MethodGen, base: String): String? {
        val around = if (from.name == "<init>" || from.name == "<clinit>") beside.name else base
        val name = e.name?.takeIf { it.startsWith("$around$") }
        // K2 has the arguments of its superclass constructor in the code around an anonymous object.
        if (name == null && module.options.lambdaClasses && from.name == "<init>" && beside.symbol?.nameless == true) decline("lambda in the constructor of an anonymous object")
        return name
    }

    fun suspendLambda(beside: ClassGen, from: MethodGen, e: LambdaExpr, b: Body, outer: ClassSymbol?): String {
        val base = if (beside.symbol == null && !beside.isFacade) beside.name else beside.name + "$" + Parentheses.hide(from.plainName)
        val parent = suspendLambdaParent(e.frame)
        val gen = synthetic(beside, from, base, parent, listOf((e.type as ClassType).symbol.jvmName), sourceName(e, beside, from, base), access = 0, signature = SignatureWriter().functionClass(parent, settled(e.type) as ClassType))
        gen.inside(beside, from.name, from.desc)
        if (module.options.lambdaClasses) gen.literal = Literal(e.frame, "invokeSuspend", "($OBJECT)$OBJECT")
        gen.suspendLambda(e, b, outer, from.env)
        return gen.name
    }

    /** Copies the classes that the inline function [name] of the library makes, and gives the name of each copy. Those in [unchecked] lose the checks of their parameters. */
    fun copies(classes: Set<String>, unchecked: Set<String>, name: String, beside: ClassGen, from: MethodGen, types: Map<String, Type>, reified: Map<String, Type>): Map<String, String> {
        val names = LinkedHashMap<String, String>()
        val made = ArrayList<Pair<Copied, ClassGen>>()
        val base = beside.name + "$" + Parentheses.hide(from.sourceName) + "$\$inlined$" + Parentheses.hide(name)
        val todo = ArrayDeque(classes)
        while (todo.isNotEmpty()) {
            val old = todo.removeFirst()
            if (old in names) continue
            val copied = module.library.copied(old) ?: decline("class of an inline function is missing")
            val gen = synthetic(beside, from, base, copied.superName, copied.interfaces, access = PUBLIC)
            gen.copy = true
            names[old] = gen.name
            made.add(copied to gen)
            todo.addAll(copied.inner)
        }
        val signatures = types.mapValues { SignatureWriter().argument(it.value) }
        for ((copied, gen) in made) {
            if (copied.superName in names) decline("class of an inline function has another as its parent")
            gen.inside(beside, from.name, from.desc)
            copied.write(gen.cw, version, FINAL or Opcodes.ACC_SUPER or PUBLIC, copied.name !in unchecked, names, signatures) { to, kind, p, opcode, slot ->
                MethodGen(gen, to, from.env, 0, "()V", from.name).reifiedOperation(kind, module.library.marked(p, kind, reified) ?: decline("class reification"), opcode, slot)
            }
        }
        return names
    }

    /** The copies of local classes that are still empty. */
    val waiting = ArrayList<Waiting>()

    /** The name of a new copy of the local class [c] of the inline function whose code [from] has in place. */
    fun copyOf(c: SourceClass, from: MethodGen): String {
        val base = from.cls.name + "$" + Parentheses.hide(from.sourceName) + "$\$inlined$" + Parentheses.hide(generateSequence(c.home) { it.parent }.last().name)
        val gen = synthetic(from.cls, from, base, superName(c), interfaces(c), access = PUBLIC)
        gen.copy = true
        gen.inside(from.cls, from.name, from.desc)
        val types = from.env.arguments.ifEmpty { from.env.types.byName() }
        gen.reifies = types.values.any { mentionsParam(it) { p -> p.reified } }
        waiting.add(Waiting(this, c, gen, from, types))
        return gen.name
    }

    /** Writes a copy of a local class with what the type parameters around it stand for. [bytes] gives the finished classes. */
    fun fill(copy: Waiting, bytes: (String) -> ByteArray) {
        val from = copy.method
        val env = Env(null, null, Subst.NONE)
        val names = linkedMapOf(copy.of.jvmName to copy.gen.name)
        val made = ArrayList<Pair<Copied, ClassGen>>()
        val todo = arrayListOf(copy.of.jvmName)
        while (todo.isNotEmpty()) {
            val old = todo.removeLast()
            val copied = Copied(old, bytes(old))
            val gen = if (old == copy.of.jvmName) copy.gen else {
                synthetic(from.cls, from, copy.gen.name.substringBeforeLast('$'), copied.superName, copied.interfaces, access = PUBLIC).also { it.copy = true; it.inside(from.cls, from.name, from.desc) }
            }
            names[old] = gen.name
            made.add(copied to gen)
            for (k in copied.inner) if (k !in names && k !in todo) todo.add(k)
        }
        val signatures = copy.types.mapValues { SignatureWriter().argument(it.value) }
        for ((copied, gen) in made) {
            if (copied.superName in names) decline("class of an inline function has another as its parent")
            fun seen(owner: String, member: String) {
                val c = whole.written(owner)
                if (c?.host == gen.host) return
                val access = (if (c != null) c.declared[member] else whole.kept(owner)?.let { accessOf(it, member) }) ?: return
                if (access and Opcodes.ACC_PRIVATE != 0) decline("private member in a class of an inline function")
            }
            copied.write(gen.cw, version, FINAL or Opcodes.ACC_SUPER or PUBLIC, true, names, signatures, ::seen) { to, kind, p, opcode, slot ->
                MethodGen(gen, to, env, 0, "()V", from.name).reifiedOperation(kind, module.library.marked(p, kind, copy.types) ?: decline("class reification"), opcode, slot)
            }
        }
    }

    /** The class that keeps the state of the suspend function [name] of [beside], which [resume] calls to go on. */
    fun continuation(beside: ClassGen, name: String, desc: String, instance: String?, local: Boolean = false, public: Boolean = beside.travels, resume: (MethodGen) -> Unit): ClassGen {
        val base = beside.name + "$" + Parentheses.hide(name.removeSuffix("\$suspendImpl"))
        val gen = synthetic(beside, beside.travels, base, "kotlin/coroutines/jvm/internal/ContinuationImpl", emptyList(), "$base$1", 0)
        gen.inside(beside, name, desc)
        // K2 says less about a class within a class without a name.
        val inside = beside.symbol?.nameless ?: !beside.isFacade
        if (!local && !inside) gen.keeps = if (public) Keeps.PUBLIC else Keeps.OWN
        gen.continuationClass(instance, annotated = !inside, resume)
        return gen
    }

    /** Tells Java the method that a class without a name of its own is in. */
    private fun ClassGen.inside(beside: ClassGen, method: String, desc: String) {
        val (around, full) = beside.around[method + desc] ?: (method to desc)
        if (around == "<clinit>") cw.visitOuterClass(beside.name, null, null) else cw.visitOuterClass(beside.name, around, raw(full))
        for (g in listOf(beside, this)) g.cw.visitInnerClass(name, null, null, STATIC or FINAL or (if (travels || copy) PUBLIC else 0) or if (isSynthetic) SYNTHETIC else 0)
    }

    /** The top-level class of the source that the code of a class is in. */
    fun outermost(gen: ClassGen): String {
        var c = gen.symbol ?: gen.within ?: return gen.file.facade
        while (true) c = (if (c.outer != null) c.outer else if (c.home == null) return c.jvmName else generateSequence(c.home) { it.parent }.last().owner) as SourceClass? ?: return gen.file.facade
    }

    /** The enum classes without a list of their constants, with the field that has it, by the class whose code asks for it and the name of the class beside that. */
    private val entryLists = LinkedHashMap<Pair<String, String>, LinkedHashMap<ClassSymbol, String>>()

    /** The class beside [user] and the field in it that hold the constants of [c]. K2 has another list for a call of `enumEntries` than for `entries`. */
    fun entryList(c: ClassSymbol, user: ClassGen, called: Boolean): Pair<String, String> {
        val home = user.symbol?.jvmName ?: user.within?.jvmName ?: user.file.facade
        val inner = if (called) "EntriesIntrinsicMappings" else "EntriesMappings"
        val lists = entryLists.getOrPut(home to inner) { LinkedHashMap() }
        return "$home\$$inner" to lists.getOrPut(c) { "entries$" + lists.size }
    }

    private fun writeEntryLists() {
        for ((place, lists) in entryLists) {
            val (home, inner) = place
            val beside = gen(home)
            val name = "$home\$$inner"
            val gen = synthetic(beside, false, name, "java/lang/Object", emptyList(), name, SYNTHETIC or PUBLIC)
            for (g in listOf(beside, gen)) g.cw.visitInnerClass(name, home, inner, PUBLIC or STATIC or FINAL)
            gen.entryLists(lists)
        }
    }

    private val samClasses = HashMap<Triple<SourceFile, ClassSymbol, Boolean>, String>()

    /** The class in the file of [beside] that implements an interface by a function object. */
    fun samClass(c: ClassSymbol, function: String, method: String, arity: Int, erased: String, beside: ClassGen, from: MethodGen): String {
        return samClasses.getOrPut(Triple(beside.file, c, from.travels)) {
            val home = gens[beside.file.facade] ?: gen(outermost(beside))
            val name = home.name + "\$sam\$" + (if (from.travels) "i\$" else "") + c.id.removePrefix("/").replace('/', '_').replace('.', '_')
            val gen = synthetic(home, from, name, "java/lang/Object", if (c.origin == Origin.JAVA) listOf(c.jvmName) else listOf(c.jvmName, ADAPTER), "$name$0")
            // Only the class itself says that it is synthetic, not what lists it.
            gen.isSynthetic = false
            gen.inside(home, "<clinit>", "()V")
            gen.adapter(c, function, method, arity, erased)
            gen.name
        }
    }

    /** A class for `C::p` or `x::p` that reads and writes without reflection. Null for the argument of a delegate. */
    fun propertyReference(e: PropertyRef, beside: ClassGen, from: MethodGen): String? {
        val kind = e.type.symbol!!.id
        if (kind == "kotlin/reflect/KProperty") return null
        val types = from.env.types
        val p = e.prop
        val mutable = kind.startsWith("kotlin/reflect/KMutable")
        val arity = kind.last().digitToInt()
        val parent = "kotlin/jvm/internal/" + (if (mutable) "Mutable" else "") + "PropertyReference${arity}Impl"
        val gen = synthetic(beside, from, beside.name + "$" + Parentheses.hide(from.plainName), parent, emptyList(), sourceName(e.name))
        gen.inside(beside, from.name, from.desc)
        if (!p.isConst) reachable(p)
        val holder = (e.holder ?: p.owner)?.let { holderName(it) } ?: if (p.isConst) p.jvmOwner else p.home
        gen.referenceConstructor(parent, e.bound != null, -1, holder, p.name, signature((e.holder?.let { fromDelegate(it, p) } ?: p) as PropertySymbol), if (p.owner == null) 1 else if (p.origin == Origin.JAVA && p.owner!!.kind == ClassKind.ANNOTATION) 2 else 0)
        // The class of a value is asked of the object that the reference gets, even for a primitive.
        fun held(t: Type) = if (p.jvmOwner == "kotlin/jvm/JvmClassMappingKt" && p.name == "javaClass") settled(t).with(true) else t
        fun self(g: MethodGen): Expr? = when {
            e.bound != null -> Local("r", e.bound.type, false).let { l -> g.env.slots[l] = Slot(-1, OBJECT, false, "receiver"); GetLocal(l, held(e.bound.type)) }
            arity == 1 -> held(settled(e.type).classType!!.args[0].type).let { t -> Local("r", t, false).let { l -> g.env.slots[l] = Slot(1, OBJECT, false); GetLocal(l, t) } }
            else -> null
        }
        gen.method(PUBLIC, "get", "(" + OBJECT.repeat(arity) + ")" + OBJECT, null) { g ->
            g.env = Env(null, null, types)
            val r = self(g)
            g.gen(GetProp(p, if (p.owner != null) r else null, if (p.receiver != null) r else null, p.type), OBJECT)
            g.ret(OBJECT)
        }
        if (mutable) gen.method(PUBLIC, "set", "(" + OBJECT.repeat(arity + 1) + ")V", null) { g ->
            g.env = Env(null, null, types)
            val r = self(g)
            val v = Local("v", p.type, false)
            g.env.slots[v] = Slot(1 + arity, OBJECT, false)
            g.gen(SetProp(p, if (p.owner != null) r else null, if (p.receiver != null) r else null, GetLocal(v, p.type)), NONE)
            g.ret(NONE)
        }
        if (e.bound == null) gen.singleton()
        return gen.name
    }

    /** The class that a reference names is not public where several files share one. K2 names it all the same, and the code of another package fails. */
    private fun reachable(s: CallableSymbol) {
        if (s.home != s.jvmOwner && s.owner == null && s.home.substringBeforeLast('/', "") != file.pack) decline("reference to a multifile class of another package")
    }

    /** The getter that a property has or would have. */
    fun signature(p: PropertySymbol): String {
        val name = p.getter?.name ?: (org.jetbrains.kotlin.load.java.JvmAbi.getterName(p.name) + if (p.visibility == Visibility.INTERNAL && p.owner != null && p.origin == Origin.SOURCE) "\$" + sanitize(module.name) else if (p.visibility == Visibility.PRIVATE) p.partSuffix else "")
        return name + raw(getterDesc(p))
    }
}

private const val ADAPTER = "kotlin/jvm/internal/FunctionAdapter"
private const val SERIALIZED = "java/lang/invoke/SerializedLambda"

/** Stands in the class initializer for the code that makes the array of delegated properties. */
private const val PROPERTIES = "$\$properties"

/** An instruction that another class runs for the one that needs it, in a method with the descriptor [full]. */
internal data class Access(val opcode: Int, val holder: String, val name: String, val desc: String, val full: String, val itf: Boolean = false, val suffix: String = "")

/** What the class of a lambda tells reflection: the lambda and the JVM method that has its code. */
internal class Literal(val frame: Frame, val method: String, val desc: String)

/** An implementation of a functional interface that the JVM makes. [desc] takes what it captures and returns the interface. */
internal class Implemented(val method: String, val desc: String, val erased: String, val code: Handle, val instance: String, val serializable: Boolean) {
    fun write(mv: MethodVisitor) {
        val arguments = if (serializable) "[Ljava/lang/Object;" else "Ljava/lang/invoke/MethodType;Ljava/lang/invoke/MethodHandle;Ljava/lang/invoke/MethodType;"
        val factory = Handle(Opcodes.H_INVOKESTATIC, "java/lang/invoke/LambdaMetafactory", if (serializable) "altMetafactory" else "metafactory",
            "(Ljava/lang/invoke/MethodHandles\$Lookup;Ljava/lang/String;Ljava/lang/invoke/MethodType;$arguments)Ljava/lang/invoke/CallSite;", false)
        val shape = listOf<Any>(AsmType.getType(erased), code, AsmType.getType(instance))
        mv.visitInvokeDynamicInsn(method, desc, factory, *(if (serializable) shape + LambdaMetafactory.FLAG_SERIALIZABLE else shape).toTypedArray())
    }
}

/** One class file in the making. */
internal class ClassGen(val module: FileEmitter, val name: String, val file: SourceFile, val symbol: SourceClass?, val isInterface: Boolean) {
    val cw = ClassOut(module.hierarchy::common)

    /** Access flags by name and descriptor. */
    val declared = HashMap<String, Int>()

    /** Whether K2 can copy this class into another module, because an inline function makes it. */
    var travels = false

    /** The class whose serializer this is. */
    var serializes: SourceClass? = null

    /** Whether the source has nothing that this class is, such as for a reference. */
    var isSynthetic = false

    /** Whether the code uses a reified parameter of the inline function around it. */
    var reifies = false

    /** The code of the class initializer, which waits for the array of delegated properties. */
    private var initializer: MethodNode? = null

    /** Methods of which another module can get a copy. Until all classes are known they stay out of the class file. */
    private val copied = ArrayList<MethodNode>()

    /** Copies of inherited members that this class has methods for, by what they copy. */
    val adopted = LinkedHashMap<CallableSymbol, CallableSymbol>()

    /** Members from a delegate, which belong to the Kotlin view of the class. */
    val fromDelegates = ArrayList<CallableSymbol>()

    /** Whether other modules can name this class although the source does not. */
    var known = false
    var host: String? = null

    /** The class of the source whose code this class is part of, if it has no symbol of its own. */
    var within: SourceClass? = null

    /** The declared method around each method that holds the code of a lambda or local function. */
    val around = HashMap<String, Pair<String, String>>()

    /** The access flag of a static method that the compiler adds, which other classes of the file can need. */
    private val apart: Int get() = if (module.nests) Opcodes.ACC_PRIVATE else if (isInterface) PUBLIC else 0

    /** Whether this class may use the private members of [c]. */
    fun sameNest(c: SourceClass) = if (module.nests) file === c.file else symbol === c
    private val signatures = HashSet<String>()
    private val locals = HashMap<FunctionSymbol, String>()
    private val delegated = LinkedHashMap<PropertySymbol, Int>()

    /** Whether the initializer fills the table of delegated properties. All of them can turn out to be in classes of lambdas. */
    private var delegates = false
    private var serial = 0
    val isFacade: Boolean get() = symbol == null && name == file.facade

    /** What the class of a file leaves to the one that several files share. */
    val shared: ClassNode? = if (file.multifile != null && isFacade) ClassNode() else null

    /** The delegated variables that the metadata of this class declares, those in classes of lambdas included. */
    val localDelegates = LinkedHashSet<PropertySymbol>()

    /** The class that tells reflection about the code in this one. */
    private val declaring: ClassGen get() = if (symbol != null || isFacade) this else module.gen(within?.jvmName ?: file.facade)

    /** Set if the class keeps the state of a suspend function, with whether the code of that function can end up in another module. */
    var keeps: Keeps? = null

    /** The lambda that this class tells reflection about. */
    var literal: Literal? = null

    /** Whether the class remembers if the JVM leaves its assertions out. */
    private var asserts = false

    /** Reads whether the JVM leaves the assertions of this class out. */
    fun assertionsDisabled(mv: MethodVisitor) {
        if (!asserts) declareField(STATIC or FINAL or SYNTHETIC or if (isInterface) PUBLIC else 0, ASSERTIONS_DISABLED, "Z", null, null).visitEnd()
        asserts = true
        mv.visitFieldInsn(Opcodes.GETSTATIC, name, ASSERTIONS_DISABLED, "Z")
    }

    /** Asks the JVM about the assertions, before any other initializer of the class can have some. */
    private fun assertionsInit(m: MethodNode) {
        val code = MethodNode(Opcodes.API_VERSION)
        val enabled = Label()
        val done = Label()
        code.visitLdcInsn(AsmType.getObjectType(module.outermost(this)))
        code.visitMethodInsn(Opcodes.INVOKEVIRTUAL, "java/lang/Class", "desiredAssertionStatus", "()Z", false)
        code.visitJumpInsn(Opcodes.IFNE, enabled)
        code.visitInsn(Opcodes.ICONST_1)
        code.visitJumpInsn(Opcodes.GOTO, done)
        code.visitLabel(enabled)
        code.visitInsn(Opcodes.ICONST_0)
        code.visitLabel(done)
        code.visitFieldInsn(Opcodes.PUTSTATIC, name, ASSERTIONS_DISABLED, "Z")
        m.instructions.insert(code.instructions)
    }

    /** The code that fills the fields for the objects that the class makes once. */
    private val singles = ArrayList<MethodNode>()

    /** The name and descriptor of a field for the object [e], or null if the class cannot hold it. */
    fun single(e: HeldOnce): Pair<String, String>? {
        // The initializer of such a class is that of a library, or that of several classes.
        if (copy || travels || shared != null) return null
        val field = "single$${singles.size}"
        val code = MethodNode(Opcodes.API_VERSION)
        singles.add(code)
        val g = MethodGen(this, Code(code), Env(null, null, Subst.NONE), 0, "()V", "<clinit>")
        val desc = raw(descOf(e.type))
        g.arg(e.value, e.type, desc)
        code.visitFieldInsn(Opcodes.PUTSTATIC, name, field, desc)
        declareField(STATIC or FINAL or SYNTHETIC or if (isInterface) PUBLIC else Opcodes.ACC_PRIVATE, field, desc, null, null).visitEnd()
        return field to desc
    }

    /** Set for a copy of a library class, which has its own metadata. */
    var copy = false

    val serialized = ArrayList<Implemented>()

    /** The method by which the runtime makes the serializable lambdas of this class again. */
    private fun deserializer() = method(Opcodes.ACC_PRIVATE or STATIC or FINAL or SYNTHETIC, "\$deserializeLambda$", "(L$SERIALIZED;)$OBJECT", null) { g ->
        fun MethodGen.told(what: String, desc: String) { load(OBJECT, 0); virtual(SERIALIZED, "get$what", "()$desc") }
        val invalid = Label()
        for (made in serialized) {
            val next = Label()
            fun MethodGen.expect(what: String, value: String, otherwise: Label) {
                told(what, "Ljava/lang/String;")
                mv.visitLdcInsn(value)
                virtual("java/lang/Object", "equals", "($OBJECT)Z")
                mv.visitJumpInsn(Opcodes.IFEQ, otherwise)
            }
            g.expect("ImplMethodName", made.code.name, next)
            g.told("ImplMethodKind", "I")
            g.int(Opcodes.H_INVOKESTATIC)
            g.mv.visitJumpInsn(Opcodes.IF_ICMPNE, invalid)
            g.expect("FunctionalInterfaceClass", made.desc.substringAfter(')').removeSurrounding("L", ";"), invalid)
            g.expect("FunctionalInterfaceMethodName", made.method, invalid)
            g.expect("FunctionalInterfaceMethodSignature", made.erased, invalid)
            g.expect("ImplClass", made.code.owner, invalid)
            g.expect("ImplMethodSignature", made.code.desc, invalid)
            for ((i, d) in paramDescs(made.desc).withIndex()) {
                g.load(OBJECT, 0)
                g.int(i)
                g.virtual(SERIALIZED, "getCapturedArg", "(I)$OBJECT")
                g.coerce(OBJECT, d)
            }
            made.write(g.mv)
            g.ret(OBJECT)
            g.mv.visitLabel(next)
        }
        g.mv.visitLabel(invalid)
        g.type(Opcodes.NEW, "java/lang/IllegalArgumentException")
        g.op(Opcodes.DUP)
        g.mv.visitLdcInsn("Invalid lambda deserialization")
        g.special("java/lang/IllegalArgumentException", "<init>", "(Ljava/lang/String;)V")
        g.op(Opcodes.ATHROW)
    }

    fun finish(): ByteArray {
        if (serialized.isNotEmpty()) deserializer()
        for (m in module.members[name].orEmpty()) cw.visitNestMember(m)
        if (!copy) MetadataWriter(module, this).write()
        cw.visitEnd()
        return cw.toByteArray()
    }

    /** Keeps the constants of each enum class in the field for it. */
    fun entryLists(lists: Map<ClassSymbol, String>) {
        for ((c, field) in lists) declareField(PUBLIC or STATIC or FINAL or SYNTHETIC, field, ENTRY_LIST, "Lkotlin/enums/EnumEntries<L${c.jvmName};>;", null).visitEnd()
        method(STATIC, "<clinit>", "()V", null) { g ->
            for ((c, field) in lists) {
                g.static(c.jvmName, "values", "()[L${c.jvmName};")
                g.mv.visitTypeInsn(Opcodes.CHECKCAST, "[Ljava/lang/Enum;")
                g.static("kotlin/enums/EnumEntriesKt", "enumEntries", "([Ljava/lang/Enum;)$ENTRY_LIST")
                g.mv.visitFieldInsn(Opcodes.PUTSTATIC, name, field, ENTRY_LIST)
            }
            g.mv.visitInsn(Opcodes.RETURN)
        }
    }

    fun declareField(access: Int, name: String, desc: String, signature: String?, value: Any?): FieldVisitor {
        declared[name + desc] = access
        if (value is String && value.length > 21845 && value.toByteArray().size > 65535) decline("long string constant")
        return (if (value != null && shared != null && access and Opcodes.ACC_PRIVATE == 0) shared else cw).visitField(access, name, desc, signature, value)
    }

    /** Writes a method and returns its code if [inline] or the whole class can be copied into another module. */
    fun method(access: Int, name: String, desc: String, self: ClassSymbol?, extra: Int = 0, header: Header? = null, inline: Boolean = false, split: Splitting? = null, late: Boolean = false, code: ((MethodGen) -> Unit)?): MethodNode? {
        if (!signatures.add(name + raw(desc))) decline("conflicting JVM signatures")
        if (name + raw(desc) in finals) decline("member hides one of Any")
        declared[name + raw(desc)] = access
        val flags = access or (header?.access ?: 0)
        val copy = if (code != null && (inline || travels || late)) MethodNode(Opcodes.API_VERSION, flags, name, raw(desc), header?.signature, header?.throws) else null
        if (late) initializer = copy
        if (copy != null && (inline || travels)) copied.add(copy)
        var mv: MethodVisitor = copy ?: cw.visitMethod(flags, name, raw(desc), header?.signature, header?.throws)
        header?.write(mv)
        val whole = if (split == null) null else mv.also { mv = MethodNode(Opcodes.API_VERSION, flags, name, raw(desc), null, null) }
        if (code != null) {
            mv.visitCode()
            val static = access and STATIC != 0
            val env = Env(null, if (!static && symbol != null) Self(symbol, 0) else if (self != null) Self(self, 0, if (self.value) selfDesc(self) else "L${self.jvmName};") else if (!static) Self(Anonymous(this.name), 0) else null, Subst.NONE)
            if (!static) captureFields(env)
            val size = (if (static) 0 else 1) + paramDescs(desc).sumOf { sizeOf(it) } + extra
            val g = MethodGen(this, Code(mv), env, size, desc, name)
            g.inline = inline
            code(g)
            if (access and Opcodes.ACC_BRIDGE == 0) g.variables(
                if (!static) "this" to "L${this.name};" else if (self == null || name == "constructor-impl") null else if (self.value) "arg0" to raw(selfDesc(self)) else "\$this" to "L${self.jvmName};", size,
            )
            mv.visitMaxs(0, 0)
        }
        if (whole != null) { StateMachine(mv as MethodNode, this, split!!).write(whole); mv = whole }
        mv.visitEnd()
        return copy
    }

    /**
     * Writes the methods that other modules can copy. Such a copy is outside
     * the nest, so it reaches private members through public static methods.
     */
    fun openUp() {
        if ((asserts || singles.isNotEmpty()) && initializer == null) clinit { }
        initializer?.let { m ->
            for (code in singles.asReversed()) m.instructions.insert(code.instructions)
            if (asserts) assertionsInit(m)
            if (delegates) {
                val array = MethodNode(Opcodes.API_VERSION)
                delegatedArray(MethodGen(this, Code(array), Env(null, null, Subst.NONE), 0, "()V", "<clinit>"))
                val place = m.instructions.first { it is MethodInsnNode && it.name == PROPERTIES }
                m.instructions.insert(place, array.instructions)
                m.instructions.remove(place)
            }
            if (m !in copied) m.accept(cw)
        }
        for (m in copied) {
            for (insn in m.instructions.toArray()) when (insn) {
                is FieldInsnNode -> {
                    // Each class has its own.
                    if (insn.name == ASSERTIONS_DISABLED) continue
                    val gen = module.shut(insn.owner, insn.name, insn.desc, this) ?: continue
                    val read = insn.opcode == Opcodes.GETFIELD || insn.opcode == Opcodes.GETSTATIC
                    val static = insn.opcode == Opcodes.GETSTATIC || insn.opcode == Opcodes.PUTSTATIC
                    val full = "(" + (if (static) "" else "L${insn.owner};") + if (read) ")${insn.desc}" else "${insn.desc})V"
                    val name = "access$" + (if (read) "get" else "set") + insn.name.replaceFirstChar { it.uppercaseChar() } + "\$p"
                    m.instructions.set(insn, MethodInsnNode(Opcodes.INVOKESTATIC, gen.name, gen.opening(name, full) { it.visitFieldInsn(insn.opcode, insn.owner, insn.name, insn.desc) }, full, gen.isInterface))
                }
                is MethodInsnNode -> {
                    val gen = module.shut(insn.owner, insn.name, insn.desc, this) ?: continue
                    if (insn.name == "<init>") {
                        insn.desc = gen.openConstructor(insn.desc)
                        m.instructions.insertBefore(insn, InsnNode(Opcodes.ACONST_NULL))
                        continue
                    }
                    if (insn.opcode == Opcodes.INVOKESPECIAL && (gen !== this || insn.owner != this.name)) decline("super in an inline function")
                    val full = if (insn.opcode == Opcodes.INVOKESTATIC) insn.desc else "(L${insn.owner};" + insn.desc.substring(1)
                    m.instructions.set(insn, MethodInsnNode(Opcodes.INVOKESTATIC, gen.name, gen.opening("access$${insn.name}", full) { it.visitMethodInsn(insn.opcode, insn.owner, insn.name, insn.desc, insn.itf) }, full, gen.isInterface))
                }
            }
            if (m.tryCatchBlocks.isNotEmpty()) { removeDeadCode(m); holdBack(m) }
            m.accept(cw)
        }
        copied.clear()
    }

    /**
     * K2 leaves a value on the stack when it copies code that stores the value
     * and loads it next. Its handlers cannot cope with one that is there when a
     * `try` starts, so that something has to stand between the two.
     */
    private fun holdBack(m: MethodNode) {
        fun between(n: AbstractInsnNode) = n.opcode < 0 || n.opcode == Opcodes.NOP
        for (start in m.tryCatchBlocks.mapTo(LinkedHashSet()) { it.start }) {
            val load = generateSequence<AbstractInsnNode>(start) { it.next }.firstOrNull { !between(it) } as? VarInsnNode ?: continue
            val store = generateSequence<AbstractInsnNode>(start) { it.previous }.firstOrNull { !between(it) } as? VarInsnNode ?: continue
            if (load.`var` != store.`var` || load.opcode !in Opcodes.ILOAD..Opcodes.ALOAD || store.opcode !in Opcodes.ISTORE..Opcodes.ASTORE) continue
            m.instructions.insertBefore(load, InsnNode(Opcodes.ICONST_0))
            m.instructions.insertBefore(load, InsnNode(Opcodes.POP))
        }
    }

    /** A public method that does one thing only this class can do. */
    private fun opening(own: String, full: String, act: (MethodVisitor) -> Unit): String {
        if (own + full !in declared) write(PUBLIC or STATIC or SYNTHETIC, own, full) { g ->
            atClass(g)
            var at = 0
            for (d in paramDescs(full)) { g.load(d, at); at += sizeOf(d) }
            act(g.mv)
            g.ret(full.substringAfter(')'))
        }
        return own
    }

    private fun openConstructor(desc: String): String {
        val full = desc.substringBefore(')') + MARKER + ")V"
        if ("<init>$full" !in declared) write(PUBLIC or SYNTHETIC, "<init>", full) { g ->
            g.load(OBJECT, 0)
            var at = 1
            for (d in paramDescs(desc)) { g.load(d, at); at += sizeOf(d) }
            g.special(name, "<init>", desc)
            g.ret(NONE)
        }
        return full
    }

    /** Writes a method past [copied], which is being emptied. */
    private fun write(access: Int, own: String, desc: String, code: (MethodGen) -> Unit) {
        val before = travels
        travels = false
        method(access, own, desc, null, code = code)
        travels = before
    }

    /** What the class of a lambda keeps of the code around it. */
    fun capturedFields(b: Body, outer: ClassSymbol?): List<Pair<String, String>> =
        listOfNotNull(outer?.let { "this$0" to "L${it.jvmName};" }) + b.captures.map { l -> b.captureNames.getValue(l) to raw(module.travel(l)) }

    /** Makes the code of a lambda in a class of its own read from its fields what is not in the lambda. */
    fun lambdaEnv(g: MethodGen, b: Body, outer: ClassSymbol?, from: Env) {
        var self: Self? = null
        if (outer != null) {
            val d = "L${outer.jvmName};"
            val slot = g.alloc(d)
            g.load(OBJECT, 0)
            g.mv.visitFieldInsn(Opcodes.GETFIELD, name, "this$0", d)
            g.store(d, slot)
            self = Self(outer, slot)
        }
        g.env = Env(null, self, from.types)
        g.env.early = b.early
        for (l in b.captures) g.env.slots[l] = Slot(-1, slotDesc(l.type), module.closures.isCell(l), b.captureNames.getValue(l))
    }

    fun lambda(parent: String, iface: String, method: String, erased: String, spec: String, e: LambdaExpr, b: Body, outer: ClassSymbol?, from: Env) {
        val fields = capturedFields(b, outer)
        for ((n, d) in fields) declareField(FINAL or SYNTHETIC, n, d, null, null).visitEnd()
        method(if (travels) PUBLIC else 0, "<init>", "(" + fields.joinToString("") { it.second } + ")V", null) { g ->
            var at = 1
            for ((n, d) in fields) { g.load(OBJECT, 0); g.load(d, at); g.mv.visitFieldInsn(Opcodes.PUTFIELD, name, n, d); at += sizeOf(d) }
            g.load(OBJECT, 0)
            if (parent != LAMBDA) g.special(parent, "<init>", "()V") else { g.int(e.frame.inputs.size); g.special(LAMBDA, "<init>", "(I)V") }
            g.ret(NONE)
        }
        val back = spec.substringAfter(')')
        val inputs = e.frame.inputs.map { it.type }
        val signature = if (e.frame.suspends) SignatureWriter().method(emptyList(), inputs + continuation(e.frame.result!!), Builtins.anyOrNull)
            else SignatureWriter().method(emptyList(), inputs, e.frame.result.takeIf { back != NONE }, isBoxed(back))
        // The method of a suspend functional interface keeps its state in a class of its own, as a named function does.
        val split = if (!e.frame.suspends) null else Splitting(e.line, true, true) {
            module.continuation(this, method, spec, name) { g ->
                g.load(OBJECT, 0)
                g.mv.visitFieldInsn(Opcodes.GETFIELD, g.cls.name, "this$0", "L$name;")
                for (d in paramDescs(spec).dropLast(1)) g.default(raw(d))
                g.load(OBJECT, 0)
                g.virtual(name, method, spec)
            }
        }
        fun write(name: String, split: Splitting?, start: (MethodGen) -> Unit) = method(PUBLIC or FINAL, name, spec, null, header = Header(signature, null, emptyList()), inline = name != method, split = split) { g ->
            lambdaEnv(g, b, outer, from)
            checks(g, e, 1, paramDescs(spec))
            var at = 1
            for ((l, d) in e.frame.inputs.zip(paramDescs(spec))) { g.env.slots[l] = Slot(at, d, false); at += sizeOf(d) }
            if (e.frame.suspends) g.continuation = at
            start(g)
            run(g, e.frame, back)
        }
        // K2 puts a lambda in the place of an inline parameter, which can add points where the coroutine is suspended.
        if (split != null && travels && b.captures.any { it.inlineable }) {
            around[method + FOR_INLINE + spec] = method to spec
            write(method + FOR_INLINE, null) { it.nameState(split.state().name, name) }
        }
        write(method, split) { }
        if (fields.isEmpty()) singleton() else if (delegated.isNotEmpty()) clinit { g -> delegatedInit(g) }
        implements(iface, method, spec, erased)
    }

    /** All uses of a class that keeps nothing share one instance. */
    fun singleton() {
        declareField(PUBLIC or STATIC or FINAL, "INSTANCE", "L$name;", null, null).visitEnd()
        clinit { g ->
            if (delegated.isNotEmpty()) delegatedInit(g)
            g.type(Opcodes.NEW, name)
            g.op(Opcodes.DUP)
            g.special(name, "<init>", "()V")
            g.mv.visitFieldInsn(Opcodes.PUTSTATIC, name, "INSTANCE", "L$name;")
        }
    }

    /** The method of the interface for a function that takes and returns what [spec] says, unless that is the one. */
    fun implements(iface: String, method: String, spec: String, erased: String) {
        if (iface == "kotlin/jvm/functions/FunctionN") unpack(spec)
        else if (raw(spec) != raw(erased)) bridge(method, spec, erased)
    }

    /** Takes the arguments of a function with many parameters out of an array. */
    private fun unpack(spec: String) = method(PUBLIC or SYNTHETIC or Opcodes.ACC_BRIDGE or Opcodes.ACC_VARARGS, "invoke", PACKED, null) { g ->
        val params = paramDescs(spec)
        val right = Label()
        g.load(OBJECT, 1)
        g.op(Opcodes.ARRAYLENGTH)
        g.int(params.size)
        g.mv.visitJumpInsn(Opcodes.IF_ICMPEQ, right)
        g.type(Opcodes.NEW, "java/lang/IllegalArgumentException")
        g.op(Opcodes.DUP)
        g.mv.visitLdcInsn("Expected ${params.size} arguments")
        g.special("java/lang/IllegalArgumentException", "<init>", "(Ljava/lang/String;)V")
        g.op(Opcodes.ATHROW)
        g.mv.visitLabel(right)
        g.load(OBJECT, 0)
        for ((i, d) in params.withIndex()) { g.load(OBJECT, 1); g.int(i); g.op(Opcodes.AALOAD); g.coerce(OBJECT, d) }
        g.virtual(name, "invoke", spec)
        g.coerce(spec.substringAfter(')'), OBJECT)
        g.ret(OBJECT)
    }

    /** The method with the descriptor [erased] that an interface calls, which calls the one with [spec]. */
    fun bridge(method: String, spec: String, erased: String) = method(PUBLIC or SYNTHETIC or Opcodes.ACC_BRIDGE, method, erased, null) { g ->
        g.load(OBJECT, 0)
        var at = 1
        for ((d, own) in paramDescs(erased).zip(paramDescs(spec))) { g.load(d, at); g.coerce(d, own); at += sizeOf(d) }
        g.virtual(name, method, spec)
        g.coerce(spec.substringAfter(')'), erased.substringAfter(')'))
        g.ret(erased.substringAfter(')'))
    }

    /** Stands for a class without a symbol, so that its fields can be read. */
    private class Anonymous(override val jvmName: String) : ClassSymbol("/$jvmName", Origin.SOURCE) {
        override val kind get() = ClassKind.CLASS
        override val modality get() = Modality.FINAL
        override val visibility get() = Visibility.LOCAL
        override val outer: ClassSymbol? get() = null
        override val params: List<TypeParam> get() = emptyList()
        override val supertypes: List<ClassType> get() = emptyList()
        override val constructors: List<FunctionSymbol> get() = emptyList()
        override fun functions(name: String): List<FunctionSymbol> = emptyList()
        override fun properties(name: String): List<PropertySymbol> = emptyList()
        override fun nested(name: String): ClassSymbol? = null
        override val companion: ClassSymbol? get() = null
        override val memberNames: Set<String> get() = emptySet()
    }

    fun clinit(code: (MethodGen) -> Unit) {
        method(STATIC, "<clinit>", "()V", null, late = true) { g ->
            code(g)
            g.ret(NONE)
        }
    }

    private fun access(v: Visibility): Int = when (v) {
        Visibility.PRIVATE -> Opcodes.ACC_PRIVATE
        Visibility.PROTECTED -> Opcodes.ACC_PROTECTED
        else -> PUBLIC
    }

    // ---- functions ----

    /** Java sees no nullability of private members and of what is inside a local class. */
    private fun hints(v: Visibility, types: List<Type>, descs: List<String>): List<String?> =
        types.indices.map { i -> if (v == Visibility.PRIVATE || symbol?.nameless == true || isPrimitive(raw(descs[i])) || descs[i] == NONE) null else nullability(types[i]) }

    private fun isBoxed(d: String) = !isPrimitive(d) && !isMarked(d)

    /** The header of the static method of a value class, by the one of the method on the box. */
    fun Header.onValue(c: SourceClass, desc: String): Header {
        val w = SignatureWriter()
        val self = w.method(emptyList(), listOf(c.self), null)?.let { it.substring(1, it.length - 2) }
        val own = signature ?: raw(desc)
        val at = own.indexOf('(') + 1
        return Header(if (self == null && signature == null) null else own.substring(0, at) + (self ?: heldDesc(c)) + own.substring(at), result, listOf(null) + params, notes, hidden = hidden,
            paramNotes = if (paramNotes.isEmpty()) emptyList() else listOf(emptyList<Note>()) + paramNotes, traits = traits)
    }

    fun header(f: FunctionSymbol, name: String, desc: String, seen: Boolean = true): Header {
        val result = if (f.isSuspend) Builtins.anyOrNull else f.result
        val params = (f.composition?.full ?: f).inputs + listOfNotNull(if (f.isSuspend) continuation(f.result) else null)
        val back = desc.substringAfter(')')
        val hidden = f.isHidden || f.traits?.synthetic == true || f.isInline && f.typeParams.any { it.reified }
        val signature = SignatureWriter(suppresses(f.notes, f.owner)).method(f.typeParams, params, result.takeIf { back != NONE }, isBoxed(back), seen && wildcards(f))
        return Header(if (hidden && !f.isInline) null else if (seen) collectionSignature(f, name, desc, signature) else signature, hints(if (hidden) Visibility.PRIVATE else f.visibility, listOf(result), listOf(back))[0], hints(if (hidden) Visibility.PRIVATE else f.visibility, if (f.receiver == null && asked(f, paramDescs(desc))) params.toMutableList().also { it[0] = it[0].with(true) } else params, paramDescs(desc)), f.notes, hidden = hidden, paramNotes = notes(f), traits = f.traits)
    }

    private fun notes(f: FunctionSymbol): List<List<Note>> = if (f.params.all { it.notes.isEmpty() }) emptyList() else placed(f.contexts, if (f.receiver != null) emptyList<Note>() else null, f.params.map { it.notes }) + if (f.isSuspend) listOf(emptyList()) else emptyList()

    /** The generic signature of a static method with the code of a member, which takes the instance as its first parameter. */
    fun staticSignature(c: SourceClass, s: CallableSymbol, setter: Boolean = false): String? {
        val outer = renamed(c.params, s.typeParams)
        val known = if (outer === c.params) Subst.NONE else Subst.of(c.params, outer.map { it.type })
        val types = (listOf(c.self) + if (s is FunctionSymbol) s.inputs else (s as PropertySymbol).inputs).map(known::invoke)
        val w = SignatureWriter(suppresses(if (s is FunctionSymbol) s.notes else emptyList(), c))
        // The bounds of the member can name a parameter of the class.
        val own = if (outer === c.params) s.typeParams else s.typeParams.map { p -> TypeParam(p.name, p.variance, p.reified).also { it.boundsBy { p.bounds.map(known::invoke) } } }
        return when {
            s is FunctionSymbol && s.isSuspend -> w.method(outer + own, types + continuation(known(s.result)), Builtins.anyOrNull)
            s is FunctionSymbol -> w.method(outer + own, types, known(s.result).takeIf { s.resultDesc() != NONE }, !isPrimitive(s.resultDesc()))
            setter -> w.method(outer + own, types + known((s as PropertySymbol).type), null)
            else -> w.method(outer + own, types, known((s as PropertySymbol).type), !isPrimitive(getterDesc(s).substringAfter(')')))
        }
    }

    /** The type parameters of a class for a method that has [own] ones too. K2 gives those with the name of another a new one. */
    private fun renamed(all: List<TypeParam>, own: List<TypeParam>): List<TypeParam> {
        if (all.none { p -> own.any { it.name == p.name } }) return all
        val taken = (all + own).mapTo(HashSet()) { it.name }
        val result = all.map { p ->
            if (own.none { it.name == p.name }) TypeParam(p.name, p.variance, p.reified)
            else TypeParam(generateSequence(1) { it + 1 }.map { "${p.name}_I$it" }.first(taken::add), p.variance, p.reified)
        }
        val known = Subst.of(all, result.map { it.type })
        for ((i, p) in all.withIndex()) result[i].boundsBy { p.bounds.map(known::invoke) }
        return result
    }

    private fun continuation(t: Type) = ClassType(module.module.library.classOrNull("kotlin/coroutines/Continuation")!!, listOf(Arg(Variance.INV, t)), false)

    /** Java declares these with wildcards that Kotlin would leave out. */
    private fun wildcards(f: FunctionSymbol): Boolean = f.isOverride && (f.name == "addAll" || f.name == "putAll") && f.owner!!.ancestry.keys.any {
        f.name == "addAll" && (it.id == "kotlin/collections/MutableCollection" || it.id == "kotlin/collections/MutableList") || f.name == "putAll" && it.id == "kotlin/collections/MutableMap"
    }

    fun getterHeader(p: PropertySymbol): Header {
        val desc = boxDesc(p, getterDesc(p))
        val receiver = (p.composition?.full ?: p).let { if (it is FunctionSymbol) it.inputs else p.inputs }
        val hidden = p.isHidden || p.getter?.traits?.synthetic == true
        val back = desc.substringAfter(')')
        val signature = if (hidden && !p.isInline) null else SignatureWriter(suppresses(emptyList(), p.owner)).method(p.typeParams, receiver, p.type, isBoxed(back))
        return Header(signature, hints(if (hidden) Visibility.PRIVATE else p.visibility, listOf(p.type), listOf(back))[0], hints(if (hidden) Visibility.PRIVATE else p.visibility, receiver, paramDescs(desc)), p.getterNotes, deprecated = p.deprecated, hidden = hidden, traits = p.getter?.traits)
    }

    fun setterHeader(p: PropertySymbol): Header {
        val params = p.inputs + p.type
        val hidden = p.isHidden || p.setter?.traits?.synthetic == true
        val signature = if (hidden && !p.isInline) null else SignatureWriter(suppresses(emptyList(), p.owner)).method(p.typeParams, params, null)
        return Header(signature, null, hints(if (hidden) Visibility.PRIVATE else p.setterVisibility, params, paramDescs(boxDesc(p, setterDesc(p)))), p.setterNotes, deprecated = p.deprecated, hidden = hidden, traits = p.setter?.traits,
            paramNotes = if (p.setterParamNotes.isEmpty()) emptyList() else params.dropLast(1).map { emptyList<Note>() } + listOf(p.setterParamNotes))
    }

    /** Binds receiver and parameters to the slots they arrive in. */
    private fun bind(g: MethodGen, frame: Frame, first: Int, descs: List<String>) {
        var at = first
        for ((i, l) in frame.inputs.withIndex()) {
            g.env.slots[l] = Slot(at, descs[i], false)
            at += sizeOf(descs[i])
        }
    }

    /** Whether Java can ask the function about any object, although its parameter does not admit null. */
    private fun asked(f: FunctionSymbol, descs: List<String>): Boolean = asked(f) && descs.firstOrNull() == OBJECT && !admitsNull(f.params[0].type)

    fun asked(f: FunctionSymbol): Boolean =
        f.isOverride && asks.keys.any { it.substringAfterLast('.').substringBefore('/') == f.name } &&
            f.owner!!.ancestry.keys.any { it.id.startsWith("kotlin/collections/") && it.memberNames.contains(f.name) }

    /** A Kotlin collection of values that cannot be null answers a question about null, which only foreign code can ask. */
    private fun absent(g: MethodGen, f: FunctionSymbol, first: Int, descs: List<String>) {
        if (!asked(f, descs)) return
        for (i in 0 until if (f.name == "remove") f.params.size else 1) {
            if (descs[i] != OBJECT || admitsNull(f.params[i].type)) continue
            val fine = Label()
            g.load(OBJECT, first + i)
            g.mv.visitJumpInsn(Opcodes.IFNONNULL, fine)
            val r = f.desc().substringAfter(')')
            if (f.name == "getOrDefault") { g.load(descs[1], first + 1); g.coerce(descs[1], r) } else if (r == "I") g.int(-1) else g.default(r)
            g.ret(r)
            g.mv.visitLabel(fine)
        }
    }

    fun checks(g: MethodGen, f: FunctionSymbol, first: Int, descs: List<String>) {
        val private = f.visibility == Visibility.PRIVATE
        if (private && !f.isOperator && !f.isHiddenConstructor || f.visibility == Visibility.LOCAL || f.isSuspend) return
        var at = first
        for ((i, t) in f.inputs.withIndex()) {
            val receiver = i == f.contexts && f.receiver != null
            // A composable function gives a parameter its default itself.
            if (f.composable && !receiver && f.params.getOrNull(if (f.receiver != null && i > f.contexts) i - 1 else i)?.default == true) { at += sizeOf(descs[i]); continue }
            if (refusesNull(descs[i], t) && (receiver || !private || !f.isOperator)) check(g, at, if (receiver) receiverName(f, f.binaryName()) else inputName(f.params, if (f.receiver != null && i > f.contexts) i - 1 else i, f.contexts))
            at += sizeOf(descs[i])
        }
    }

    /** The name of a parameter in the message about a null. A context parameter without a name takes that of its class. */
    private fun inputName(params: List<Param>, at: Int, contexts: Int): String {
        fun base(t: Type): String = when (t) {
            is ParamType -> (t.param.bounds.firstOrNull { b -> b.classType?.symbol?.isInterface == false } ?: t.param.bounds[0]).let(::base)
            is FlexType -> base(t.upper)
            else -> t.classType!!.symbol.name
        }
        if (at >= contexts || params[at].name != "_") return params[at].name
        val name = base(params[at].type)
        val same = (0 until contexts).filter { params[it].name == "_" && base(params[it].type) == name }
        return "\$context-$name" + if (same.size == 1) "" else "$" + (same.indexOf(at) + 1)
    }

    /** Checks the context values and the receiver of an accessor. */
    private fun checkInputs(g: MethodGen, p: PropertySymbol, method: String, first: Int, descs: List<String>) {
        var at = first
        for ((i, t) in p.inputs.withIndex()) {
            if (refusesNull(descs[i], t)) check(g, at, if (i < p.contexts) inputName(p.contextParams, i, p.contexts) else receiverName(p, method))
            at += sizeOf(descs[i])
        }
    }

    /** What K2 calls the receiver of an extension. The method that it puts in the place of one for a value class has another name for it. */
    private fun receiverName(s: CallableSymbol, method: String) = if (s.onValue || '-' in method || s is FunctionSymbol && s.explicitName && s.mangled != null) "\$this\$${s.name}" else "<this>"

    /** Checks what a functional interface passes to a lambda. */
    private fun checks(g: MethodGen, e: LambdaExpr, first: Int, descs: List<String>) {
        if (e.copied) return
        var at = first
        for ((i, l) in e.frame.inputs.withIndex()) {
            val name = if (l === e.frame.receiver) "<this>" else if (l.name == "_") "<unused var>" else if (l.name == "\$destruct") "<destruct>" else l.name
            if (!isMarked(descs[i]) && refusesNull(descs[i], settled(l.type))) check(g, at, name)
            at += sizeOf(descs[i])
        }
    }

    /** Whether a caller from Java can pass a null that the parameter does not admit. */
    fun refusesNull(desc: String, t: Type): Boolean = !isPrimitive(raw(desc)) && !admitsNull(t) && t !is FlexType && !(isMarked(desc) && holdsNull(valueType(t)!!.symbol))

    fun check(g: MethodGen, slot: Int, name: String) {
        if (!module.module.options.checksParameters) return
        g.load(OBJECT, slot)
        g.mv.visitLdcInsn(name)
        g.static("kotlin/jvm/internal/Intrinsics", "checkNotNullParameter", "(${OBJECT}Ljava/lang/String;)V")
    }

    /** Runs a body to its end. Falling off it returns from a function that returns Unit. */
    fun run(g: MethodGen, frame: Frame, result: String) {
        g.result = result
        if (frame.symbol?.isTailrec == true) g.repeatable(frame)
        g.whole = frame.body!!.real is Block
        g.gen(frame.body!!, NONE)
        if (!frame.body!!.type.isClass("kotlin/Nothing") || frame.result?.let { isUnit(settled(it)) } != false) { g.at(frame.end); g.coerce(NONE, result); g.ret(result) }
    }

    fun function(f: FunctionSymbol) {
        val desc = f.desc()
        val name = f.binaryName()
        val frame = f.frame!!
        val static = f.standsAlone
        // The members of a value class are static methods on the value.
        val self = if (f.onValue) selfDesc(f.owner!!) else null
        var a = access(f.visibility) or if (static) STATIC or FINAL else if (self != null) STATIC else 0
        if (!static && !isInterface && (f.modality == Modality.FINAL || f.visibility == Visibility.PRIVATE)) a = a or FINAL
        a = a or varargs(f)
        val first = if (static) 0 else if (self != null) sizeOf(self) else 1
        val own = boxDesc(f, desc)
        // Java sees an override only as the method of the box.
        val header = if (self != null) header(f, name, own, seen = false).onValue(f.owner as SourceClass, own) else header(f, name, own)
        var copy: MethodNode? = null
        if (f.modality == Modality.ABSTRACT) method(a or Opcodes.ACC_ABSTRACT, name, desc, null, header = header, code = null)
        else if (f.isExternal && f.traits?.static == true && (f.owner as? SourceClass)?.companionObject == true) method(a, name, desc, null, header = header) { g ->
            // The native method is the static one.
            var at = 1
            for (d in paramDescs(desc)) { g.load(d, at); at += sizeOf(d) }
            g.static(f.owner!!.outer!!.jvmName, name, desc)
            g.ret(desc.substringAfter(')'))
        }
        else if (f.isExternal) method(a or Opcodes.ACC_NATIVE, name, desc, null, header = header, code = null)
        else if (f.isSuspend) copy = suspendFunction(f, a, name, desc, header)
        else copy = method(a, name, desc, f.owner.takeIf { self != null }, header = header, inline = f.isInline && f.visibility != Visibility.PRIVATE) { g ->
            val descs = paramDescs(boxDesc(f, desc))
            bind(g, frame, first, descs)
            absent(g, f, first, descs)
            checks(g, f, first, descs)
            run(g, frame, desc.substringAfter(')'))
        }
        if (self != null && f.isOverride) onBox(f, a, boxName(f), name, desc, header(f, boxName(f), own))
        if (!f.composable && f.params.any { it.default }) defaults(f, frame, name, desc, copy.takeIf { f.isInline })
        if (f.traits?.overloads == true) overloads(f, name, desc)
    }

    /** The class by which other modules give the composable functions of [c] their defaults. */
    private fun composeDefaults(c: SourceClass) {
        val out = module.composeDefaults(this)
        for (f in c.allDeclaredFunctions) if (f.defaultsApart) {
            if (f.visibility == Visibility.PRIVATE) continue
            val target = defaultsOf(f).composition!!.full!!
            val own = defaultsMethod(f)
            val desc = own.desc()
            out.method(access(f.visibility.takeIf { it == Visibility.INTERNAL } ?: Visibility.PUBLIC) or STATIC or FINAL, own.binaryName(), desc, null) { g ->
                val descs = paramDescs(desc)
                val slots = descs.runningFold(0) { at, d -> at + sizeOf(d) }
                val inputs = f.params.size - f.contexts
                fun pass(i: Int) = g.load(descs[i], slots[i])
                pass(inputs)
                for (i in inputs + 1 until own.params.size) pass(i)
                for (i in 0 until inputs) pass(i)
                val composer = own.params.size
                pass(composer)
                val words = changeWords(slots(own, own.params))
                // What the caller knows about the parameters is where the function looks for it only if there are no receivers.
                val same = f.contexts == 0 && f.receiver == null
                for (i in 0 until changeWords(slots(target, f.params))) if (same) pass(composer + 1 + i) else g.int(0)
                for (i in 0 until masks(f.params, f.contexts)) pass(composer + 1 + words + i)
                val to = target.desc()
                if (isInterface) g.iface(this.name, target.binaryName(), to) else g.virtual(this.name, target.binaryName(), to)
                g.ret(to.substringAfter(')'))
            }
        }
    }

    /** The methods with fewer parameters that call one with defaults. */
    private fun overloads(f: FunctionSymbol, name: String, desc: String) {
        val full = paramDescs(desc)
        val wide = carried(full, f.firstParam(full.size), f)
        val first = if (f.standsAlone) 0 else 1
        for (w in shorter(f)) {
            val own = w.desc()
            var a = access(f.visibility) or if (first == 0) STATIC else 0
            if (!isInterface) a = a or FINAL
            a = a or varargs(w)
            method(a, name, own, null, header = header(w, name, own)) { g ->
                val descs = paramDescs(own)
                checks(g, w, first, descs)
                if (first > 0) g.load(OBJECT, 0)
                var at = first
                var next = 0
                fun pass(to: String) { val d = descs[next++]; g.load(d, at); g.coerce(d, to); at += sizeOf(d) }
                val shift = f.firstParam(wide.size)
                for ((i, d) in wide.withIndex()) if (f.params.getOrNull(i - shift).let { it == null || it in w.params }) pass(d) else g.default(d)
                g.omit(f) { it !in w.params }
                g.static(this.name, "$name\$default", defaultDesc(f, desc), isInterface)
                g.ret(desc.substringAfter(')'))
            }
        }
    }

    /** One mask bit for each parameter that takes its default, and what a call puts behind the masks. */
    private fun MethodGen.omit(f: FunctionSymbol, isLeft: (Param) -> Boolean) {
        for (word in f.params.chunked(32)) int(word.foldIndexed(0) { i, mask, p -> if (isLeft(p)) mask or (1 shl i) else mask })
        op(Opcodes.ACONST_NULL)
    }

    /**
     * Java calls a member of a companion on the class around it, by a static
     * method that hands over to the companion.
     */
    private fun standIns(companion: SourceClass) {
        fun standIn(visibility: Visibility, name: String, desc: String, header: Header, varargs: Int, native: Boolean = false) {
            val a = access(visibility) or STATIC or (if (isInterface) 0 else FINAL) or varargs
            if (native) method(a or Opcodes.ACC_NATIVE, name, desc, null, header = header, code = null)
            else method(a, name, desc, null, header = header) { g ->
                g.mv.visitFieldInsn(Opcodes.GETSTATIC, this.name, companion.name, "L${companion.jvmName};")
                var at = 0
                for (d in paramDescs(desc)) { g.load(d, at); at += sizeOf(d) }
                g.virtual(companion.jvmName, name, desc)
                g.ret(desc.substringAfter(')'))
            }
        }
        for (f in companion.allDeclaredFunctions) {
            if (f.traits?.static != true || f.isInline && (f.visibility == Visibility.PRIVATE || f.typeParams.any { it.reified })) continue
            val name = f.binaryName()
            for (w in listOf(f) + if (f.traits!!.overloads) shorter(f) else emptyList()) standIn(f.visibility, name, w.desc(), header(w, name, w.desc()), varargs(w), f.isExternal && w === f)
        }
        for (p in companion.allDeclaredProperties) {
            p.getter?.let { if (it.traits?.static == true) standIn(p.visibility, it.name, getterDesc(p), getterHeader(p), 0) }
            p.setter?.let { if (it.traits?.static == true) standIn(p.setterVisibility, it.name, setterDesc(p), setterHeader(p), 0) }
        }
    }

    /**
     * Going on after a suspension calls the function again. The call must reach
     * this very body, so one that can be overridden has it in a static method.
     * Another module that inlines the function needs its code before the split,
     * which is the result.
     */
    private fun suspendFunction(f: FunctionSymbol, access: Int, name: String, desc: String, header: Header): MethodNode? {
        val frame = f.frame!!
        val captures = travels && symbol is SourceClass && module.closures.of(symbol)?.captures.orEmpty().any { it.inlineable }
        val inline = f.isInline && f.visibility != Visibility.PRIVATE
        val open = f.owner != null && f.visibility != Visibility.PRIVATE && f.modality != Modality.FINAL && f.owner!!.modality != Modality.FINAL
        // In a value class the instance is the first of the parameters.
        val instance = f.owner?.jvmName.takeIf { !f.standsAlone && !f.onValue }
        val holder = f.owner.takeIf { open || f.onValue }
        val body = if (open) "$name\$suspendImpl" else name
        val full = if (open) "(L$instance;" + desc.substring(1) else desc
        val splitting = splitting(f, body, full, instance, open || instance == null)
        around[name + FOR_INLINE + desc] = name to desc
        fun whole(access: Int, name: String) = method(access, name, desc, f.owner.takeIf { f.onValue }, header = header, inline = inline || captures) { g ->
            val first = if (f.onValue) sizeOf(selfDesc(f.owner!!)) else if (instance == null) 0 else 1
            val descs = paramDescs(boxDesc(f, desc))
            bind(g, frame, first, descs)
            g.continuation = first + descs.sumOf { sizeOf(it) } - 1
            g.env.only = f.typeParams.singleOrNull()?.let { it to it.type }
            if (captures) g.nameState(splitting.state().name, instance!!)
            run(g, frame, f.unboxedResult() ?: OBJECT)
        }
        // Nothing can call a function with reified parameters, so it has no state either.
        if (f.isInline && f.typeParams.any { it.reified }) return whole(access, name)
        fun write(access: Int, header: Header?) = method(access, body, full, holder, header = header, split = splitting) { g ->
            if (open) captureFields(g.env)
            val first = if (f.onValue) sizeOf(selfDesc(f.owner!!)) else if (instance == null) 0 else 1
            val descs = paramDescs(boxDesc(f, desc))
            bind(g, frame, first, descs)
            g.continuation = first + descs.sumOf { sizeOf(it) } - 1
            g.env.only = f.typeParams.singleOrNull()?.let { it to it.type }
            run(g, frame, f.unboxedResult() ?: OBJECT)
        }
        if (!open) {
            // This comes first, because it decides that the classes in the body have to be fit for another module.
            val copy = if (captures) whole(access, name + FOR_INLINE) else if (inline) whole(Opcodes.ACC_PRIVATE or FINAL or (access and STATIC), name + FOR_INLINE) else null
            write(access, header)
            return copy
        }
        if (captures) decline("inline parameter in an open suspend function")
        method(access, name, desc, null, header = header) { g ->
            g.load(OBJECT, 0)
            var at = 1
            for (d in paramDescs(desc)) { g.load(d, at); at += sizeOf(d) }
            g.static(this.name, body, full, isInterface)
            g.ret(OBJECT)
        }
        write((if (isInterface) PUBLIC else 0) or STATIC or SYNTHETIC, notes(f).let { n -> Header(staticSignature(f.owner as SourceClass, f), null, List(n.size + 1) { null }, f.notes, paramNotes = if (n.isEmpty()) n else listOf(emptyList<Note>()) + n, throws = f.throws) })
        return null
    }

    /** [static] functions take the instance, if there is one, as their first parameter. */
    private fun splitting(f: FunctionSymbol, name: String, desc: String, instance: String?, static: Boolean): Splitting {
        val ast = f.file!!.ast
        return Splitting(ast.line(ast.start(f.node)), true, instance != null) {
            module.continuation(this, name, desc, instance, f.visibility == Visibility.LOCAL, travels || f.isInline && f.visibility != Visibility.PRIVATE) { g ->
                if (instance != null) { g.load(OBJECT, 0); g.mv.visitFieldInsn(Opcodes.GETFIELD, g.cls.name, "this$0", "L$instance;") }
                for (d in paramDescs(desc).drop(if (instance != null && static) 1 else 0).dropLast(1)) g.default(raw(d))
                g.load(OBJECT, 0)
                val opcode = if (static) Opcodes.INVOKESTATIC else if (isInterface) Opcodes.INVOKEINTERFACE else Opcodes.INVOKEVIRTUAL
                val a = Access(opcode, this.name, name, desc, if (static) desc else "(L${this.name};" + desc.substring(1), isInterface)
                if (!module.nests && f.visibility == Visibility.PRIVATE) g.static(this.name, module.accessor(this.name, a), a.full, isInterface) else g.mv.visitMethodInsn(opcode, this.name, name, desc, isInterface)
                f.unboxedResult()?.let { g.boxFinished(it) }
            }
        }
    }

    /** An override in a value class needs a method on the box too, for calls that see only the supertype. */
    private fun onBox(s: CallableSymbol, access: Int, name: String, target: String, desc: String, header: Header?) {
        val own = boxDesc(s, desc)
        method(access and STATIC.inv(), name, own, null, header = header) { g ->
            g.load(OBJECT, 0)
            g.coerce("L${this.name};", selfDesc(s.owner!!))
            var at = 1
            for (d in paramDescs(own)) { g.load(d, at); at += sizeOf(d) }
            g.static(this.name, target, desc)
            g.ret(desc.substringAfter(')'))
        }
    }

    /** Fills in the parameters whose bit is set in the mask, then calls the function itself. */
    private fun defaults(f: FunctionSymbol, frame: Frame, name: String, desc: String, copy: MethodNode?) {
        val full = defaultDesc(f, desc)
        val access = if (f.visibility == Visibility.PRIVATE) 0 else PUBLIC
        method(access or STATIC or SYNTHETIC or if (isInterface && access == 0) PUBLIC else 0, "$name\$default", full, f.owner.takeIf { !f.standsAlone }, header = defaultsHeader(f), inline = copy != null) { g ->
            val first = if (f.standsAlone) 0 else if (f.onValue) sizeOf(selfDesc(f.owner!!)) else 1
            val own = paramDescs(boxDesc(f, desc))
            val descs = carried(own, f.firstParam(own.size), f)
            val line = if (f.node < 0) 0 else f.file!!.ast.declared(f.node)
            g.at(line)
            if (f.owner != null && f.owner!!.modality != Modality.FINAL) {
                val fine = Label()
                g.load(OBJECT, first + descs.sumOf { sizeOf(it) } + (f.params.size + 31) / 32)
                g.mv.visitJumpInsn(Opcodes.IFNULL, fine)
                g.type(Opcodes.NEW, "java/lang/UnsupportedOperationException")
                g.op(Opcodes.DUP)
                g.mv.visitLdcInsn("Super calls with default arguments not supported in this target, function: ${f.name}")
                g.special("java/lang/UnsupportedOperationException", "<init>", "(Ljava/lang/String;)V")
                g.op(Opcodes.ATHROW)
                g.mv.visitLabel(fine)
            }
            bind(g, frame, first, descs)
            if (f.isSuspend) g.continuation = first + descs.sumOf { sizeOf(it) } - 1
            g.at(line)
            fill(g, f, frame, first, descs)
            g.at(line)
            if (copy != null) return@method splice(g, copy, first, descs, own)
            if (first > 0) g.load(if (f.onValue) selfDesc(f.owner!!) else OBJECT, 0)
            var at = first
            for ((i, d) in descs.withIndex()) { g.load(d, at); g.coerce(d, own[i]); at += sizeOf(d) }
            if (first == 0 || f.onValue) g.static(this.name, name, desc) else if (isInterface) g.iface(this.name, name, desc) else g.virtual(this.name, name, desc)
            g.ret(desc.substringAfter(')'))
        }
    }

    /**
     * Continues with the body of an inline function. K2 copies `f$default` for
     * a call that leaves out an argument, and does not look any further.
     */
    private fun splice(g: MethodGen, body: MethodNode, first: Int, descs: List<String>, own: List<String>) {
        val slots = HashMap<Int, Int>()
        var at = first
        var old = first
        for ((d, o) in descs.zip(own)) {
            var slot = at
            if (raw(d) != raw(o)) { g.load(d, at); g.coerce(d, o); slot = g.alloc(o); g.store(o, slot) }
            slots[old] = slot
            at += sizeOf(d)
            old += sizeOf(o)
        }
        val shift = g.alloc(NONE) - old
        fun moved(slot: Int) = if (slot < first) slot else slots[slot] ?: slot + shift
        val to = object : MethodVisitor(Opcodes.API_VERSION, g.mv) {
            override fun visitVarInsn(opcode: Int, slot: Int) = super.visitVarInsn(opcode, moved(slot))
            override fun visitIincInsn(slot: Int, increment: Int) = super.visitIincInsn(moved(slot), increment)
        }
        body.instructions.resetLabels()
        for (t in body.tryCatchBlocks) t.accept(to)
        body.instructions.accept(to)
    }

    private fun fill(g: MethodGen, f: FunctionSymbol, frame: Frame, first: Int, descs: List<String>) {
        val shift = f.firstParam(descs.size)
        val masks = first + descs.sumOf { sizeOf(it) }
        for ((i, p) in f.params.withIndex()) {
            if (!p.default) continue
            val given = Label()
            g.load("I", masks + i / 32)
            g.int(1 shl (i % 32))
            g.op(Opcodes.IAND)
            g.mv.visitJumpInsn(Opcodes.IFEQ, given)
            g.arg(frame.defaults.getValue(frame.params[i]), p.type, descs[i + shift])
            g.store(descs[i + shift], first + descs.take(i + shift).sumOf { sizeOf(it) })
            g.mv.visitLabel(given)
        }
    }

    // ---- closures ----

    /** Binds what a closure captured to its leading parameters. Returns the next free slot. */
    /** Gives slots to what a lambda captures. It arrives as the variable was declared, whatever a reified parameter in its type stands for. */
    private fun captured(g: MethodGen, b: Body): Int {
        var at = if (b.usesThis) 1 else 0
        for (l in b.captures) {
            val d = slotDesc(l.type)
            val cell = module.closures.isCell(l)
            g.env.slots[l] = Slot(at, d, cell)
            g.arriving[l] = if (l.name.startsWith("this$")) l.name else "$" + l.name
            at += if (cell) 1 else sizeOf(d)
        }
        return at
    }

    /** The names of the methods for references. */
    private val references = HashSet<String>()

    /** The name of a method for something with the name [own] in the code [outer]. */
    private fun nameWithin(outer: String, own: String): String {
        val base = sanitize(outer) + "$" + own
        return if (base !in references && locals.values.none { it == base }) base else "$base$${serial++}"
    }

    /** The method that calls the function of a reference with what the interface passes, after what the code [from] has captured. */
    fun referenceMethod(from: MethodGen, desc: String, params: List<String>, receiver: String?, e: FunctionRef, b: Body?, back: String): String {
        val name = if (e.fn.isConstructor) sanitize(from.plainName) + "\$lambda\$${serial++}" else nameWithin(from.plainName, sanitize(e.fn.name))
        references.add(name)
        method(Opcodes.ACC_PRIVATE or STATIC or SYNTHETIC or if (isInterface) 0 else FINAL, name, desc, null) { g ->
            g.env = Env(null, if (b?.usesThis == true) Self(from.env.self!!.cls, 0) else null, from.env.types)
            b?.let { g.env.early = it.early }
            var at = if (b == null) 0 else captured(g, b)
            if (receiver != null) { g.env.slots[e.receiver!!] = Slot(at, receiver, false); at += sizeOf(receiver) }
            for ((i, l) in e.inputs.withIndex()) {
                if (refusesNull(params[i], settled(l.type))) check(g, at, "p$i")
                g.env.slots[l] = Slot(at, params[i], false)
                at += sizeOf(params[i])
            }
            g.gen(e.call, back)
            g.ret(back)
        }
        return name
    }

    fun lambdaMethod(outer: String, home: Pair<String, String>, desc: String, params: List<String>, e: LambdaExpr, b: Body, back: String, from: Env): String {
        val name = sanitize(outer.trim('<', '>')) + "\$lambda\$${serial++}"
        around[name + desc] = home
        method(Opcodes.ACC_PRIVATE or STATIC or SYNTHETIC or if (isInterface) 0 else FINAL, name, desc, null) { g ->
            g.env = Env(null, if (b.usesThis) Self(from.self!!.cls, 0) else null, from.types)
            g.env.early = b.early
            var at = captured(g, b)
            checks(g, e, at, params)
            for ((i, l) in e.frame.inputs.withIndex()) {
                val d = params[i]
                g.env.slots[l] = Slot(at, d, false)
                at += sizeOf(d)
            }
            run(g, e.frame, back)
        }
        return name
    }

    fun accessor(own: String, a: Access) {
        val constructor = a.name == "<init>"
        val access = PUBLIC or SYNTHETIC or if (constructor) 0 else if (isInterface) STATIC else STATIC or FINAL
        method(access, if (constructor) a.name else own, a.full, null) { g ->
            atClass(g)
            var at = if (constructor) 1 else 0
            if (constructor) g.load(OBJECT, 0)
            for (d in if (constructor) paramDescs(a.desc) else paramDescs(a.full)) { g.load(d, at); at += sizeOf(d) }
            val isPrivate = !module.nests && (a.opcode == Opcodes.INVOKEVIRTUAL || a.opcode == Opcodes.INVOKEINTERFACE) && a.holder == name && (declared[a.name + raw(a.desc)] ?: 0) and Opcodes.ACC_PRIVATE != 0
            if (isPrivate) g.special(name, a.name, a.desc, a.itf) else if (a.desc[0] == '(') g.mv.visitMethodInsn(a.opcode, a.holder, a.name, a.desc, a.itf) else g.mv.visitFieldInsn(a.opcode, a.holder, a.name, a.desc)
            g.ret(a.full.substringAfter(')'))
        }
    }

    /** Implements the interface [c] by a function object. For an interface in Kotlin it is equal to every other wrapper of that function. */
    fun adapter(c: ClassSymbol, function: String, method: String, arity: Int, erased: String) {
        val delegate = "getFunctionDelegate"
        val gen = this
        gen.declareField(Opcodes.ACC_PRIVATE or FINAL or SYNTHETIC, "function", "L$function;", null, null).visitEnd()
        gen.method(if (gen.travels) PUBLIC else 0, "<init>", "(L$function;)V", null) { g ->
            check(g, 1, "function")
            g.load(OBJECT, 0)
            g.special("java/lang/Object", "<init>", "()V")
            g.load(OBJECT, 0)
            g.load(OBJECT, 1)
            g.mv.visitFieldInsn(Opcodes.PUTFIELD, gen.name, "function", "L$function;")
            g.ret(NONE)
        }
        gen.method(PUBLIC or FINAL, method, erased, null) { g ->
            g.load(OBJECT, 0)
            g.mv.visitFieldInsn(Opcodes.GETFIELD, gen.name, "function", "L$function;")
            g.wrapped(function, arity, erased)
        }
        if (c.origin == Origin.JAVA) return
        gen.method(PUBLIC or FINAL, delegate, "()Lkotlin/Function;", null) { g ->
            g.load(OBJECT, 0)
            g.mv.visitFieldInsn(Opcodes.GETFIELD, gen.name, "function", "L$function;")
            g.ret(OBJECT)
        }
        gen.method(PUBLIC or FINAL, "equals", "($OBJECT)Z", null) { g ->
            val different = Label()
            for (t in listOf(c.jvmName, ADAPTER)) {
                g.load(OBJECT, 1)
                g.type(Opcodes.INSTANCEOF, t)
                g.mv.visitJumpInsn(Opcodes.IFEQ, different)
            }
            g.load(OBJECT, 0)
            g.virtual(gen.name, delegate, "()Lkotlin/Function;")
            g.load(OBJECT, 1)
            g.type(Opcodes.CHECKCAST, ADAPTER)
            g.iface(ADAPTER, delegate, "()Lkotlin/Function;")
            g.static("kotlin/jvm/internal/Intrinsics", "areEqual", "($OBJECT$OBJECT)Z")
            g.ret("Z")
            g.mv.visitLabel(different)
            g.int(0)
            g.ret("Z")
        }
        gen.method(PUBLIC or FINAL, "hashCode", "()I", null) { g ->
            g.load(OBJECT, 0)
            g.virtual(gen.name, delegate, "()Lkotlin/Function;")
            g.virtual("java/lang/Object", "hashCode", "()I")
            g.ret("I")
        }
    }

    /** Calls the function object on the stack with the parameters of this method, which start at slot 1. */
    private fun MethodGen.wrapped(function: String, arity: Int, erased: String) {
        var at = 1
        for (d in paramDescs(erased)) {
            load(d, at)
            coerce(d, OBJECT)
            at += sizeOf(d)
        }
        iface(function, "invoke", "(" + OBJECT.repeat(arity) + ")" + OBJECT)
        val back = erased.substringAfter(')')
        coerce(OBJECT, back)
        ret(back)
    }

    /** A static method that calls a function object, for an interface that wraps it. */
    fun samMethod(function: String, arity: Int, erased: String): String {
        val name = "sam$$${serial++}"
        method(apart or STATIC or SYNTHETIC, name, "(L$function;" + erased.substring(1), null) { g ->
            g.load(OBJECT, 0)
            g.wrapped(function, arity, erased)
        }
        return name
    }

    fun functionHome(f: FunctionSymbol): String = if (f in locals) name else module.homes[f] ?: decline("local function out of reach")
    fun localName(f: FunctionSymbol): String = locals[f] ?: module.homeNames.getValue(f)

    fun localFunction(f: FunctionSymbol, from: MethodGen) {
        if (f in locals) return
        if (from.env.types !== Subst.NONE) decline("local function in an inline function with reified parameters")
        val b = module.closures.of(f)
        val full = module.localDesc(f)
        val shown = sanitize(f.name)
        if (locals.keys.any { it.name != f.name && sanitize(it.name) == shown && raw(it.desc()) == raw(f.desc()) }) decline("conflicting JVM signatures")
        val own = nameWithin(from.plainName, shown)
        locals[f] = own
        around[own + full] = own to f.desc()
        module.homes[f] = name
        module.homeNames[f] = own
        val frame = f.frame!!
        fun start(g: MethodGen): Int {
            if (b.usesThis) g.env = Env(null, Self(b.cls!!, 0), Subst.NONE)
            g.env.early = b.early
            val at = captured(g, b)
            bind(g, frame, at, paramDescs(f.desc()))
            return at
        }
        val split = if (f.isSuspend) splitting(f, own, full, null, true) else null
        method(apart or STATIC or varargs(f) or if (isInterface) 0 else FINAL, own, full, null, header = f.notes.takeIf { it.isNotEmpty() }?.let { Header(null, null, emptyList(), it) }, split = split) { g ->
            start(g)
            if (split != null) g.continuation = paramDescs(full).sumOf { sizeOf(it) } - 1
            run(g, frame, f.unboxedResult() ?: full.substringAfter(')'))
        }
        if (f.params.any { it.default }) {
            val descs = paramDescs(full)
            val wide = carried(descs, f.firstParam(descs.size), f)
            val mine = wide.takeLast(paramDescs(f.desc()).size)
            method((if (isInterface) PUBLIC else 0) or STATIC or SYNTHETIC, "$own\$default", "(" + wide.joinToString("") + "I".repeat((f.params.size + 31) / 32) + OBJECT + ")" + full.substringAfter(')'), null) { g ->
                val first = start(g)
                bind(g, frame, first, mine)
                fill(g, f, frame, first, mine)
                var at = 0
                for ((i, d) in wide.withIndex()) { g.load(d, at); g.coerce(d, descs[i]); at += sizeOf(d) }
                g.static(name, own, full, isInterface)
                g.ret(full.substringAfter(')'))
            }
        }
    }

    // ---- delegated properties ----

    /** The code of the class has a delegated variable, which comes from the class [home]. */
    fun declares(p: PropertySymbol, home: ClassSymbol?) { if (declaring.symbol === home && p.file === file) declaring.localDelegates.add(p) }

    fun delegatedProperty(p: PropertySymbol, g: MethodGen): String {
        // The class of a lambda writes its initializer after its body, so it can always hold one.
        val lambda = symbol == null && !isFacade
        if (!lambda && (symbol ?: file) !in module.closures.delegated) decline("delegate in an expanded function")
        val index = delegated.getOrPut(p) { delegated.size }
        if (p.node < 0) declaring.localDelegates.add(p)
        g.mv.visitFieldInsn(Opcodes.GETSTATIC, name, "$\$delegatedProperties", "[Lkotlin/reflect/KProperty;")
        g.int(index)
        g.op(Opcodes.AALOAD)
        return "Lkotlin/reflect/KProperty;"
    }

    fun delegatedInit(g: MethodGen) {
        delegates = true
        declareField(STATIC or FINAL or SYNTHETIC or if (isInterface) PUBLIC else 0, "$\$delegatedProperties", "[Lkotlin/reflect/KProperty;", "[Lkotlin/reflect/KProperty<Ljava/lang/Object;>;", null).visitEnd()
        // Which properties need an element is known when the whole class is. See [openUp].
        g.static(name, PROPERTIES, "()[Lkotlin/reflect/KProperty;", isInterface)
        g.mv.visitFieldInsn(Opcodes.PUTSTATIC, name, "$\$delegatedProperties", "[Lkotlin/reflect/KProperty;")
    }

    /** The initializer of a class that needs one only for its delegated properties. */
    fun delegatedClinit() { if (delegated.isNotEmpty()) clinit { delegatedInit(it) } }

    private fun delegatedArray(g: MethodGen) {
        g.int(delegated.size)
        g.type(Opcodes.ANEWARRAY, "kotlin/reflect/KProperty")
        val home = declaring
        for ((p, i) in delegated) {
            val local = p.node < 0
            val arity = if (local) 0 else listOfNotNull(p.owner, p.receiver).size
            val mutable = p.isVar
            val base = (if (mutable) "Mutable" else "") + "PropertyReference$arity"
            g.op(Opcodes.DUP)
            g.int(i)
            g.type(Opcodes.NEW, "kotlin/jvm/internal/${base}Impl")
            g.op(Opcodes.DUP)
            g.mv.visitLdcInsn(AsmType.getObjectType(if (local) home.name else p.owner?.jvmName ?: name))
            g.mv.visitLdcInsn(p.name)
            g.mv.visitLdcInsn(if (local) "<v#${home.localDelegates.indexOf(p)}>" else module.signature(p))
            g.int(if (p.owner == null && home.isFacade) 1 else 0)
            g.special("kotlin/jvm/internal/${base}Impl", "<init>", "(Ljava/lang/Class;Ljava/lang/String;Ljava/lang/String;I)V")
            g.op(Opcodes.AASTORE)
        }
    }

    fun referenceConstructor(parent: String, bound: Boolean, arity: Int, holder: String, member: String, signature: String, flags: Int, fields: List<Pair<String, String>> = emptyList()) {
        val own = if (parent == "java/lang/Object" && bound) "receiver" else null
        if (own != null) declareField(FINAL, own, OBJECT, null, null).visitEnd()
        for ((n, d) in fields) declareField(FINAL or SYNTHETIC, n, d, null, null).visitEnd()
        method(if (travels) PUBLIC else 0, "<init>", "(" + fields.joinToString("") { it.second } + (if (bound) OBJECT else "") + ")V", null) { g ->
            var at = 1
            for ((n, d) in fields) { g.load(OBJECT, 0); g.load(d, at); g.mv.visitFieldInsn(Opcodes.PUTFIELD, name, n, d); at += sizeOf(d) }
            if (own != null) { g.load(OBJECT, 0); g.load(OBJECT, at); g.mv.visitFieldInsn(Opcodes.PUTFIELD, name, own, OBJECT) }
            g.load(OBJECT, 0)
            if (parent == "java/lang/Object") g.special(parent, "<init>", "()V")
            else {
                if (arity >= 0) g.int(arity)
                if (bound) g.load(OBJECT, at)
                g.mv.visitLdcInsn(AsmType.getObjectType(holder))
                g.mv.visitLdcInsn(member)
                g.mv.visitLdcInsn(signature)
                g.int(flags)
                g.special(parent, "<init>", "(" + (if (arity >= 0) "I" else "") + (if (bound) OBJECT else "") + "Ljava/lang/Class;Ljava/lang/String;Ljava/lang/String;I)V")
            }
            g.ret(NONE)
        }
    }

    /** The constructor of a reference to what turns a function into the functional interface [c]. */
    fun creatorConstructor(parent: String, c: ClassSymbol) {
        method(if (travels) PUBLIC else 0, "<init>", "()V", null) { g ->
            g.load(OBJECT, 0)
            g.mv.visitLdcInsn(AsmType.getObjectType(c.jvmName))
            g.special(parent, "<init>", "(Ljava/lang/Class;)V")
            g.ret(NONE)
        }
    }

    // ---- properties ----

    private fun field(p: PropertySymbol) {
        if (p.isConst) p.constantValue()
        // Java reads the constants of a companion from the interface itself.
        if (p.isConst && symbol?.companionObject == true && symbol.outer!!.isInterface && p.visibility != Visibility.PRIVATE && p.visibility != Visibility.PROTECTED) module.constants.add(p)
        field(p, false)
    }

    /** Declares the field of a property. A [copied] constant stands in the interface around the companion object. */
    fun field(p: PropertySymbol, copied: Boolean) {
        var a = if (p.isConst || p.jvmField) access(p.visibility) else if (p.isLateinit) access(p.setterVisibility) else Opcodes.ACC_PRIVATE
        if (isInterface) a = PUBLIC
        if (p.fieldStatic) a = a or STATIC
        if (!p.isVar) a = a or FINAL
        val notes = p.file?.let { f -> if (p.node >= 0) module.module.annotations(f.ast, p.node).keys else emptySet() }.orEmpty()
        if ("Volatile" in notes) a = a or Opcodes.ACC_VOLATILE
        if ("Transient" in notes) a = a or Opcodes.ACC_TRANSIENT
        if ("JvmSynthetic" in notes) a = a or SYNTHETIC
        // Java can see the field although the companion object is private.
        val hidden = (copied || p.owner.let { it is SourceClass && it.companionObject && it.jvmName != name && a and Opcodes.ACC_PRIVATE == 0 }) && p.owner!!.visibility == Visibility.PRIVATE
        if (hidden || p.deprecated) a = a or Opcodes.ACC_DEPRECATED
        val v = if (p.isConst) p.constant.let { c ->
            when (c) { is Boolean -> if (c) 1 else 0; is Char -> c.code; is Byte -> c.toInt(); is Short -> c.toInt(); else -> c }
        } else null
        val desc = fieldDesc(p)
        val delegate = p.name.endsWith("\$delegate")
        // The field for the value of a `by` in the header of a class.
        val internal = p.node < 0 && p.name.startsWith("\$\$delegate_")
        if (internal) a = a or SYNTHETIC
        val out = declareField(a, p.fieldName!!, raw(desc), if (delegate) null else SignatureWriter(suppresses(p.notes, p.owner)).field(p.type, p.isVar), v)
        for (n in packed(p.fieldNotes)) write(n) { d, visible -> out.visitAnnotation(d, visible) }
        if (hidden) out.visitAnnotation("Ljava/lang/Deprecated;", true).visitEnd()
        if (p.jvmField) out.visitAnnotation("Lkotlin/jvm/JvmField;", false).visitEnd()
        if (!internal && !p.isLateinit && !isPrimitive(raw(desc)) && (p.owner as? SourceClass)?.nameless != true) nullability(p.type)?.let { out.visitAnnotation(it, false).visitEnd() }
        out.visitEnd()
    }

    /** A member of an annotation class, which holds the default value as well. */
    private fun annotationMember(p: PropertySymbol) {
        val desc = p.getter!!.desc ?: getterDesc(p)
        val signature = SignatureWriter(suppresses(emptyList(), p.owner)).method(emptyList(), emptyList(), p.type, false)?.replace("Lkotlin/reflect/KClass<", "Ljava/lang/Class<")
        method(PUBLIC or Opcodes.ACC_ABSTRACT, p.getter!!.name, desc, null, header = Header(signature, null, emptyList(), p.getterNotes, deprecated = p.deprecated, default = p.param!!.constant), code = null)
    }

    fun property(p: PropertySymbol) {
        if (symbol?.kind == ClassKind.ANNOTATION) { annotationMember(p); return }
        if (p.hasField && p.fieldOwner == name) field(p)
        p.delegateField?.let { if (it.fieldOwner == name) field(it) }
        accessors(p)
        if (p.annotated && (!isInterface || !module.module.compatible(p.owner as SourceClass))) annotationsOf(p)
    }

    fun annotationsOf(p: PropertySymbol) = annotations(p.visibility, annotationsName(p), annotationsDesc(p), p.notes)
    fun annotationsOf(a: AliasSymbol) = annotations(a.visibility, a.id.substringAfterLast('/') + "\$annotations", "()V", a.notes)

    /** An empty method that carries the annotations of a declaration without code. */
    private fun annotations(visibility: Visibility, name: String, desc: String, notes: List<Note>) {
        if (notes.isNotEmpty() && notes.all { it.absent }) return
        val access = if (visibility == Visibility.PRIVATE) Opcodes.ACC_PRIVATE else if (visibility == Visibility.PROTECTED) Opcodes.ACC_PROTECTED else PUBLIC
        method(access or STATIC or SYNTHETIC, name, desc, null, header = Header(null, null, emptyList(), notes, deprecated = true)) { g -> g.ret(NONE) }
    }

    private fun line(p: PropertySymbol): Int = if (p.node < 0) 0 else p.file!!.ast.declared(p.node)

    /** The line of the class, for the methods that the source does not have. */
    fun atClass(g: MethodGen) { symbol?.let { g.at(it.file.ast.annotated(it.node)) } }

    private fun accessors(p: PropertySymbol) {
        var static = symbol == null || p.isFree()
        val self = if (p.onValue && !p.isUnderlying()) selfDesc(symbol!!) else null
        var a = access(p.visibility) or if (static) STATIC or FINAL else if (self != null) STATIC else 0
        val final = if (!isInterface && (p.modality == Modality.FINAL || p.visibility == Visibility.PRIVATE)) FINAL else 0
        var first = if (static) 0 else if (self != null) sizeOf(self) else 1
        p.getter?.let { getter ->
            val desc = getterDesc(p)
            val result = desc.substringAfter(')')
            if (p.modality == Modality.ABSTRACT) return@let method(a or Opcodes.ACC_ABSTRACT, getter.name, desc, null, header = getterHeader(p), code = null)
            val header = getterHeader(p)
            if (self != null && p.isOverride) onBox(p, a or final, boxName(getter), getter.name, desc, header)
            method(a or final, getter.name, desc, symbol.takeIf { self != null }, inline = p.isInline && p.visibility != Visibility.PRIVATE, header = if (self != null) header.onValue(symbol!!, boxDesc(p, desc)) else header) { g ->
                g.accessor = true
                val frame = p.getterFrame
                if (frame != null) {
                    bind(g, frame, first, paramDescs(boxDesc(p, desc)))
                    if (p.visibility != Visibility.PRIVATE) checkInputs(g, p, getter.name, first, paramDescs(boxDesc(p, desc)))
                    run(g, frame, result)
                } else {
                    g.at(line(p))
                    if (!p.fieldStatic) g.load(OBJECT, 0)
                    g.field(p, false)
                    if (p.isLateinit) g.lateinitCheck(p.name)
                    g.coerce(fieldDesc(p), result)
                    g.ret(result)
                }
            }
        }
        p.setter?.let { setter ->
            val desc = setterDesc(p)
            static = symbol == null || p.isFree(setter = true)
            first = if (static) 0 else if (self != null) sizeOf(self) else 1
            a = access(p.setterVisibility) or if (static) STATIC or FINAL else if (self != null) STATIC else 0
            if (!static && !isInterface && p.setterVisibility == Visibility.PRIVATE) a = a or FINAL
            if (p.modality == Modality.ABSTRACT) return@let method(a or Opcodes.ACC_ABSTRACT, setter.name, desc, null, header = setterHeader(p), code = null)
            val header = setterHeader(p)
            if (self != null && p.isOverride) onBox(p, a or final, boxName(setter), setter.name, desc, header)
            method(a or final, setter.name, desc, symbol.takeIf { self != null }, inline = p.setterInline && p.setterVisibility != Visibility.PRIVATE, header = if (self != null) header.onValue(symbol!!, boxDesc(p, desc)) else header) { g ->
                g.accessor = true
                val frame = p.setterFrame
                val descs = paramDescs(boxDesc(p, desc))
                if (frame != null) bind(g, frame, first, descs)
                if (p.setterVisibility != Visibility.PRIVATE) {
                    checkInputs(g, p, setter.name, first, descs)
                    if (refusesNull(descs.last(), p.type)) check(g, first + descs.dropLast(1).sumOf { sizeOf(it) }, frame?.params?.last()?.name ?: "<set-?>")
                }
                if (frame != null) run(g, frame, NONE)
                else {
                    g.at(line(p))
                    if (!p.fieldStatic) g.load(OBJECT, 0)
                    g.load(descs[0], first)
                    g.field(p, true)
                    g.ret(NONE)
                }
            }
        }
    }

    // ---- class members ----

    fun body(c: SourceClass) {
        val companion = c.companion as SourceClass?
        val local = if (c.home != null) module.closures.of(c) else null
        if (c.inner) declareField(FINAL or SYNTHETIC, "this$0", "L${c.outer!!.jvmName};", null, null).visitEnd()
        else if (c.needsThis) declareField(FINAL or SYNTHETIC, "this$0", "L${local!!.parent!!.cls!!.jvmName};", null, null).visitEnd()
        local?.captures?.forEach { l -> declareField(FINAL or SYNTHETIC, local.captureNames.getValue(l), raw(module.travel(l)), null, null).visitEnd() }
        if (c.isObject && !c.companionObject) instanceField("INSTANCE", name)
        for ((_, field) in c.delegates + companion?.delegates.orEmpty()) if (field.param == null && field.fieldOwner == name) field(field)
        // The fields for the companion object stand where the source has it.
        val (before, after) = c.allDeclaredProperties.partition { companion == null || it.node < companion.node }
        for (p in before) property(p)
        if (companion != null) {
            instanceField(companion.name, companion.jvmName, companion.visibility == Visibility.PRIVATE)
            for (p in companion.allDeclaredProperties) for (f in listOfNotNull(p.takeIf { it.hasField }, p.delegateField)) if (f.fieldOwner == name) field(f)
        }
        for (p in after) property(p)
        for (e in c.entries) declareField(PUBLIC or STATIC or FINAL or Opcodes.ACC_ENUM or if (e.deprecated) Opcodes.ACC_DEPRECATED else 0, e.name, "L$name;", null, null).let { out -> for (n in packed(e.notes)) write(n) { d, visible -> out.visitAnnotation(d, visible) }; out.visitEnd() }
        for (n in packed(c.notes) + c.javaNotes) write(n) { d, visible -> cw.visitAnnotation(d, visible) }
        if (c.record) for (p in c.allDeclaredProperties) if (p.param != null) cw.visitRecordComponent(p.fieldName!!, raw(fieldDesc(p)), SignatureWriter(suppresses(p.notes, c)).field(p.type, false))
        if (!c.isInterface) for (f in c.constructors) if (c.value) valueConstructor(c, f) else constructor(c, f)
        for (f in c.writtenFunctions) if (f.intrinsic == null) function(f) else if (f.intrinsic == SERIALIZER) serializer(c, f) else if (c.value) valueMember(c, f) else data(c, f)
        if (c.allDeclaredFunctions.any { it.defaultsApart }) composeDefaults(c)
        if (companion != null) standIns(companion)
        if (c.value) valueClass(c)
        if (c.kind == ClassKind.ENUM) enumMembers(c)
        val needed = if (c.isInterface) emptyList() else {
            delegated(c)
            defaultMethods(c)
            mutators(c).also { toArray(c) }
        }
        Bridges(this, c).write()
        if (needed.any { it !in declared }) decline("member in place of a stub for a collection")
        if (c.kind == ClassKind.INTERFACE || c.kind == ClassKind.ANNOTATION && c.allDeclaredProperties.any { it.annotated }) DefaultImpls(this, c).write()
        module.serial(c)?.members(this)
        staticInit(c, companion)
    }

    /** The function that hands out the serializer of the class around the companion object [c], or of the object itself. */
    private fun serializer(c: SourceClass, f: FunctionSymbol) = method(PUBLIC or FINAL, f.binaryName(), f.desc(), null, header = header(f, f.name, f.desc())) { g ->
        for ((i, p) in f.params.withIndex()) check(g, 1 + i, p.name)
        val of = if (c.companionObject) c.outer as SourceClass else c
        if (module.serialization!!.hasGenerated(of)) cw.visitInnerClass(serializerOf(of), of.jvmName, GENERATED, PUBLIC or STATIC or FINAL or SYNTHETIC)
        module.serial(of)!!.serializer(g)
    }

    private fun instanceField(field: String, type: String, hidden: Boolean = false) {
        val out = declareField(STATIC or FINAL or if (!hidden) PUBLIC else if (isInterface) PUBLIC or SYNTHETIC else Opcodes.ACC_PRIVATE, field, "L$type;", null, null)
        if (!hidden) out.visitAnnotation(NOT_NULL, false).visitEnd()
        out.visitEnd()
    }

    /** Member code of a local class reads what the class captured from its fields. */
    fun captureFields(env: Env) {
        var c = symbol ?: return
        while (c.home != null) {
            module.closures.of(c)?.let { b -> for (l in b.captures) env.slots[l] = Slot(-1, slotDesc(l.type), module.closures.isCell(l), b.captureNames.getValue(l), c) }
            c = if (c.inner) c.outer as? SourceClass ?: return else return
        }
    }

    /** The field for the mark of the class. */
    fun stable() = declareField(PUBLIC or STATIC or FINAL, STABLE_FIELD, "I", null, null).visitEnd()

    private fun staticInit(c: SourceClass, companion: SourceClass?) {
        val ownInit = c.isObject && (!c.companionObject || c.outer!!.isInterface)
        val delegated = c in module.closures.delegated
        val moved = companion?.movesFields == true
        val serial = module.serial(c)?.takeIf { it.hasStatics }
        val mark = module.mark(c)
        if (mark != null) stable()
        if (!ownInit && !delegated && companion == null && c.kind != ClassKind.ENUM && serial == null && mark?.isWritten != true) return
        if (delegated && isInterface) decline("delegate in an interface")
        if (ownInit && c.companionObject) declareField(STATIC or FINAL or SYNTHETIC, "$\$INSTANCE", "L$name;", null, null).visitEnd()
        clinit { g ->
            if (delegated) delegatedInit(g)
            if (c.kind == ClassKind.ENUM) enumInit(c, g)
            if (ownInit) instance(c, g, name, if (c.companionObject) "$\$INSTANCE" else "INSTANCE") {}
            if (moved && !c.isInterface) instance(companion, g, name, companion.name) { serial?.first(this, g) }
            else if (companion != null) {
                g.mv.visitFieldInsn(Opcodes.GETSTATIC, companion.jvmName, "$\$INSTANCE", "L${companion.jvmName};")
                g.mv.visitFieldInsn(Opcodes.PUTSTATIC, name, companion.name, "L${companion.jvmName};")
                if (moved) initialize(companion, g) { g.mv.visitFieldInsn(Opcodes.GETSTATIC, name, companion.name, "L${companion.jvmName};") }
            }
            serial?.last(this, g)
            if (mark?.isWritten == true) mark.write(name, g)
        }
    }

    /** Creates the instance of an object and runs its initializers. */
    private fun instance(c: SourceClass, g: MethodGen, holder: String, field: String, before: () -> Unit) {
        g.type(Opcodes.NEW, c.jvmName)
        g.op(Opcodes.DUP)
        if (module.nests || c.jvmName == name) g.special(c.jvmName, "<init>", "()V") else {
            // It is private to the companion.
            module.accessor(c.jvmName, Access(Opcodes.INVOKESPECIAL, c.jvmName, "<init>", "()V", "($MARKER)V"))
            g.op(Opcodes.ACONST_NULL)
            g.special(c.jvmName, "<init>", "($MARKER)V")
        }
        g.op(Opcodes.DUP)
        g.mv.visitFieldInsn(Opcodes.PUTSTATIC, holder, field, "L${c.jvmName};")
        before()
        // The interface around a companion starts the fields that it has for it.
        if (c.companionObject && c.outer!!.isInterface && c.movesFields) g.op(Opcodes.POP) else initialize(c, g) {}
    }

    /** Runs the initializers of an object that [load] puts on the stack. */
    private inline fun initialize(c: SourceClass, g: MethodGen, load: () -> Unit) {
        load()
        val slot = g.alloc(OBJECT)
        g.store(OBJECT, slot)
        val saved = g.env
        g.env = Env(null, Self(c, slot), Subst.NONE)
        initializers(c, g)
        g.env = saved
    }

    private fun initializers(c: SourceClass, g: MethodGen) {
        for ((_, field) in c.delegates) {
            if (field.param != null) continue
            if (!field.fieldStatic) g.load(OBJECT, 0)
            g.arg(field.initial!!, field.type, fieldDesc(field))
            g.field(field, true)
        }
        c.initFrame!!.body?.let { g.gen(it, NONE) }
    }

    /** The signature leaves out what the compiler adds in front of the declared parameters. */
    private fun constructorHeader(c: SourceClass, f: FunctionSymbol, descs: List<String>): Header {
        val enum = c.kind == ClassKind.ENUM || c.kind == ClassKind.ENUM_ENTRY
        val body = if (c.home != null) module.closures.of(c) else null
        val types = f.params.map { it.type } + body?.captures.orEmpty().filter { !module.closures.isCell(it) }.map { it.type }
        if (c.anonymous) return Header(SignatureWriter().method(emptyList(), types, null), null, emptyList())
        val own = descs.drop((if (c.kind == ClassKind.ENUM) 2 else 0) + if (c.inner || c.needsThis) 1 else 0).take(f.params.size)
        val signature = if (f.isHidden) null else SignatureWriter(suppresses(f.notes, c)).also { w -> if (c.inner) w.around(c.outer!!) }.method(emptyList(), types, null, hidden = enum)
        val hints = hints(if (enum || f.isHidden) Visibility.PRIVATE else f.visibility, f.params.map { it.type }, own)
        // The public constructor beside a hidden one has its annotations.
        return if (f.isHiddenConstructor) Header(signature, null, hints) else Header(signature, null, hints, f.notes, paramNotes = f.paramNotes(), throws = f.throws)
    }

    /** What the public constructor beside a hidden one says. Its parameters are all [count] of the hidden one and a last one that marks it. */
    private fun shown(f: FunctionSymbol, count: Int): Header {
        val notes = f.paramNotes().let { if (it.isEmpty()) it else List(count - it.size) { emptyList<Note>() } + it + listOf(emptyList()) }
        return Header(null, null, notes.map { null }, f.notes, paramNotes = notes, throws = f.throws)
    }

    /** What the method says that fills in the defaults of a function. */
    fun defaultsHeader(f: FunctionSymbol) = Header(null, null, emptyList(), deprecated = f.deprecated, throws = f.throws)

    private fun FunctionSymbol.paramNotes() = if (params.all { it.notes.isEmpty() }) emptyList() else params.map { it.notes }

    private fun constructor(c: SourceClass, f: FunctionSymbol) {
        val desc = module.constructorDesc(f)
        val frame = f.frame ?: c.initFrame!!
        val descs = paramDescs(desc)
        val enum = c.kind == ClassKind.ENUM
        val entry = c.kind == ClassKind.ENUM_ENTRY
        val sealed = c.modality == Modality.SEALED && f.visibility != Visibility.PRIVATE
        val access = if (c.isObject || sealed || f.isHiddenConstructor) Opcodes.ACC_PRIVATE else if (travels) PUBLIC else if (c.anonymous || entry) 0 else access(f.visibility)
        val full = if (entry) "(Ljava/lang/String;I)V" else desc
        val body = if (c.home != null) module.closures.of(c) else null

        /** Binds the parameters and stores what the class keeps of its surroundings. */
        fun start(g: MethodGen, fields: Boolean, descs: List<String>): Pair<Int, List<String>> {
            var at = 1
            if (enum || entry) at += 2
            if (c.inner || c.needsThis) {
                g.env.slots[module.closures.outer(c)] = Slot(at, descs[if (enum) 2 else 0], false)
                if (fields) { g.load(OBJECT, 0); g.load(OBJECT, at); g.mv.visitFieldInsn(Opcodes.PUTFIELD, name, "this$0", descs[0]) }
                at++
            }
            val own = descs.drop((if (enum) 2 else 0) + if (c.inner || c.needsThis) 1 else 0).take(f.params.size)
            bind(g, frame, at, own)
            var next = at + own.sumOf { sizeOf(it) }
            body?.captures?.forEach { l ->
                val d = module.travel(l)
                g.env.slots[l] = Slot(next, slotDesc(l.type), module.closures.isCell(l))
                if (fields) { g.load(OBJECT, 0); g.load(d, next); g.mv.visitFieldInsn(Opcodes.PUTFIELD, name, body.captureNames.getValue(l), d) }
                next += sizeOf(d)
            }
            return at to own
        }
        val ast = c.file.ast
        val whole = ast.annotated(c.node)
        val top = if (f.node >= 0 && f.node != c.node) ast.declared(f.node) else ast.declared(c.node)
        method(access or varargs(f), "<init>", full, null, header = constructorHeader(c, f, descs)) { g ->
            val (at, own) = start(g, !f.delegatesToThis, descs)
            if (!enum && !entry) checks(g, f, at, own)
            g.at(if (f.primary) whole else f.delegation?.line?.takeIf { it > 0 } ?: top)
            val leading: List<Pair<String, () -> Unit>> = if (enum || entry) listOf("Ljava/lang/String;" to { g.load(OBJECT, 1) }, "I" to { g.load("I", 2) }) else emptyList()
            val call = if (f.primary) c.superCall else f.delegation
            g.load(OBJECT, 0)
            if (call != null) { g.early = true; g.constructorArgs(call, leading); g.early = false }
            else if (enum) { leading.forEach { it.second() }; g.special("java/lang/Enum", "<init>", "(Ljava/lang/String;I)V") }
            else g.special(c.supertypes.first { !it.symbol.isInterface }.symbol.jvmName, "<init>", "()V")
            if (!f.delegatesToThis && !c.isObject) {
                if (f.primary) {
                    var slot = at
                    for ((i, p) in f.params.withIndex()) {
                        c.allDeclaredProperties.find { it.param === p }?.let { q ->
                            g.at(ast.declared(q.node))
                            g.load(OBJECT, 0)
                            g.load(own[i], slot)
                            g.mv.visitFieldInsn(Opcodes.PUTFIELD, name, q.fieldName, fieldDesc(q))
                        }
                        slot += sizeOf(own[i])
                    }
                }
                initializers(c, g)
            }
            if (f.primary) g.at(top) else { g.gen(frame.body!!, NONE); g.at(frame.end) }
            g.ret(NONE)
        }
        if (sealed || f.isHiddenConstructor) method(PUBLIC or SYNTHETIC, "<init>", desc.substringBefore(')') + MARKER + ")V", null, header = if (f.isHiddenConstructor) shown(f, descs.size) else null) { g ->
            g.load(OBJECT, 0)
            var at = 1
            for (d in descs) { g.load(d, at); at += sizeOf(d) }
            g.special(name, "<init>", desc)
            g.ret(NONE)
        }
        if (f.params.none { it.default }) return
        val overloaded = f.traits?.overloads == true
        val masks = "I".repeat((f.params.size + 31) / 32)
        val wide = carried(descs, (if (enum) 2 else 0) + if (c.inner || c.needsThis) 1 else 0, f)
        val defaults = "(" + wide.joinToString("") + masks + MARKER + ")V"
        method((if (f.visibility == Visibility.PRIVATE) 0 else PUBLIC) or SYNTHETIC, "<init>", defaults, null, header = defaultsHeader(f)) { g ->
            val (at, own) = start(g, false, wide)
            g.at(top)
            val maskSlot = 1 + wide.sumOf { sizeOf(it) }
            var slot = at
            for ((i, p) in f.params.withIndex()) {
                if (p.default) {
                    val given = Label()
                    g.load("I", maskSlot + i / 32)
                    g.int(1 shl (i % 32))
                    g.op(Opcodes.IAND)
                    g.mv.visitJumpInsn(Opcodes.IFEQ, given)
                    g.arg(frame.defaults.getValue(frame.params[i]), p.type, own[i])
                    g.store(own[i], slot)
                    g.mv.visitLabel(given)
                }
                slot += sizeOf(own[i])
            }
            g.at(top)
            g.load(OBJECT, 0)
            var i = 1
            for ((k, d) in wide.withIndex()) { g.load(d, i); g.coerce(d, descs[k]); i += sizeOf(d) }
            g.special(name, "<init>", desc)
            if (f.node >= 0) g.at(ast.line(ast.end(f.node) - 1))
            g.ret(NONE)
        }
        if (overloaded) for (w in shorter(f)) {
            val own = descs.filterIndexed { i, _ -> f.params[i] in w.params }
            method(access(f.visibility) or varargs(w), "<init>", own.joinToString("", "(", ")V"), null, header = constructorHeader(c, w, own)) { g ->
                checks(g, w, 1, own)
                g.load(OBJECT, 0)
                var slot = 1
                var next = 0
                for ((i, p) in f.params.withIndex()) if (p in w.params) { val d = own[next++]; g.load(d, slot); g.coerce(d, wide[i]); slot += sizeOf(d) } else g.default(wide[i])
                g.omit(f) { it !in w.params }
                g.special(name, "<init>", defaults)
                g.ret(NONE)
            }
        }
        if (!overloaded && f.primary && f.params.isNotEmpty() && f.params.all { it.default } && !enum && c.home == null && !c.inner && c.constructors.none { it.params.isEmpty() }) {
            if (f.visibility != Visibility.PRIVATE && !sealed) method(access(f.visibility), "<init>", "()V", null, header = Header(null, null, emptyList(), f.notes, traits = f.traits)) { g ->
                g.load(OBJECT, 0)
                for (d in wide) g.default(d)
                for (word in masks.indices) g.int(if (f.params.size - word * 32 >= 32) -1 else (1 shl (f.params.size - word * 32)) - 1)
                g.op(Opcodes.ACONST_NULL)
                g.special(name, "<init>", defaults)
                g.ret(NONE)
            }
        }
    }

    // ---- enums ----

    private fun enumInit(c: SourceClass, g: MethodGen) {
        for ((i, e) in c.entries.withIndex()) {
            val new = e.initial as New
            val owner = new.ctor.owner!!.jvmName
            g.at(c.file.ast.declared(e.node))
            g.type(Opcodes.NEW, owner)
            g.op(Opcodes.DUP)
            if (owner == name) g.constructorArgs(new, listOf("Ljava/lang/String;" to { g.mv.visitLdcInsn(e.name) }, "I" to { g.int(i) }))
            else { g.mv.visitLdcInsn(e.name); g.int(i); g.special(owner, "<init>", "(Ljava/lang/String;I)V") }
            g.mv.visitFieldInsn(Opcodes.PUTSTATIC, name, e.name, "L$name;")
        }
        g.static(name, "\$values", "()[L$name;")
        g.mv.visitFieldInsn(Opcodes.PUTSTATIC, name, "\$VALUES", "[L$name;")
        g.mv.visitFieldInsn(Opcodes.GETSTATIC, name, "\$VALUES", "[L$name;")
        g.static("kotlin/enums/EnumEntriesKt", "enumEntries", "([Ljava/lang/Enum;)Lkotlin/enums/EnumEntries;")
        g.mv.visitFieldInsn(Opcodes.PUTSTATIC, name, "\$ENTRIES", "Lkotlin/enums/EnumEntries;")
    }

    private fun enumMembers(c: SourceClass) {
        if (c.entries.any { it.name == "entries" }) decline("enum entry named entries")
        declareField(Opcodes.ACC_PRIVATE or STATIC or FINAL or SYNTHETIC, "\$VALUES", "[L$name;", null, null).visitEnd()
        declareField(Opcodes.ACC_PRIVATE or STATIC or FINAL or SYNTHETIC, "\$ENTRIES", "Lkotlin/enums/EnumEntries;", null, null).visitEnd()
        method(Opcodes.ACC_PRIVATE or STATIC or FINAL or SYNTHETIC, "\$values", "()[L$name;", null) { g ->
            g.int(c.entries.size)
            g.type(Opcodes.ANEWARRAY, name)
            for ((i, e) in c.entries.withIndex()) {
                g.op(Opcodes.DUP)
                g.int(i)
                g.mv.visitFieldInsn(Opcodes.GETSTATIC, name, e.name, "L$name;")
                g.op(Opcodes.AASTORE)
            }
            g.ret(OBJECT)
        }
        method(PUBLIC or STATIC, "values", "()[L$name;", null) { g ->
            g.mv.visitFieldInsn(Opcodes.GETSTATIC, name, "\$VALUES", "[L$name;")
            g.virtual("java/lang/Object", "clone", "()$OBJECT")
            g.type(Opcodes.CHECKCAST, "[L$name;")
            g.ret(OBJECT)
        }
        method(PUBLIC or STATIC, "valueOf", "(Ljava/lang/String;)L$name;", null) { g ->
            g.named("value", "Ljava/lang/String;", 0)
            g.mv.visitLdcInsn(AsmType.getObjectType(name))
            g.load(OBJECT, 0)
            g.static("java/lang/Enum", "valueOf", "(Ljava/lang/Class;Ljava/lang/String;)Ljava/lang/Enum;")
            g.type(Opcodes.CHECKCAST, name)
            g.ret(OBJECT)
        }
        method(PUBLIC or STATIC, "getEntries", "()Lkotlin/enums/EnumEntries;", null, header = Header("()Lkotlin/enums/EnumEntries<L$name;>;", NOT_NULL, emptyList())) { g ->
            g.mv.visitFieldInsn(Opcodes.GETSTATIC, name, "\$ENTRIES", "Lkotlin/enums/EnumEntries;")
            g.ret(OBJECT)
        }
    }

    // ---- data classes ----

    private fun data(c: SourceClass, f: FunctionSymbol) {
        val fields = c.allDeclaredProperties.filter { it.param != null }
        fun load(g: MethodGen, p: PropertySymbol, from: Int = 0) { g.load(OBJECT, from); g.mv.visitFieldInsn(Opcodes.GETFIELD, name, p.fieldName, fieldDesc(p)) }
        val what = f.intrinsic!!.removePrefix("data:")
        val access = access(f.visibility) or if (f.modality == Modality.OPEN) 0 else FINAL
        when {
            what.startsWith("component") -> {
                val p = fields[what.removePrefix("component").toInt()]
                method(access, f.binaryName(), f.desc(), null, header = header(f, f.name, f.desc())) { g ->
                    val back = f.resultDesc()
                    load(g, p)
                    g.coerce(fieldDesc(p), back)
                    g.ret(back)
                }
            }
            what == "copy" -> {
                val desc = f.desc()
                val descs = paramDescs(desc)
                method(access, f.binaryName(), desc, null, header = header(f, f.name, desc)) { g ->
                    var slot = 1
                    for ((p, d) in f.params.zip(descs)) { g.named(p.name, raw(d), slot); slot += sizeOf(d) }
                    checks(g, f, 1, descs)
                    g.type(Opcodes.NEW, name)
                    g.op(Opcodes.DUP)
                    if (c.home != null && module.closures.of(c)!!.let { it.captures.isNotEmpty() || c.needsThis }) decline("copy of a capturing class")
                    var at = 1
                    for (d in descs) { g.load(d, at); at += sizeOf(d) }
                    g.special(name, "<init>", desc.substringBefore(')') + ")V")
                    g.ret(OBJECT)
                }
                method((if (f.visibility == Visibility.PRIVATE) 0 else PUBLIC) or STATIC or SYNTHETIC, f.binaryName() + "\$default", defaultDesc(f, desc), null, header = defaultsHeader(f)) { g ->
                    val wide = carried(descs, 0, f)
                    val masks = 1 + wide.sumOf { sizeOf(it) }
                    var at = 1
                    for ((i, d) in wide.withIndex()) {
                        val given = Label()
                        g.load("I", masks + i / 32)
                        g.int(1 shl (i % 32))
                        g.op(Opcodes.IAND)
                        g.mv.visitJumpInsn(Opcodes.IFEQ, given)
                        load(g, fields[i])
                        g.coerce(descs[i], d)
                        g.store(d, at)
                        g.mv.visitLabel(given)
                        at += sizeOf(d)
                    }
                    g.load(OBJECT, 0)
                    at = 1
                    for ((i, d) in wide.withIndex()) { g.load(d, at); g.coerce(d, descs[i]); at += sizeOf(d) }
                    g.virtual(name, f.binaryName(), desc)
                    g.ret(OBJECT)
                }
            }
            c.isObject && what != "equals" -> method(access, what, f.desc(), null, header = header(f, f.name, f.desc())) { g ->
                if (what == "toString") g.mv.visitLdcInsn(c.localName ?: c.name) else g.int(c.id.removePrefix("/").replace('/', '.').hashCode())
                g.ret(f.resultDesc())
            }
            what == "toString" -> method(access, "toString", "()Ljava/lang/String;", null, header = header(f, f.name, f.desc())) { g ->
                g.type(Opcodes.NEW, "java/lang/StringBuilder")
                g.op(Opcodes.DUP)
                g.special("java/lang/StringBuilder", "<init>", "()V")
                fun text(s: String) { g.mv.visitLdcInsn(s); g.virtual("java/lang/StringBuilder", "append", "(Ljava/lang/String;)Ljava/lang/StringBuilder;") }
                for ((i, p) in fields.withIndex()) {
                    text((if (i == 0) (c.localName ?: c.name) + "(" else ", ") + p.name + "=")
                    load(g, p)
                    appendText(g, shown(p))
                }
                text(")")
                g.virtual("java/lang/StringBuilder", "toString", "()Ljava/lang/String;")
                g.ret(OBJECT)
            }
            what == "hashCode" -> method(access, "hashCode", "()I", null) { g ->
                for ((i, p) in fields.withIndex()) {
                    if (i > 0) { g.int(31); g.op(Opcodes.IMUL) }
                    load(g, p)
                    hash(g, fieldDesc(p))
                    if (i > 0) g.op(Opcodes.IADD)
                }
                g.ret("I")
            }
            else -> method(access, "equals", "($OBJECT)Z", null, header = header(f, f.name, f.desc())) { g ->
                g.named("other", OBJECT, 1)
                val same = Label()
                val different = Label()
                g.load(OBJECT, 0)
                g.load(OBJECT, 1)
                g.mv.visitJumpInsn(Opcodes.IF_ACMPEQ, same)
                g.load(OBJECT, 1)
                g.type(Opcodes.INSTANCEOF, name)
                g.mv.visitJumpInsn(Opcodes.IFEQ, different)
                g.load(OBJECT, 1)
                g.type(Opcodes.CHECKCAST, name)
                val other = g.alloc(OBJECT)
                g.store(OBJECT, other)
                for (p in fields) {
                    load(g, p)
                    load(g, p, other)
                    unequal(g, fieldDesc(p), different)
                }
                g.mv.visitLabel(same)
                g.int(1)
                g.ret("Z")
                g.mv.visitLabel(different)
                g.int(0)
                g.ret("Z")
            }
        }
    }

    private val annotationInstances = HashMap<ClassSymbol, String>()

    /** The class of the annotation objects that code makes by itself, in the form that Java prescribes for `Annotation`. */
    fun annotationInstance(c: ClassSymbol): String = annotationInstances.getOrPut(c) {
        val own = "$name\$annotationImpl\$" + c.id.removePrefix("/").replace('/', '_').replace('.', '_') + "$0"
        val gen = module.annotationClass(this, own, c.jvmName)
        cw.visitInnerClass(own, null, null, PUBLIC or STATIC or FINAL or SYNTHETIC)
        gen.cw.visitOuterClass(name, null, null)
        gen.annotationMembers(c)
        own
    }

    private fun annotationMembers(c: ClassSymbol) {
        cw.visitInnerClass(name, null, null, PUBLIC or STATIC or FINAL or SYNTHETIC)
        val params = c.constructors.single().params
        val members = params.map { p -> p.name to (annotationDesc(p.type)?.substring(2) ?: descOf(p.type).let { if (raw(it)[0] == '[') raw(it) else it }) }
        for ((n, d) in members) declareField(Opcodes.ACC_PRIVATE or FINAL, n, raw(d), null, null).visitEnd()
        fun read(g: MethodGen, i: Int) { g.load(OBJECT, 0); g.mv.visitFieldInsn(Opcodes.GETFIELD, name, members[i].first, members[i].second) }
        method(PUBLIC, "<init>", "(" + params.joinToString("") { descOf(it.type) } + ")V", null) { g ->
            g.load(OBJECT, 0)
            g.special("java/lang/Object", "<init>", "()V")
            var at = 1
            for ((i, p) in params.withIndex()) {
                val d = descOf(p.type)
                g.load(OBJECT, 0)
                if (members[i].second == "[Ljava/lang/Class;") g.javaClasses(at) else {
                    g.load(d, at)
                    if (members[i].second == "Ljava/lang/Class;") g.static("kotlin/jvm/JvmClassMappingKt", "getJavaClass", "(Lkotlin/reflect/KClass;)Ljava/lang/Class;")
                }
                g.mv.visitFieldInsn(Opcodes.PUTFIELD, name, members[i].first, members[i].second)
                at += sizeOf(d)
            }
            g.ret(NONE)
        }
        for ((i, m) in members.withIndex()) method(PUBLIC or FINAL, m.first, "()" + m.second, null) { g -> read(g, i); g.ret(m.second) }
        method(PUBLIC or FINAL, "annotationType", "()Ljava/lang/Class;", null) { g -> g.mv.visitLdcInsn(AsmType.getObjectType(c.jvmName)); g.ret("Ljava/lang/Class;") }
        method(PUBLIC or FINAL, "hashCode", "()I", null) { g ->
            g.int(0)
            for ((i, m) in members.withIndex()) {
                g.int(127 * m.first.hashCode())
                read(g, i)
                hash(g, m.second)
                g.op(Opcodes.IXOR)
                g.op(Opcodes.IADD)
            }
            g.ret("I")
        }
        method(PUBLIC or FINAL, "toString", "()Ljava/lang/String;", null) { g ->
            g.type(Opcodes.NEW, "java/lang/StringBuilder")
            g.op(Opcodes.DUP)
            g.special("java/lang/StringBuilder", "<init>", "()V")
            fun text(s: String) { g.mv.visitLdcInsn(s); g.virtual("java/lang/StringBuilder", "append", "(Ljava/lang/String;)Ljava/lang/StringBuilder;") }
            text("@" + c.id.removePrefix("/").replace('/', '.') + "(")
            for ((i, m) in members.withIndex()) {
                text((if (i > 0) ", " else "") + m.first + "=")
                read(g, i)
                appendText(g, m.second)
            }
            text(")")
            g.virtual("java/lang/StringBuilder", "toString", "()Ljava/lang/String;")
            g.ret("Ljava/lang/String;")
        }
        method(PUBLIC or FINAL, "equals", "($OBJECT)Z", null) { g ->
            val different = Label()
            g.load(OBJECT, 1)
            g.type(Opcodes.INSTANCEOF, c.jvmName)
            g.mv.visitJumpInsn(Opcodes.IFEQ, different)
            for ((i, m) in members.withIndex()) {
                read(g, i)
                g.load(OBJECT, 1)
                g.type(Opcodes.CHECKCAST, c.jvmName)
                g.iface(c.jvmName, memberOf(c, m.first), "()" + m.second)
                if (m.second[0] == '[') { g.static("java/util/Arrays", "equals", arrayParam(raw(m.second)).let { "($it$it)Z" }); g.mv.visitJumpInsn(Opcodes.IFEQ, different) }
                else unequal(g, m.second, different)
            }
            g.int(1)
            g.ret("Z")
            g.mv.visitLabel(different)
            g.int(0)
            g.ret("Z")
        }
    }

    /** How a property gets into the text of a class. K2 shows what a value wraps if only the bound of a type parameter says that it is of a value class. */
    private fun shown(p: PropertySymbol): String = fieldDesc(p).let { if (isGenericValue(p.type)) raw(it) else it }

    /** Appends the value on the stack to the string builder below it. */
    private fun appendText(g: MethodGen, own: String) {
        var d = own
        if (d[0] == '[') { g.static("java/util/Arrays", "toString", "(${arrayParam(d)})Ljava/lang/String;"); d = "Ljava/lang/String;" }
        if (isMarked(d) && !marksNull(d)) { g.static(markOf(d), "toString-impl", "($d)Ljava/lang/String;"); d = "Ljava/lang/String;" }
        if (isMarked(d)) g.coerce(d, OBJECT)
        g.virtual("java/lang/StringBuilder", "append", "(" + (if (d == "S" || d == "B") "I" else if (isPrimitive(d) || d == "Ljava/lang/String;") d else OBJECT) + ")Ljava/lang/StringBuilder;")
    }

    private fun hash(g: MethodGen, d: String) = when {
        isPrimitive(d) -> g.static(boxOf(d), "hashCode", "($d)I")
        d[0] == '[' -> g.static("java/util/Arrays", "hashCode", "(${arrayParam(raw(d))})I")
        isMarked(d) && !marksNull(d) -> g.static(markOf(d), "hashCode-impl", "($d)I")
        else -> { if (isMarked(d)) g.coerce(d, OBJECT); g.static("java/util/Objects", "hashCode", "($OBJECT)I") }
    }

    /** Jumps when the two values of one type on the stack differ. */
    private fun unequal(g: MethodGen, d: String, to: Label) {
        when (d) {
            "I", "S", "B", "C", "Z" -> return g.mv.visitJumpInsn(Opcodes.IF_ICMPNE, to)
            "J" -> { g.op(Opcodes.LCMP); return g.mv.visitJumpInsn(Opcodes.IFNE, to) }
            "F", "D" -> { g.static(boxOf(d), "compare", "($d$d)I"); return g.mv.visitJumpInsn(Opcodes.IFNE, to) }
        }
        if (isMarked(d) && !marksNull(d)) g.static(markOf(d), "equals-impl0", "($d$d)Z")
        // Two values that can be null are equal as their boxes are, because no value class here has an equality of its own.
        else g.static("kotlin/jvm/internal/Intrinsics", "areEqual", "($OBJECT$OBJECT)Z")
        g.mv.visitJumpInsn(Opcodes.IFEQ, to)
    }

    // ---- value classes ----

    private fun underlying(c: SourceClass): PropertySymbol = c.allDeclaredProperties.first { it.param != null }

    private fun valueConstructor(c: SourceClass, f: FunctionSymbol) {
        val desc = f.desc()
        val descs = paramDescs(desc)
        val self = selfDesc(c)
        val frame = f.frame ?: c.initFrame!!
        val header = Header(SignatureWriter(suppresses(f.notes, c)).method(c.declaredParams, f.params.map { it.type }, c.self), hints(f.visibility, listOf(c.self), listOf(self))[0], hints(f.visibility, f.params.map { it.type }, descs), f.notes, paramNotes = f.paramNotes(), throws = f.throws)
        method(access(f.visibility) or STATIC or varargs(f), "constructor-impl", desc, c.takeIf { f.primary }, header = header) { g ->
            bind(g, frame, 0, descs)
            checks(g, f, 0, descs)
            var slot = 0
            if (f.primary) initializers(c, g) else {
                g.gen(f.delegation ?: decline("constructor of a value class"), self)
                slot = g.alloc(self)
                g.store(self, slot)
                g.env = Env(g.env, Self(c, slot, self), Subst.NONE)
                g.gen(frame.body!!, NONE)
            }
            g.load(self, slot)
            g.ret(self)
        }
        if (f.params.any { it.default }) method((if (f.visibility == Visibility.PRIVATE) 0 else PUBLIC) or STATIC or SYNTHETIC, "constructor-impl\$default", defaultDesc(f, desc), null, header = defaultsHeader(f)) { g ->
            val wide = carried(descs, 0, f)
            bind(g, frame, 0, wide)
            fill(g, f, frame, 0, wide)
            var at = 0
            for ((i, d) in wide.withIndex()) { g.load(d, at); g.coerce(d, descs[i]); at += sizeOf(d) }
            g.static(name, "constructor-impl", desc)
            g.ret(self)
        }
    }

    /** What every value class has: the box, the way into it and out of it, and the equality of two values. */
    private fun valueClass(c: SourceClass) {
        val held = heldDesc(c)
        val field = underlying(c).fieldName!!
        method(Opcodes.ACC_PRIVATE or SYNTHETIC, "<init>", "($held)V", null, header = Header(null, null, emptyList(), throws = c.primary!!.throws)) { g ->
            g.load(OBJECT, 0)
            g.special("java/lang/Object", "<init>", "()V")
            g.load(OBJECT, 0)
            g.load(held, 1)
            g.mv.visitFieldInsn(Opcodes.PUTFIELD, name, field, held)
            g.ret(NONE)
        }
        method(PUBLIC or STATIC or FINAL or SYNTHETIC, "box-impl", "($held)L$name;", null) { g ->
            g.type(Opcodes.NEW, name)
            g.op(Opcodes.DUP)
            g.load(held, 0)
            g.special(name, "<init>", "($held)V")
            g.ret(OBJECT)
        }
        method(PUBLIC or FINAL or SYNTHETIC, "unbox-impl", "()$held", null) { g ->
            g.load(OBJECT, 0)
            g.mv.visitFieldInsn(Opcodes.GETFIELD, name, field, held)
            g.ret(held)
        }
        val any = ClassType(c, c.params.map { Arg(Variance.INV, Builtins.anyOrNull) }, false)
        val header = Header(SignatureWriter().method(emptyList(), listOf(any, any), Builtins.boolean), null, emptyList())
        method(PUBLIC or STATIC or FINAL, "equals-impl0", "($held$held)Z", null, header = header) { g ->
            val different = Label()
            g.load(held, 0)
            g.load(held, sizeOf(held))
            unequal(g, fieldDesc(underlying(c)), different)
            g.int(1)
            g.ret("Z")
            g.mv.visitLabel(different)
            g.int(0)
            g.ret("Z")
        }
        jvmInline.let { cw.visitAnnotation("L${it.id};", true).visitEnd() }
    }

    private fun valueMember(c: SourceClass, f: FunctionSymbol) {
        val p = underlying(c)
        val desc = f.desc()
        val self = selfDesc(c)
        val own = fieldDesc(p)
        val header = header(f, f.name, boxDesc(f, desc)).let { Header(it.signature, null, listOf(null)) }
        method(PUBLIC or STATIC, f.binaryName(), desc, c, header = header.onValue(c, boxDesc(f, desc))) { g ->
            when (f.name) {
                "toString" -> {
                    g.type(Opcodes.NEW, "java/lang/StringBuilder")
                    g.op(Opcodes.DUP)
                    g.special("java/lang/StringBuilder", "<init>", "()V")
                    fun text(s: String) { g.mv.visitLdcInsn(s); g.virtual("java/lang/StringBuilder", "append", "(Ljava/lang/String;)Ljava/lang/StringBuilder;") }
                    text(c.name + "(" + p.name + "=")
                    g.load(self, 0)
                    appendText(g, shown(p))
                    text(")")
                    g.virtual("java/lang/StringBuilder", "toString", "()Ljava/lang/String;")
                    g.ret(OBJECT)
                }
                "hashCode" -> { g.load(self, 0); hash(g, own); g.ret("I") }
                else -> {
                    val different = Label()
                    val other = sizeOf(self)
                    g.load(OBJECT, other)
                    g.type(Opcodes.INSTANCEOF, name)
                    g.mv.visitJumpInsn(Opcodes.IFEQ, different)
                    g.load(self, 0)
                    g.load(OBJECT, other)
                    g.coerce(OBJECT, self)
                    unequal(g, own, different)
                    g.int(1)
                    g.ret("Z")
                    g.mv.visitLabel(different)
                    g.int(0)
                    g.ret("Z")
                }
            }
        }
        onBox(f, PUBLIC, f.name, f.binaryName(), desc, header)
    }

    private fun arrayParam(d: String) = if (d.length == 2) d else "[$OBJECT"

    fun declares(name: String, desc: String) = name + raw(desc) in signatures
}
