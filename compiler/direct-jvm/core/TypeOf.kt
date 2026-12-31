package org.jetbrains.kotlin.direct

import org.jetbrains.org.objectweb.asm.Opcodes
import org.jetbrains.org.objectweb.asm.Type as AsmType

private const val KTYPE = "Lkotlin/reflect/KType;"
private const val PARAMETER = "Lkotlin/reflect/KTypeParameter;"
private const val CLASSIFIER = "Lkotlin/reflect/KClassifier;"
private const val PROJECTION = "Lkotlin/reflect/KTypeProjection;"
private const val VARIANCE = "Lkotlin/reflect/KVariance;"
private const val JAVA_CLASS = "Ljava/lang/Class;"

internal val FunctionSymbol.isEnumEntries: Boolean get() = name == "enumEntries" && pack == "kotlin/enums" && origin == Origin.KOTLIN && owner == null && params.isEmpty()
internal val FunctionSymbol.isTypeOf: Boolean get() = name == "typeOf" && pack == "kotlin/reflect" && origin == Origin.KOTLIN && owner == null

/** Writes the code that builds the `KType` of a type at run time. */
internal class TypeOf(private val g: MethodGen) {
    private val saved = HashMap<TypeParam, Int>()

    fun write(type: Type) {
        val whole = written(settled(type))
        val count = LinkedHashMap<TypeParam, Int>()
        count(whole, false, count)
        // Type parameters that occur more than once can be in their own bounds, so they come first.
        val several = count.filter { it.value > 1 }.keys
        for (p in several) { parameter(p); saved[p] = g.alloc(OBJECT).also { g.store(PARAMETER, it) } }
        for (p in several) { g.load(PARAMETER, saved.getValue(p)); bounds(p) }
        value(whole, false)
    }

    private fun written(t: Type): Type = when (t) {
        is ClassType -> ClassType(t.symbol, t.args.mapIndexed { i, a ->
            if (a.type is InterType && (a.variance == Variance.IN || t.symbol.params[i].variance == Variance.IN)) Arg(a.variance, a.type.taken) else Arg(a.variance, written(a.type))
        }, t.nullable, t.ext, t.written, t.contexts)
        is FlexType -> t.map(::written)
        else -> t
    }

    private fun count(t: Type, inBound: Boolean, to: MutableMap<TypeParam, Int>) {
        when (t) {
            is ClassType -> for (a in t.args) if (a.variance != Variance.STAR) count(settled(a.type), inBound, to)
            is ParamType -> if (!t.param.reified || inBound) {
                val old = to[t.param] ?: 0
                to[t.param] = old + 1
                if (old == 0) for (b in bounds(t)) count(settled(b), true, to)
            }
            is FlexType -> count(settled(t.lower), inBound, to)
            else -> decline("typeOf of an inferred type")
        }
    }

    private fun bounds(t: ParamType) = t.param.bounds.ifEmpty { listOf(Builtins.anyOrNull) }

    private fun reflection(name: String, desc: String) = g.static("kotlin/jvm/internal/Reflection", name, desc)

    private fun value(t: Type, inBound: Boolean) {
        val given = when (t) {
            is FlexType -> {
                if (t.lower == t.upper) return value(settled(t.lower), inBound)
                value(settled(t.lower), inBound)
                value(settled(t.upper), inBound)
                return reflection("platformType", "($KTYPE$KTYPE)$KTYPE")
            }
            is ClassType -> {
                if (t.symbol.isSuspendFunction) decline("typeOf of a suspend function type")
                g.javaClass(t)
                JAVA_CLASS + several(t.args.size, 3, PROJECTION) { projection(t.args[it], inBound) }
            }
            is ParamType -> {
                if (t.param.reified && !inBound) {
                    val actual = g.env.types(t.param.type)
                    if (actual !== t.param.type) return TypeOf(g).write(if (t.nullable) actual.with(true) else actual)
                    g.marker(6, ParamType(t.param, t.nullable))
                    return g.op(Opcodes.ACONST_NULL)
                }
                val slot = saved[t.param]
                if (slot != null) g.load(PARAMETER, slot) else { parameter(t.param); g.op(Opcodes.DUP); bounds(t.param) }
                CLASSIFIER
            }
            else -> decline("typeOf of an inferred type")
        }
        reflection(if (t.nullable) "nullableTypeOf" else "typeOf", "($given)$KTYPE")
        val id = t.classType?.takeIf { t is ClassType }?.symbol?.id ?: return
        if (id.startsWith("kotlin/collections/Mutable")) reflection("mutableCollectionType", "($KTYPE)$KTYPE")
        else if (id == "kotlin/Nothing") reflection("nothingType", "($KTYPE)$KTYPE")
    }

    private fun projection(a: Arg, inBound: Boolean) {
        val holder = "kotlin/reflect/KTypeProjection"
        if (a.variance == Variance.STAR) return g.mv.visitFieldInsn(Opcodes.GETSTATIC, holder, "star", PROJECTION)
        value(settled(a.type), inBound)
        g.static(holder, when (a.variance) { Variance.IN -> "contravariant"; Variance.OUT -> "covariant"; else -> "invariant" }, "($KTYPE)$PROJECTION")
    }

    /** Pushes values one by one, or as an array from [limit] on. Returns their descriptors. */
    private fun several(n: Int, limit: Int, desc: String, element: (Int) -> Unit): String {
        if (n < limit) { for (i in 0 until n) element(i); return desc.repeat(n) }
        g.int(n)
        g.type(Opcodes.ANEWARRAY, internalName(desc))
        for (i in 0 until n) { g.op(Opcodes.DUP); g.int(i); element(i); g.op(Opcodes.AASTORE) }
        return "[$desc"
    }

    private fun bounds(p: TypeParam) {
        val all = bounds(p.type)
        val given = several(all.size, 2, KTYPE) { value(settled(all[it]), true) }
        reflection("setUpperBounds", "($PARAMETER$given)V")
    }

    private fun parameter(p: TypeParam) {
        when (val owner = p.owner) {
            is ClassSymbol -> {
                g.mv.visitLdcInsn(AsmType.getObjectType(owner.jvmName))
                reflection("getOrCreateKotlinClass", "($JAVA_CLASS)Lkotlin/reflect/KClass;")
            }
            is FunctionSymbol -> {
                if (owner.frame?.isLocalFunction != false) decline("typeOf of the type parameter of a local function")
                val arity = owner.params.size + (if (owner.receiver != null) 1 else 0) + if (owner.owner != null) 1 else 0
                reference("FunctionReferenceImpl", owner, arity, owner.name, owner.binaryName() + raw(owner.desc()))
            }
            is PropertySymbol -> {
                val arity = 1 + if (owner.owner != null) 1 else 0
                reference((if (owner.isVar) "Mutable" else "") + "PropertyReference${arity}Impl", owner, -1, owner.name, g.cls.module.signature(owner))
            }
            else -> decline("typeOf of a type parameter")
        }
        g.mv.visitLdcInsn(p.name)
        g.mv.visitFieldInsn(Opcodes.GETSTATIC, "kotlin/reflect/KVariance", when (p.variance) { Variance.IN -> "IN"; Variance.OUT -> "OUT"; else -> "INVARIANT" }, VARIANCE)
        g.int(if (p.reified) 1 else 0)
        reflection("typeParameter", "($OBJECT" + "Ljava/lang/String;" + VARIANCE + "Z)$PARAMETER")
    }

    private fun reference(parent: String, s: CallableSymbol, arity: Int, name: String, signature: String) {
        g.type(Opcodes.NEW, "kotlin/jvm/internal/$parent")
        g.op(Opcodes.DUP)
        if (arity >= 0) g.int(arity)
        g.mv.visitLdcInsn(AsmType.getObjectType(s.owner?.jvmName ?: s.home))
        g.mv.visitLdcInsn(name)
        g.mv.visitLdcInsn(signature)
        g.int(if (s.owner == null) 1 else 0)
        g.special("kotlin/jvm/internal/$parent", "<init>", "(" + (if (arity >= 0) "I" else "") + JAVA_CLASS + "Ljava/lang/String;Ljava/lang/String;I)V")
    }
}

/** Whether a type names an array of a reified type parameter. K2 forgets the elements of such an array in a call through several functions. */
internal fun hidesElements(type: Type): Boolean = when (val t = settled(type)) {
    is ClassType -> t.args.any { a -> a.variance != Variance.STAR && (t.symbol.id == "kotlin/Array" && mentionsReified(a.type) || hidesElements(a.type)) }
    is FlexType -> hidesElements(t.lower)
    else -> false
}

private fun mentionsReified(type: Type): Boolean = when (val t = settled(type)) {
    is ParamType -> t.param.reified
    is ClassType -> t.args.any { a -> a.variance != Variance.STAR && mentionsReified(a.type) }
    is FlexType -> mentionsReified(t.lower)
    else -> false
}
