package org.jetbrains.kotlin.direct

import org.jetbrains.kotlin.metadata.ProtoBuf
import org.jetbrains.org.objectweb.asm.Handle
import org.jetbrains.org.objectweb.asm.Label
import org.jetbrains.org.objectweb.asm.Opcodes
import org.jetbrains.org.objectweb.asm.Type as AsmType

private const val K = "L$KSERIALIZER;"
private const val DESCRIPTOR = "Lkotlinx/serialization/descriptors/SerialDescriptor;"
private const val PLUGIN_DESCRIPTOR = SERIAL_INTERNAL + "PluginGeneratedSerialDescriptor"
private const val CONSTRUCTOR_MARKER = SERIAL_INTERNAL + "SerializationConstructorMarker"
private const val CODING = SERIALIZATION + "encoding/"
private const val STRATEGY = "Lkotlinx/serialization/SerializationStrategy;"
private const val READING = "Lkotlinx/serialization/DeserializationStrategy;"
private const val KCLASS = "Lkotlin/reflect/KClass;"
private const val NOTE = "Ljava/lang/annotation/Annotation;"
private const val LAZY = "Lkotlin/Lazy;"

private const val CHILDREN = "\$childSerializers"
private const val CACHED_SERIALIZER = "\$cachedSerializer\$delegate"
private const val CACHED_DESCRIPTOR = "\$cachedDescriptor"

/** Why nobody is to use the class of a serializer. */
internal const val HIDDEN_CLASS = "This synthesized declaration should not be used directly"

/** Puts one value on the stack. */
private typealias Push = (MethodGen) -> Unit

/** The JVM name of the class that the plugin adds to [c]. */
internal fun serializerOf(c: ClassSymbol): String = c.jvmName + "$" + GENERATED

private fun nullable(push: Push): Push = { g ->
    push(g)
    g.static(SERIALIZATION + "builtins/BuiltinSerializersKt", "getNullable", "($K)$K")
}

private fun array(g: MethodGen, element: String, items: List<Push?>) {
    g.int(items.size)
    g.newArray(element)
    for ((i, push) in items.withIndex()) {
        g.op(Opcodes.DUP)
        g.int(i)
        if (push == null) g.op(Opcodes.ACONST_NULL) else push(g)
        g.op(Opcodes.AASTORE)
    }
}

/**
 * Makes the code that creates serializers for the types inside [scope], whose
 * type parameters have theirs from [parameter]. [root] is the class that is
 * serialized, and null in the function that hands out its serializer.
 */
private class Maker(
    private val serials: Serialization, private val file: SourceFile, private val root: SourceClass?,
    private val scope: ClassSymbol, private val parameter: ((Int) -> Push)?,
) {
    fun index(t: Type): Int? = (t as? ParamType)?.let { p -> scope.params.indexOfFirst { it === p.param }.takeIf { it >= 0 } ?: decline("type parameter out of reach") }

    /** The serializer of a type, one for null too if the type admits it. Null if it is not known here. */
    fun child(t: Type): Push? = made(if (t is ParamType) null else serials.find(t, file), t)

    private fun made(s: Serializer?, t: Type): Push? = make(s, t, index(t))?.let { orNull(it, t) }

    private fun orNull(push: Push, t: Type): Push =
        if (!t.nullable) push else nullable(push)

    private fun new(owner: String, desc: String, vararg args: Push): Push {
        if (owner.startsWith(SERIALIZATION)) serials.checkMethod(owner, "<init>", desc)
        return { g ->
            g.type(Opcodes.NEW, owner)
            g.op(Opcodes.DUP)
            for (a in args) a(g)
            g.special(owner, "<init>", desc)
        }
    }

    private fun text(s: String): Push = { g -> g.mv.visitLdcInsn(s) }
    private val nothing: Push = { g -> g.op(Opcodes.ACONST_NULL) }
    private fun kClass(c: ClassSymbol): Push {
        if (c.id == "kotlin/Array") decline("class of a serialized array")
        return { g -> g.gen(ClassLit(c.plain(false), null, serials.kClass), KCLASS) }
    }

    /** The class of what an array holds, which are objects. */
    private fun elementClass(t: Type): Push {
        if (t !is ClassType) decline("serialized array of a type parameter")
        return { g ->
            g.mv.visitLdcInsn(AsmType.getType(boxed(descOf(t))))
            g.static("kotlin/jvm/internal/Reflection", "getOrCreateKotlinClass", "(Ljava/lang/Class;)$KCLASS")
        }
    }

    private fun notes(all: List<Note>): Push = { g -> array(g, NOTE, all.map { n -> { h: MethodGen -> h.note(n) } }) }
    private fun unit(): Push = make(Serializer(serials.needed("UnitSerializer")), Builtins.unit, null)!!

    /** The class of a type, or of the bound of a type parameter. */
    private fun classOf(t: Type): ClassSymbol = when (t) {
        is ClassType -> t.symbol
        is ParamType -> classOf(serials.bound(t.param))
        else -> decline("type of a serialized property")
    }

    fun make(s: Serializer?, t: Type, index: Int?): Push? {
        if (s == null) return if (index == null) null else parameter?.invoke(index)
        val c = classOf(t)
        if (s.generated && s.symbol.params.isEmpty()) return serializerOf(s.symbol).let { name -> { g -> g.mv.visitFieldInsn(Opcodes.GETSTATIC, name, "INSTANCE", "L$name;") } }
        if (!s.generated && s.symbol.isObject) return single(s.symbol, c)
        val args = (t as? ClassType)?.let(serials::arguments).orEmpty()
        val short = root != null && !(t is ClassType && c.isInterface) && s == serials.ofClass(c)
        val library = if (s.generated) "" else s.symbol.jvmName.removePrefix(SERIALIZATION).removePrefix("internal/")
        if (library != s.symbol.jvmName) when (library) {
            "PolymorphicSerializer" -> {
                if (short) offered(c, List(c.params.size) { unit() })?.let { return it }
                return new(s.symbol.jvmName, "($KCLASS[$NOTE)V", kClass(c), notes(if (t is ClassType) serials.infos(c) else emptyList()))
            }
            "ContextualSerializer" -> return contextual(s.symbol.jvmName, t, c, args, index)
            "ObjectSerializer" -> return new(s.symbol.jvmName, "(${STRING}Ljava/lang/Object;[$NOTE)V", text(serials.serialName(c)), { g -> g.gen(ObjectRef(c), "Ljava/lang/Object;") }, notes(serials.infos(c)))
            "SealedClassSerializer" -> return sealed(s, t as? ClassType ?: decline("type of a serialized property"))
            "EnumSerializer" -> return enum(c)
            "ReferenceArraySerializer" -> return new(s.symbol.jvmName, "($KCLASS$K)V", elementClass(args.single()), child(args.single()) ?: return null)
        }
        if (short || s.generated) {
            val given = args.map { child(it) ?: return null }
            if (short) offered(c, given)?.let { return it }
            if (s.generated) return new(serializerOf(s.symbol), "(${K.repeat(given.size)})V", *given.toTypedArray())
        }
        val constructor = s.symbol.constructors.let { all -> all.find { it.primary } ?: all.singleOrNull() } ?: decline("serializer without a primary constructor")
        val given = if (constructor.inputs.isEmpty()) emptyList() else args.map { child(it) ?: return null }
        if (given.size != constructor.inputs.size) decline("parameters of a serializer")
        return { g ->
            g.type(Opcodes.NEW, s.symbol.jvmName)
            g.op(Opcodes.DUP)
            for (a in given) a(g)
            g.special(s.symbol.jvmName, "<init>", constructor.desc())
        }
    }

    /** A serializer that is an object. A private one of another file comes from the class that it is for. */
    private fun single(o: ClassSymbol, c: ClassSymbol): Push {
        if (root != null && o is SourceClass && generateSequence<ClassSymbol>(o) { it.outer }.any { it.visibility == Visibility.PRIVATE } && o.file !== file)
            return offered(c, emptyList()) ?: decline("private serializer")
        return { g -> g.gen(ObjectRef(o), "Ljava/lang/Object;") }
    }

    /** Asks the companion object of the class, or the class itself if it is an object. */
    private fun offered(c: ClassSymbol, args: List<Push>): Push? {
        val holder = (if (c.isObject) c else c.companion) ?: return null
        val f = holder.functions("serializer").filter { it.inputs.size == c.params.size }.let { if (it.size > 1) decline("several functions for a serializer") else it.singleOrNull() } ?: return null
        if (args.size != f.inputs.size) decline("parameters of a serializer")
        if (holder.visibility == Visibility.PRIVATE && (holder !is SourceClass || holder.file !== file)) decline("private companion object")
        return { g ->
            g.gen(ObjectRef(holder), "L${holder.jvmName};")
            for (a in args) a(g)
            g.virtual(holder.jvmName, f.binaryName(), f.desc())
        }
    }

    private fun contextual(owner: String, t: Type, c: ClassSymbol, args: List<Type>, index: Int?): Push? {
        if (index == null && t is ParamType) return null
        val instead = serials.findDirectly(t)?.takeIf { it.symbol.jvmName != owner }
        val fallback = if (instead == null && t !is ParamType) nothing else made(instead, t) ?: nothing
        val given = args.map { child(it) ?: return null }
        return new(owner, "($KCLASS$K[$K)V", kClass(c), fallback, { g -> array(g, K, given) })
    }

    private fun enum(c: ClassSymbol): Push {
        if (root != null) offered(c, emptyList())?.let { return it }
        val plain = c !is SourceClass || !serials.isSaying(c.notes) && c.entries.none { serials.isSaying(it.notes) }
        if (c !is SourceClass) serials.checkPlain(c)
        val base = "$STRING[Ljava/lang/Enum;"
        val name = if (plain) "createSimpleEnumSerializer" else "createAnnotatedEnumSerializer"
        val desc = if (plain) "($base)$K" else "($base[$STRING[[$NOTE[$NOTE)$K"
        val owner = SERIAL_INTERNAL + "EnumsKt"
        // Before 1.5, the library had the class alone, and K2 wrote a serializer for each enum with an annotation.
        if (plain && !serials.hasMethod(owner, name, desc) && !serials.serializable(c))
            return new(serials.needed("EnumSerializer").jvmName, "($base)V", text(serials.serialName(c)), { g -> g.static(c.jvmName, "values", "()[L${c.jvmName};") })
        serials.checkMethod(owner, name, desc)
        fun said(all: List<Note>): Push? = serials.infos(all).let { if (it.isEmpty()) null else notes(it) }
        return { g ->
            g.mv.visitLdcInsn(serials.serialName(c))
            g.static(c.jvmName, "values", "()[L${c.jvmName};")
            if (!plain) {
                array(g, STRING, c.entries.map { e -> serials.serialName(e.notes)?.let(::text) })
                array(g, "[$NOTE", c.entries.map { e -> said(e.notes) })
                (said(c.notes) ?: nothing)(g)
            }
            g.static(owner, name, desc)
        }
    }

    private fun sealed(s: Serializer, t: ClassType): Push {
        val c = t.symbol
        if (root != null && s == serials.ofClass(c)) {
            val given = t.args.map { a ->
                val of = a.type
                if (a.variance == Variance.STAR) unit() else (if (of is ParamType) make(null, of, index(of)) else make(serials.find(of, file), of, null)) ?: unit()
            }
            offered(c, given)?.let { return it }
        }
        val below = serials.below(c, file)
        val serializers = below.map { (k, of) ->
            val view = k.ancestry.getValue(c)
            Maker(serials, file, root, k) { i -> above(t, view, k.params[i]) }.make(of, k.self, null) ?: decline("serializer of a subclass")
        }
        return new(s.symbol.jvmName, "($STRING$KCLASS[$KCLASS[$K[$NOTE)V",
            text(serials.serialName(c)), kClass(c), { g -> array(g, KCLASS, below.map { kClass(it.first) }) }, { g -> array(g, K, serializers) }, notes(serials.infos(c)))
    }

    /** The serializer for a type parameter of a subclass, which the sealed class [t] sees as [view]. */
    private fun above(t: ClassType, view: ClassType, p: TypeParam): Push {
        val i = view.args.indexOfFirst { (it.type as? ParamType)?.param === p }
        val given = t.args.getOrNull(i)?.takeIf { it.variance != Variance.STAR }?.type
        if (given != null && given !is ParamType) return make(serials.find(given, file), given, null) ?: decline("serializer of a subclass")
        if (given is ParamType && parameter != null) return parameter.invoke(index(given)!!)
        val bound = serials.bound(p)
        return make(Serializer(serials.needed("PolymorphicSerializer")), bound, null)!!
    }
}

/** Makes the serializer of a type without the search at run time, or null where that could find another one. */
internal fun Serialization.direct(t: Type): ((MethodGen) -> Unit)? {
    if (t !is ClassType || t.args.any { it.variance == Variance.STAR }) return null
    val c = t.symbol
    val args = t.args.map { direct(it.type) ?: return null }
    val own = c.kind != ClassKind.INTERFACE && serializable(c) && with(c) == null
    val made: Push = if (own) {
        val holder = (if (c.isObject) c else c.companion) ?: return null
        if (generateSequence(holder) { it.outer }.any { it.visibility != Visibility.PUBLIC }) return null
        val f = holder.functions("serializer").singleOrNull { it.inputs.size == args.size } ?: return null
        ({ g ->
            g.gen(ObjectRef(holder), "L${holder.jvmName};")
            for (a in args) a(g)
            g.virtual(holder.jvmName, "serializer", f.desc())
        })
    } else {
        val s = standard(c) ?: return null
        if (s.isObject) ({ g -> g.gen(ObjectRef(s), OBJECT) })
        else {
            val desc = "(${K.repeat(args.size)})V"
            checkMethod(s.jvmName, "<init>", desc)
            ({ g ->
                g.type(Opcodes.NEW, s.jvmName)
                g.op(Opcodes.DUP)
                for (a in args) a(g)
                g.special(s.jvmName, "<init>", desc)
            })
        }
    }
    return if (!t.nullable) made else nullable(made)
}

/** Writes what the serialization plugin of K2 adds to the class [c]. */
internal class SerialEmitter(private val out: FileEmitter, private val serials: Serialization, private val c: SourceClass) {
    private val file = c.file
    private val name = c.jvmName
    private val module get() = out.module
    private val any get() = ClassType(serials.needed("KSerializer"), listOf(Arg(Variance.STAR, Builtins.anyOrNull)), false)
    private val generic = c.params.isNotEmpty()
    private val written = serializerOf(c)

    /** What the Compose plugin tells its runtime about the serializer. */
    val mark: StableMark? = if (module.options.compose) StableMark.ofSerializer(c.params.size, module.options.composesFirst) else null

    /** Whether the class has the constructor and the method that its serializer uses. */
    private val whole = serials.isInternal(c) && !c.value
    private val shape = if (serials.isInternal(c)) serials.of(c) else null
    private val elements = shape?.properties.orEmpty().map { serials.element(it, file) }

    /** What the class keeps to make each serializer only once, or null for one that needs no such place. */
    private val children: List<Push?> = if (!whole) emptyList() else shape!!.properties.zip(elements).map { (p, e) ->
        val s = e.serializer
        if (s == null || s.symbol.isObject || s.generated && s.symbol.params.isEmpty() || p.type.holds and PARAMETERS != 0) null
        else Maker(serials, file, c, c, null).make(s, p.type, null)
    }
    private val keepsChildren = children.any { it != null }
    private val keepsDescriptor = whole && generic && serials.hasGenerated(c)
    private val keepsSerializer = serials.offers(c) && serials.with(c)?.isObject != true &&
        (c.isObject || c.kind == ClassKind.ENUM || !generic && serials.isOpenKind(c))

    /** Whether the class has a class of its own for its serializer. */
    val isWritten: Boolean get() = serials.hasGenerated(c)

    /** Whether the class initializer has something to do. */
    val hasStatics: Boolean get() = keepsChildren || keepsDescriptor || keepsSerializer

    private fun own(): Push = Maker(serials, file, null, c, null).make(serials.findDirectly(c.self), c.self, null) ?: decline("serializer of the class itself")

    // ---- in the class itself ----

    fun members(gen: ClassGen) {
        fun static(name: String, desc: String, signature: String?) = gen.declareField(Opcodes.ACC_PRIVATE or Opcodes.ACC_STATIC or Opcodes.ACC_FINAL, name, desc, signature, null).visitEnd()
        if (keepsChildren) static(CHILDREN, "[$LAZY", "[Lkotlin/Lazy<L$KSERIALIZER<Ljava/lang/Object;>;>;")
        if (keepsDescriptor) static(CACHED_DESCRIPTOR, DESCRIPTOR, null)
        if (keepsSerializer) static(CACHED_SERIALIZER, LAZY, "Lkotlin/Lazy<L$KSERIALIZER<Ljava/lang/Object;>;>;")
        if (!whole) return
        writeSelf(gen)
        constructor(gen)
    }

    /** Fills what even the initializer of the companion object can need. */
    fun first(gen: ClassGen, g: MethodGen) {
        if (!keepsChildren) return
        array(g, LAZY, children.mapIndexed { i, push -> if (push == null) null else { h: MethodGen -> lazy(gen, h, "_childSerializers\$_anonymous_" + if (i == 0) "" else "\$$i", push) } })
        g.mv.visitFieldInsn(Opcodes.PUTSTATIC, name, CHILDREN, "[$LAZY")
    }

    /** Fills the rest. The initializer of a companion object that asks for it finds nothing, as with K2. */
    fun last(gen: ClassGen, g: MethodGen) {
        if (keepsDescriptor) {
            descriptor(g) { it.op(Opcodes.ACONST_NULL) }
            g.mv.visitFieldInsn(Opcodes.PUTSTATIC, name, CACHED_DESCRIPTOR, DESCRIPTOR)
        }
        if (keepsSerializer) {
            lazy(gen, g, "_cachedSerializer\$_anonymous_", own())
            g.mv.visitFieldInsn(Opcodes.PUTSTATIC, name, CACHED_SERIALIZER, LAZY)
        }
    }

    private fun lazy(gen: ClassGen, g: MethodGen, method: String, push: Push) {
        gen.method(Opcodes.ACC_PRIVATE or Opcodes.ACC_STATIC or Opcodes.ACC_FINAL or Opcodes.ACC_SYNTHETIC, method, "()$K", null) { h -> push(h); h.ret(K) }
        g.mv.visitFieldInsn(Opcodes.GETSTATIC, "kotlin/LazyThreadSafetyMode", "PUBLICATION", "Lkotlin/LazyThreadSafetyMode;")
        val code = Handle(Opcodes.H_INVOKESTATIC, gen.name, method, "()$K", gen.isInterface)
        Implemented("invoke", "()Lkotlin/jvm/functions/Function0;", "()Ljava/lang/Object;", code, "()$K", false).write(g.mv)
        g.static("kotlin/LazyKt", "lazy", "(Lkotlin/LazyThreadSafetyMode;Lkotlin/jvm/functions/Function0;)$LAZY")
    }

    /** The function that hands out the serializer, in the companion object or in the object itself. */
    fun serializer(g: MethodGen) {
        if (keepsSerializer) {
            own(g, CACHED_SERIALIZER, LAZY)
            g.iface("kotlin/Lazy", "getValue", "()Ljava/lang/Object;")
            g.type(Opcodes.CHECKCAST, KSERIALIZER)
        } else {
            val maker = Maker(serials, file, null, c) { i -> { h -> h.load(K, 1 + i) } }
            (maker.make(serials.findDirectly(c.self), c.self, null) ?: decline("serializer of the class itself"))(g)
        }
        g.ret(K)
    }

    private fun writeName(k: ClassSymbol): String = if (k.modality == Modality.FINAL) "write\$Self\$" + sanitize(out.module.name) else "write\$Self"
    private fun writeDesc(k: ClassSymbol) = "(L${k.jvmName};L${CODING}CompositeEncoder;$DESCRIPTOR${K.repeat(k.params.size)})V"

    private val static = Note("kotlin/jvm/JvmStatic", true, emptyList())

    /** The members that only the metadata of the class knows, each with its name and descriptor in the class file. */
    fun hidden(): List<Triple<FunctionSymbol, String, String>> {
        if (!whole) return emptyList()
        val own = c.params.map { p -> TypeParam(p.name, Variance.INV).also { it.bounds = listOf(Builtins.anyOrNull) } }
        val write = member("write\$Self", Builtins.unit, Param("self", if (own.isEmpty()) c.self else ClassType(c, own.map { Arg(Variance.INV, it.type) }, false)),
            Param("output", type("encoding/CompositeEncoder")), Param("serialDesc", type("descriptors/SerialDescriptor")), *own.mapIndexed { i, p -> Param("typeSerial$i", type("KSerializer", p.type)) }.toTypedArray())
        write.typeParams = own.onEach { it.owner = write }
        write.notes = listOf(static)
        write.visibility = if (c.modality == Modality.FINAL) Visibility.INTERNAL else Visibility.PUBLIC
        return listOf(Triple(constructorOf(c), "<init>", out.constructorDesc(constructorOf(c))), Triple(write, writeName(c), writeDesc(c)))
    }

    private fun type(of: String, vararg args: Type) = ClassType(serials.needed(of), args.map { Arg(Variance.INV, it) }, false)

    private fun member(name: String, back: Type, vararg params: Param) = FunctionSymbol(name).also {
        it.origin = Origin.SOURCE
        it.file = file
        it.params = params.asList()
        it.result = back
        it.intrinsic = "serial:member"
    }

    /** The properties that are serialized, for a class that others can extend. */
    val order: List<String> get() = if (serials.isInternal(c) && c.modality != Modality.FINAL) shape!!.properties.map { it.symbol.name } else emptyList()

    /** The functions of the serializer. */
    fun functions(): List<Triple<FunctionSymbol, String, String>> {
        val list = ClassType(module.library.classOrNull("kotlin/Array")!!, listOf(Arg(Variance.INV, any)), false)
        val result = if (c.value) OBJECT else "L$name;"
        fun of(owner: String, f: FunctionSymbol, desc: String): Triple<FunctionSymbol, String, String> {
            f.returnStatus = serials.needed(owner).functions(f.name).singleOrNull()?.returnStatus
            return Triple(f, f.name, desc)
        }
        return listOfNotNull(
            of("GeneratedSerializer", member("childSerializers", list), "()[$K"),
            of("DeserializationStrategy", member("deserialize", self, Param("decoder", type("encoding/Decoder"))), "(L${CODING}Decoder;)$result"),
            of("SerializationStrategy", member("serialize", Builtins.unit, Param("encoder", type("encoding/Encoder")), Param("value", self)), "(L${CODING}Encoder;$result)V"),
            if (generic) of("GeneratedSerializer", member("typeParametersSerializers", list), "()[$K") else null,
        )
    }

    /** The constructors of the serializer. */
    fun constructors(): List<Triple<FunctionSymbol, String, String>> = listOfNotNull(
        Triple(member("<init>", c.self).also { it.visibility = Visibility.PRIVATE; it.primary = true }, "<init>", "()V"),
        if (!generic) null else Triple(member("<init>", c.self, *params.mapIndexed { i, p -> Param("typeSerial$i", type("KSerializer", p.type)) }.toTypedArray()), "<init>", "(${K.repeat(c.params.size)})V"),
    )

    val descriptor: PropertySymbol get() = PropertySymbol("descriptor").also {
        it.origin = Origin.SOURCE
        it.type = type("descriptors/SerialDescriptor")
        it.getter = Accessor("getDescriptor", "()$DESCRIPTOR")
        it.returnStatus = ProtoBuf.ReturnValueStatus.UNSPECIFIED
        it.fieldName = "descriptor"
    }

    /** The serializer has type parameters of its own. */
    val params: List<TypeParam> = c.params.map { p -> TypeParam(p.name, Variance.INV).also { it.bounds = listOf(Builtins.anyOrNull) } }
    private val self: ClassType get() = if (params.isEmpty()) c.self else ClassType(c, params.map { Arg(Variance.INV, it.type) }, false)
    val interfaceType: ClassType get() = type("GeneratedSerializer", self)

    /** Lets the default values and initializers read the properties where they would read the parameters of the constructor. */
    private fun properties(g: MethodGen) {
        for (p in c.allDeclaredProperties) p.param?.local?.let { l -> g.env.slots[l] = Slot(-1, g.desc(l.type), false, property = p) }
    }

    private fun read(p: PropertySymbol, type: Type): Expr = GetProp(p, ThisRef(c, c.self), null, type)
    private fun default(p: PropertySymbol): Expr = p.param?.let { c.initFrame!!.defaults.getValue(it.local!!) } ?: p.initial ?: decline("property without a default value")

    private fun child(i: Int, parameter: (Int) -> Push): Push {
        if (children.getOrNull(i) != null) return { g ->
            own(g, CHILDREN, "[$LAZY")
            g.int(i)
            g.op(Opcodes.AALOAD)
            g.iface("kotlin/Lazy", "getValue", "()Ljava/lang/Object;")
            g.type(Opcodes.CHECKCAST, KSERIALIZER)
        }
        val maker = Maker(serials, file, c, c, parameter)
        val t = shape!!.properties[i].type
        return maker.make(elements[i].serializer, t, maker.index(t)) ?: decline("serializer of a property")
    }

    private fun writeSelf(gen: ClassGen) {
        val header = Header(null, null, emptyList(), listOf(static))
        gen.method(Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC or Opcodes.ACC_FINAL or Opcodes.ACC_SYNTHETIC, writeName(c), writeDesc(c), c, header = header) { g ->
            val parameter = { i: Int -> { h: MethodGen -> h.load(K, 3 + i) } }
            shape!!.above?.let { t ->
                for (i in 0..2) g.load(OBJECT, i)
                val maker = Maker(serials, file, c, c, parameter)
                for (a in serials.arguments(t)) if (a is ParamType && a.nullable) decline("nullable type parameter for a superclass") else (maker.child(a) ?: decline("serializer for a superclass"))(g)
                g.static(t.symbol.jvmName, writeName(t.symbol), writeDesc(t.symbol))
            }
            for (i in shape.inherited until shape.properties.size) {
                val p = shape.properties[i]
                val next = Label()
                val write = Label()
                val mode = serials.note(p.symbol.notes, "EncodeDefault")?.let { n -> (n.args.find { it.first == "mode" }?.second as EntryValue?)?.name ?: "ALWAYS" }
                if (p.optional && mode != "ALWAYS") {
                    if (mode == null) {
                        g.load(OBJECT, 1)
                        g.load(OBJECT, 2)
                        g.int(i)
                        g.iface(CODING + "CompositeEncoder", "shouldEncodeElementDefault", "(${DESCRIPTOR}I)Z")
                        g.mv.visitJumpInsn(Opcodes.IFNE, write)
                    }
                    val env = g.env
                    g.env = Env(null, Self(c, 0), Subst.NONE)
                    properties(g)
                    equal(g, p, next)
                    g.env = env
                }
                g.mv.visitLabel(write)
                g.load(OBJECT, 1)
                g.load(OBJECT, 2)
                g.int(i)
                encode(g, i, "Element", if (elements[i].serializer == null && !elements[i].byParameter) null else child(i, parameter), "${DESCRIPTOR}I", CODING + "CompositeEncoder") { g.gen(read(p.symbol, p.type), it) }
                g.mv.visitLabel(next)
            }
            g.ret(NONE)
        }
    }

    /** Calls the method that writes the value which [value] pushes. */
    private fun encode(g: MethodGen, i: Int, suffix: String, serializer: Push?, before: String, owner: String, value: (String) -> Unit) {
        val e = elements[i]
        if (serializer == null) {
            val d = descOf(shape!!.properties[i].type)
            value(d)
            g.iface(owner, "encode" + e.method + suffix, "($before$d)V")
            return
        }
        serializer(g)
        value(OBJECT)
        g.iface(owner, "encode" + e.method + "Serializable" + suffix, "($before$STRATEGY$OBJECT)V")
    }

    /** Jumps to [to] if the property has its default value. */
    private fun equal(g: MethodGen, p: SerialProperty, to: Label) {
        val t = p.type
        val id = (t as? ClassType)?.symbol?.id
        val default = default(p.symbol)
        if (id == "kotlin/Array" || id != null && id.endsWith("Array") && id.startsWith("kotlin/")) {
            val d = descOf(t)
            val array = if (id == "kotlin/Array") "[$OBJECT" else raw(d)
            g.gen(read(p.symbol, t), d)
            g.beneath(d) { g.arg(default, t, d) }
            if (id == "kotlin/Array") g.static("kotlin/collections/ArraysKt", "contentDeepEquals", "($array$array)Z") else g.static("java/util/Arrays", "equals", "($array$array)Z")
            return g.mv.visitJumpInsn(Opcodes.IFNE, to)
        }
        val floating = id == "kotlin/Double" || id == "kotlin/Float"
        // Whatever number the default is written as, it is compared as one of the type.
        if (!floating && !(t is ClassType && isNumber(t.symbol)) || (default.real as? Const)?.let { it.value == null } == true) return g.branch(Equals(read(p.symbol, t), default, false, false), to, true)
        val d = descOf(t)
        val raw = isPrimitive(raw(d)) && !t.nullable
        g.gen(read(p.symbol, t), d)
        if (!raw) g.coerce(d, OBJECT)
        g.beneath(if (raw) raw(d) else OBJECT) { g.arg(default, t, d) }
        if (!raw) {
            g.coerce(d, OBJECT)
            g.static("kotlin/jvm/internal/Intrinsics", "areEqual", "($OBJECT$OBJECT)Z")
            return g.mv.visitJumpInsn(Opcodes.IFNE, to)
        }
        when (raw(d)) {
            "D", "F" -> g.static(boxOf(raw(d)), "compare", "($d$d)I")
            "J" -> g.op(Opcodes.LCMP)
            else -> return g.mv.visitJumpInsn(Opcodes.IF_ICMPEQ, to)
        }
        g.mv.visitJumpInsn(Opcodes.IFEQ, to)
    }

    private fun isNumber(c: ClassSymbol) = c.id.length <= 14 && c.id.startsWith("kotlin/") && c.id.substring(7).removePrefix("U") in numbers

    // ---- the constructor for the serializer ----

    /** The parameters are the bits of what was read, the properties and one that tells the constructor from others. */
    private fun constructorOf(k: ClassSymbol): FunctionSymbol = serials.constructor(k as? SourceClass ?: decline("compiled superclass with a serializer"))

    /** Reads a private static field of the class, where the code can be that of another one. */
    private fun own(g: MethodGen, field: String, desc: String) { if (g.cls.name == name) g.mv.visitFieldInsn(Opcodes.GETSTATIC, name, field, desc) else g.staticField(name, field, desc) }

    private fun constructor(gen: ClassGen) {
        val f = constructorOf(c)
        val desc = out.constructorDesc(f)
        val descs = paramDescs(desc)
        val shape = shape!!
        val masks = shape.masks
        val hidden = f.isHiddenConstructor
        gen.method((if (hidden) Opcodes.ACC_PRIVATE else Opcodes.ACC_PUBLIC) or Opcodes.ACC_SYNTHETIC, "<init>", desc, null) { g ->
            val at = descs.runningFold(1) { slot, d -> slot + sizeOf(d) }
            if (serials.hasGenerated(c)) given(g, shape)
            g.load(OBJECT, 0)
            val above = shape.above
            if (above != null) {
                val super_ = constructorOf(above.symbol)
                val wanted = paramDescs(out.constructorDesc(super_))
                val count = serials.of(above.symbol as SourceClass).masks
                for (i in 0 until count) g.load("I", at[i])
                for (i in 0 until shape.inherited) { g.load(descs[masks + i], at[masks + i]); g.coerce(descs[masks + i], wanted[count + i]) }
                g.op(Opcodes.ACONST_NULL)
                if (super_.isHiddenConstructor) g.op(Opcodes.ACONST_NULL)
                g.special(above.symbol.jvmName, "<init>", wanted.joinToString("", "(") + (if (super_.isHiddenConstructor) MARKER else "") + ")V")
            } else {
                val t = c.supertypes.first { !it.symbol.isInterface }
                if (t.symbol.id == "kotlin/Any") g.special("java/lang/Object", "<init>", "()V")
                else g.constructorArgs(New(t.symbol.constructors.first { it.inputs.isEmpty() }, null, emptyArray(), t), emptyList())
            }
            properties(g)
            fun assign(p: PropertySymbol, value: () -> Unit) {
                g.load(OBJECT, 0)
                g.beneath(OBJECT, value)
                g.mv.visitFieldInsn(Opcodes.PUTFIELD, p.fieldOwner, p.fieldName, fieldDesc(p))
            }
            fun serial(p: PropertySymbol): Boolean {
                val i = shape.properties.indexOfFirst { it.symbol === p }
                if (i < 0) return false
                val d = descs[masks + i]
                fun take() = assign(p) { g.load(d, at[masks + i]); g.coerce(d, fieldDesc(p)) }
                if (!shape.properties[i].optional) { take(); return true }
                val seen = Label()
                val end = Label()
                g.load("I", at[i / 32])
                g.int(1 shl i % 32)
                g.op(Opcodes.IAND)
                g.mv.visitJumpInsn(Opcodes.IFNE, seen)
                assign(p) { g.arg(default(p), p.type, fieldDesc(p)) }
                g.mv.visitJumpInsn(Opcodes.GOTO, end)
                g.mv.visitLabel(seen)
                take()
                g.mv.visitLabel(end)
                return true
            }
            for (p in c.allDeclaredProperties) if (p.param != null && !serial(p)) {
                if (!p.param!!.default) decline("transient property without a value")
                assign(p) { g.arg(default(p), p.type, fieldDesc(p)) }
            }
            // The initializers stand in the order of the source, without those that a new object needs none for.
            val rest = ArrayDeque((c.initFrame!!.body as Block).body)
            for (n in c.initializers) {
                if (c.file.ast.kind(n) == CLASS_INITIALIZER) { g.gen(rest.removeFirst(), NONE); continue }
                val p = c.allDeclaredProperties.first { it.node == n }
                val set = (rest.firstOrNull() as? SetField)?.takeIf { it.prop === p || it.prop === p.delegateField && p.delegateField != null }
                if (set != null) rest.removeFirst()
                if (!serial(p) && set != null) g.gen(set, NONE)
            }
            if (rest.isNotEmpty()) decline("initializer out of order")
            for ((_, field) in c.delegates) if (field.param == null) assign(field) { g.arg(field.initial!!, field.type, fieldDesc(field)) }
            g.ret(NONE)
        }
        if (!hidden) return
        gen.method(Opcodes.ACC_PUBLIC or Opcodes.ACC_SYNTHETIC, "<init>", desc.substringBefore(')') + MARKER + ")V", null) { g ->
            g.load(OBJECT, 0)
            var at = 1
            for (d in descs) { g.load(d, at); at += sizeOf(d) }
            g.special(name, "<init>", desc)
            g.ret(NONE)
        }
    }

    /** Fails if something is missing that has no default value. */
    private fun given(g: MethodGen, shape: SerialClass) {
        val required = List(shape.masks) { shape.required(it) }
        if (required.all { it == 0 }) return
        val fail = Label()
        val fine = Label()
        for ((i, bits) in required.withIndex()) {
            if (bits == 0) continue
            g.int(bits)
            g.int(bits)
            g.load("I", 1 + i)
            g.op(Opcodes.IAND)
            g.mv.visitJumpInsn(Opcodes.IF_ICMPNE, fail)
        }
        g.mv.visitJumpInsn(Opcodes.GOTO, fine)
        g.mv.visitLabel(fail)
        fun bits(push: (Int) -> Unit) {
            g.int(required.size)
            g.newArray("I")
            for (i in required.indices) { g.op(Opcodes.DUP); g.int(i); push(i); g.op(Opcodes.IASTORE) }
        }
        val many = required.size > 1
        if (many) { bits { g.load("I", 1 + it) }; bits { g.int(required[it]) } } else { g.load("I", 1); g.int(required[0]) }
        if (generic) g.mv.visitFieldInsn(Opcodes.GETSTATIC, name, CACHED_DESCRIPTOR, DESCRIPTOR)
        else {
            g.mv.visitFieldInsn(Opcodes.GETSTATIC, written, "INSTANCE", "L$written;")
            g.virtual(written, "getDescriptor", "()$DESCRIPTOR")
        }
        val ints = if (many) "[I[I" else "II"
        g.static(SERIAL_INTERNAL + "PluginExceptionsKt", if (many) "throwArrayMissingFieldException" else "throwMissingFieldException", "($ints$DESCRIPTOR)V")
        g.mv.visitLabel(fine)
    }

    // ---- the serializer ----

    /** Makes the descriptor of the class. [self] pushes the serializer, if there is one for all. */
    private fun descriptor(g: MethodGen, self: Push) {
        val inline = c.value
        val owner = if (inline) SERIAL_INTERNAL + "InlineClassDescriptor" else PLUGIN_DESCRIPTOR
        val desc = "(${STRING}L${SERIAL_INTERNAL}GeneratedSerializer;${if (inline) "" else "I"})V"
        serials.checkMethod(owner, "<init>", desc)
        g.type(Opcodes.NEW, owner)
        g.op(Opcodes.DUP)
        g.mv.visitLdcInsn(serials.serialName(c))
        self(g)
        if (!inline) g.int(shape!!.properties.size)
        g.special(owner, "<init>", desc)
        fun call(method: String, desc: String, push: Push) { g.op(Opcodes.DUP); push(g); g.virtual(owner, method, desc) }
        for (p in shape!!.properties) {
            call("addElement", "(${STRING}Z)V") { it.mv.visitLdcInsn(p.name); it.int(if (p.optional) 1 else 0) }
            for (n in serials.infos(p.symbol.notes)) call("pushAnnotation", "($NOTE)V") { it.note(n) }
        }
        for (n in serials.infos(c)) call("pushClassAnnotation", "($NOTE)V") { it.note(n) }
    }

    /** Writes the class of the serializer into [gen]. */
    fun serializer(gen: ClassGen) {
        val public = Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL
        val static = Opcodes.ACC_STATIC
        val owner = if (generic) 0 else static
        fun signature(params: List<Type>, back: Type?) = SignatureWriter().method(emptyList(), params, back)
        fun field(access: Int, name: String, desc: String, note: Boolean, signature: String? = null) =
            gen.declareField(access, name, desc, signature, null).let { if (note) it.visitAnnotation(NOT_NULL, false).visitEnd(); it.visitEnd() }
        gen.cw.visitAnnotation("Lkotlin/Deprecated;", true).let { a ->
            a.visit("message", HIDDEN_CLASS)
            a.visitEnum("level", "Lkotlin/DeprecationLevel;", "HIDDEN")
            a.visitEnd()
        }
        mark?.let { m ->
            write(m.note!!) { d, visible -> gen.cw.visitAnnotation(d, visible) }
            gen.stable()
            if (m.isWritten) gen.clinit { m.write(written, it) }
        }
        if (!generic) field(public or static, "INSTANCE", "L$written;", true)
        field(Opcodes.ACC_PRIVATE or Opcodes.ACC_FINAL or owner, "descriptor", DESCRIPTOR, true)
        for (i in c.params.indices) field(Opcodes.ACC_PRIVATE or Opcodes.ACC_FINAL or Opcodes.ACC_SYNTHETIC, "typeSerial$i", K, false, "L$KSERIALIZER<*>;")

        val given: (Int) -> Push = { i -> { g -> g.load(OBJECT, 0); g.mv.visitFieldInsn(Opcodes.GETFIELD, written, "typeSerial$i", K) } }
        gen.method(Opcodes.ACC_PRIVATE, "<init>", "()V", null) { g ->
            g.load(OBJECT, 0)
            g.special("java/lang/Object", "<init>", "()V")
            if (generic) {
                g.load(OBJECT, 0)
                descriptor(g) { it.load(OBJECT, 0) }
                g.mv.visitFieldInsn(Opcodes.PUTFIELD, written, "descriptor", DESCRIPTOR)
            }
            g.ret(NONE)
        }
        if (generic) gen.method(Opcodes.ACC_PUBLIC, "<init>", "(${K.repeat(c.params.size)})V", null, header = Header(signature(c.params.map { type("KSerializer", it.type) }, null), null, c.params.map { NOT_NULL })) { g ->
            for (i in c.params.indices) gen.check(g, 1 + i, "typeSerial$i")
            g.load(OBJECT, 0)
            g.special(written, "<init>", "()V")
            for (i in c.params.indices) { g.load(OBJECT, 0); g.load(OBJECT, 1 + i); g.mv.visitFieldInsn(Opcodes.PUTFIELD, written, "typeSerial$i", K) }
            g.ret(NONE)
        }

        val self = if (c.value) OBJECT else "L$name;"
        fun descriptorOf(g: MethodGen) {
            if (!generic) g.mv.visitFieldInsn(Opcodes.GETSTATIC, written, "descriptor", DESCRIPTOR)
            else { g.load(OBJECT, 0); g.mv.visitFieldInsn(Opcodes.GETFIELD, written, "descriptor", DESCRIPTOR) }
        }
        val encoder = "L${CODING}Encoder;"
        val decoder = "L${CODING}Decoder;"
        gen.method(public, "serialize", "($encoder$self)V", null, header = Header(signature(listOf(type("encoding/Encoder"), if (c.value) Builtins.any else c.self), Builtins.unit), null, listOf(NOT_NULL, NOT_NULL))) { g ->
            gen.check(g, 1, "encoder")
            gen.check(g, 2, "value")
            if (c.value) writeValue(g, given, ::descriptorOf) else {
                val desc = g.alloc(OBJECT)
                val to = g.alloc(OBJECT)
                descriptorOf(g)
                g.store(OBJECT, desc)
                g.load(OBJECT, 1)
                g.load(OBJECT, desc)
                g.iface(CODING + "Encoder", "beginStructure", "($DESCRIPTOR)L${CODING}CompositeEncoder;")
                g.store(OBJECT, to)
                g.load(OBJECT, 2)
                g.load(OBJECT, to)
                g.load(OBJECT, desc)
                for (i in c.params.indices) given(i)(g)
                g.static(name, writeName(c), writeDesc(c))
                g.load(OBJECT, to)
                g.load(OBJECT, desc)
                g.iface(CODING + "CompositeEncoder", "endStructure", "($DESCRIPTOR)V")
            }
            g.ret(NONE)
        }
        gen.method(public, "deserialize", "($decoder)$self", null, header = Header(signature(listOf(type("encoding/Decoder")), if (c.value) Builtins.any else c.self), NOT_NULL, listOf(NOT_NULL))) { g ->
            gen.check(g, 1, "decoder")
            if (c.value) readValue(g, given, ::descriptorOf) else read(g, given, ::descriptorOf)
            g.ret(OBJECT)
        }
        gen.method(public, "getDescriptor", "()$DESCRIPTOR", null, header = Header(null, NOT_NULL, emptyList())) { g -> descriptorOf(g); g.ret(OBJECT) }
        val listed = Header("()[L$KSERIALIZER<*>;", NOT_NULL, emptyList())
        gen.method(public, "childSerializers", "()[$K", null, header = listed) { g ->
            array(g, K, shape!!.properties.indices.map { i -> childOf(i, given) })
            g.ret(OBJECT)
        }
        if (generic) gen.method(public, "typeParametersSerializers", "()[$K", null, header = listed) { g ->
            array(g, K, c.params.indices.map(given))
            g.ret(OBJECT)
        } else if (serials.isAbstract("GeneratedSerializer", "typeParametersSerializers")) {
            val bodies = SERIAL_INTERNAL + "GeneratedSerializer"
            val desc = "(L$bodies;)[$K"
            serials.checkMethod("$bodies\$DefaultImpls", "typeParametersSerializers", desc)
            gen.method(Opcodes.ACC_PUBLIC, "typeParametersSerializers", "()[$K", null, header = listed) { g ->
                g.load(OBJECT, 0)
                g.static("$bodies\$DefaultImpls", "typeParametersSerializers", desc)
                g.ret(OBJECT)
            }
        }
        if (!c.value) {
            val bridge = Opcodes.ACC_PUBLIC or Opcodes.ACC_BRIDGE or Opcodes.ACC_SYNTHETIC
            gen.method(bridge, "serialize", "($encoder$OBJECT)V", null) { g ->
                for (i in 0..2) g.load(OBJECT, i)
                g.type(Opcodes.CHECKCAST, name)
                g.virtual(written, "serialize", "($encoder$self)V")
                g.ret(NONE)
            }
            gen.method(bridge, "deserialize", "($decoder)$OBJECT", null) { g ->
                g.load(OBJECT, 0)
                g.load(OBJECT, 1)
                g.virtual(written, "deserialize", "($decoder)$self")
                g.ret(OBJECT)
            }
        }
        if (!generic) gen.clinit { g ->
            g.type(Opcodes.NEW, written)
            g.op(Opcodes.DUP)
            g.special(written, "<init>", "()V")
            g.op(Opcodes.DUP)
            g.mv.visitFieldInsn(Opcodes.PUTSTATIC, written, "INSTANCE", "L$written;")
            val own = g.alloc(OBJECT)
            g.store(OBJECT, own)
            descriptor(g) { it.load(OBJECT, own) }
            g.mv.visitFieldInsn(Opcodes.PUTSTATIC, written, "descriptor", DESCRIPTOR)
        }
    }

    /** The serializer of a property among all of them, where one for null is needed as well. */
    private fun childOf(i: Int, parameter: (Int) -> Push): Push {
        val t = shape!!.properties[i].type
        val e = elements[i]
        val plain = if (e.serializer == null && !e.byParameter) Maker(serials, file, c, c, null).make(serials.findDirectly(t), t, null)!! else child(i, parameter)
        return if (!t.nullable) plain else nullable(plain)
    }

    private fun read(g: MethodGen, parameter: (Int) -> Push, descriptor: (MethodGen) -> Unit) {
        val shape = shape!!
        val f = constructorOf(c)
        val descs = paramDescs(out.constructorDesc(f))
        val from = CODING + "CompositeDecoder"
        val desc = g.alloc(OBJECT)
        val more = g.alloc("I")
        val index = g.alloc("I")
        val masks = List(shape.masks) { g.alloc("I") }
        val values = shape.properties.indices.map { g.alloc(descs[shape.masks + it]) }
        val decoder = g.alloc(OBJECT)
        descriptor(g)
        g.store(OBJECT, desc)
        g.int(1)
        g.store("I", more)
        for (slot in masks + index) { g.int(0); g.store("I", slot) }
        for ((i, slot) in values.withIndex()) { val d = descs[shape.masks + i]; g.default(d); g.store(d, slot) }
        g.load(OBJECT, 1)
        g.load(OBJECT, desc)
        g.iface(CODING + "Decoder", "beginStructure", "($DESCRIPTOR)L$from;")
        g.store(OBJECT, decoder)
        fun decode(i: Int) {
            val e = elements[i]
            val d = descs[shape.masks + i]
            g.load(OBJECT, decoder)
            g.load(OBJECT, desc)
            g.int(i)
            if (e.serializer == null && !e.byParameter) {
                val own = descOf(shape.properties[i].type)
                g.iface(from, "decode" + e.method + "Element", "(${DESCRIPTOR}I)$own")
                g.coerce(own, d)
            } else {
                child(i, parameter)(g)
                g.load(d, values[i])
                g.coerce(d, OBJECT)
                g.iface(from, "decode" + e.method + "SerializableElement", "(${DESCRIPTOR}I$READING$OBJECT)$OBJECT")
                g.coerce(OBJECT, d)
            }
            g.store(d, values[i])
            g.load("I", masks[i / 32])
            g.int(1 shl i % 32)
            g.op(Opcodes.IOR)
            g.store("I", masks[i / 32])
        }
        val loop = Label()
        val end = Label()
        g.load(OBJECT, decoder)
        g.iface(from, "decodeSequentially", "()Z")
        g.mv.visitJumpInsn(Opcodes.IFEQ, loop)
        for (i in shape.properties.indices) decode(i)
        g.mv.visitJumpInsn(Opcodes.GOTO, end)
        g.mv.visitLabel(loop)
        g.load("I", more)
        g.mv.visitJumpInsn(Opcodes.IFEQ, end)
        g.load(OBJECT, decoder)
        g.load(OBJECT, desc)
        g.iface(from, "decodeElementIndex", "($DESCRIPTOR)I")
        g.store("I", index)
        g.load("I", index)
        val done = Label()
        val unknown = Label()
        val cases = shape.properties.indices.map { Label() }
        g.mv.visitTableSwitchInsn(-1, cases.size - 1, unknown, done, *cases.toTypedArray())
        g.mv.visitLabel(done)
        g.int(0)
        g.store("I", more)
        g.mv.visitJumpInsn(Opcodes.GOTO, loop)
        for ((i, label) in cases.withIndex()) { g.mv.visitLabel(label); decode(i); g.mv.visitJumpInsn(Opcodes.GOTO, loop) }
        g.mv.visitLabel(unknown)
        val exception = SERIALIZATION + "UnknownFieldException"
        g.type(Opcodes.NEW, exception)
        g.op(Opcodes.DUP)
        g.load("I", index)
        g.special(exception, "<init>", "(I)V")
        g.op(Opcodes.ATHROW)
        g.mv.visitLabel(end)
        g.load(OBJECT, decoder)
        g.load(OBJECT, desc)
        g.iface(from, "endStructure", "($DESCRIPTOR)V")
        g.type(Opcodes.NEW, name)
        g.op(Opcodes.DUP)
        for (slot in masks) g.load("I", slot)
        for ((i, slot) in values.withIndex()) g.load(descs[shape.masks + i], slot)
        g.op(Opcodes.ACONST_NULL)
        // Without nests the serializer does not reach what is private.
        val marked = f.isHiddenConstructor && !out.nests
        if (marked) g.op(Opcodes.ACONST_NULL)
        g.special(name, "<init>", out.constructorDesc(f).let { if (marked) it.substringBefore(')') + MARKER + ")V" else it })
    }

    private fun writeValue(g: MethodGen, parameter: (Int) -> Push, descriptor: (MethodGen) -> Unit) {
        val none = Label()
        val end = Label()
        val p = shape!!.properties.single()
        g.load(OBJECT, 1)
        descriptor(g)
        g.iface(CODING + "Encoder", "encodeInline", "($DESCRIPTOR)$ENCODER")
        g.op(Opcodes.DUP)
        g.mv.visitJumpInsn(Opcodes.IFNULL, none)
        encode(g, 0, if (elements[0].serializer == null && !elements[0].byParameter) "" else "Value", if (elements[0].serializer == null && !elements[0].byParameter) null else child(0, parameter), "", CODING + "Encoder") {
            g.load(OBJECT, 2)
            g.type(Opcodes.CHECKCAST, name)
            val d = fieldDesc(p.symbol)
            g.virtual(name, "unbox-impl", "()${raw(d)}")
            g.coerce(d, it)
        }
        g.mv.visitJumpInsn(Opcodes.GOTO, end)
        g.mv.visitLabel(none)
        g.op(Opcodes.POP)
        g.mv.visitLabel(end)
    }

    private fun readValue(g: MethodGen, parameter: (Int) -> Push, descriptor: (MethodGen) -> Unit) {
        val p = shape!!.properties.single()
        val e = elements[0]
        val d = fieldDesc(p.symbol)
        g.load(OBJECT, 1)
        descriptor(g)
        g.iface(CODING + "Decoder", "decodeInline", "($DESCRIPTOR)$DECODER")
        if (e.serializer == null && !e.byParameter) {
            val own = descOf(p.type)
            g.iface(CODING + "Decoder", "decode" + e.method, "()$own")
            g.coerce(own, d)
        } else {
            child(0, parameter)(g)
            g.iface(CODING + "Decoder", "decode" + e.method + "SerializableValue", "($READING)$OBJECT")
            g.coerce(OBJECT, d)
        }
        g.valueConstructor(c.constructors.first { it.primary })
        g.static(name, "box-impl", "(${raw(d)})L$name;")
    }

    private companion object {
        val numbers = setOf("Byte", "Short", "Int", "Long", "Char", "Boolean")
        const val ENCODER = "L${CODING}Encoder;"
        const val DECODER = "L${CODING}Decoder;"
    }
}
