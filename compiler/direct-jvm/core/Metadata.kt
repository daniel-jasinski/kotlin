package org.jetbrains.kotlin.direct

import org.jetbrains.kotlin.metadata.ProtoBuf
import org.jetbrains.kotlin.metadata.ProtoBuf.Annotation.Argument.Value
import org.jetbrains.kotlin.metadata.SerializationPluginMetadataExtensions
import org.jetbrains.kotlin.metadata.deserialization.Flags
import org.jetbrains.kotlin.metadata.deserialization.MetadataVersion
import org.jetbrains.kotlin.metadata.jvm.JvmModuleProtoBuf
import org.jetbrains.kotlin.metadata.jvm.JvmProtoBuf
import org.jetbrains.kotlin.metadata.jvm.deserialization.ClassMapperLite
import org.jetbrains.kotlin.metadata.jvm.deserialization.JvmFlags
import org.jetbrains.kotlin.metadata.jvm.deserialization.JvmProtoBufUtil
import org.jetbrains.kotlin.metadata.jvm.deserialization.PackageParts
import org.jetbrains.kotlin.metadata.jvm.deserialization.serializeToByteArray
import org.jetbrains.kotlin.metadata.serialization.Interner
import org.jetbrains.org.objectweb.asm.ClassVisitor

private const val CLASS_KIND = 1
private const val FILE_KIND = 2
private const val SYNTHETIC_KIND = 3
internal const val MULTIFILE_KIND = 4
private const val PART_KIND = 5

private val conversions = setOf("toByte", "toShort", "toInt", "toLong", "toFloat", "toDouble", "toChar", "unaryMinus")

/** Written by the JVM IR back end with a stable ABI. */
internal const val STABLE = 0x30

/** Marks a class that code in other modules can take along with an inline function. */
private const val PUBLIC_ABI = 0x80

/**
 * The Kotlin view of one class file: the declarations as other Kotlin code and
 * reflection see them. Strings are numbered in the order they are first
 * written, so the order here is the order of K2.
 */
internal class MetadataWriter(private val emitter: FileEmitter, private val gen: ClassGen) {
    private val strings = MetadataStrings()
    private val pairs = gen.file.module.pairs
    private val requirements = MessageTable(ProtoBuf.VersionRequirementTable.REQUIREMENT_FIELD_NUMBER)
    private val types = MessageTable(ProtoBuf.TypeTable.TYPE_FIELD_NUMBER)

    /** The type parameters in reach of one declaration. Its own are written by name, the others by number. */
    private inner class Level(val own: List<TypeParam>, val ids: Interner<TypeParam>) {
        fun inner(own: List<TypeParam>) = Level(own, Interner(ids))
    }

    private fun id(name: String) = strings.string(name)

    // ---- types ----

    private fun classId(c: ClassSymbol): Int {
        if (c !is SourceClass || !c.isLocal) return strings.className(c.id.removePrefix("/"))
        var top: SourceClass = c
        while (top.outer != null) top = top.outer as SourceClass
        val rest = c.jvmName.substring(top.jvmName.length)
        return strings.className(top.jvmName + rest.replace('$', '.'), true)
    }

    private fun Level.type(type: Type, upper: Boolean = true, expand: Boolean = true, name: String? = null): Message {
        when (val t = settled(type)) {
            is ClassType -> {
                val written = t.written
                if (!expand && written?.alias != null) return alias(written)
                val result = Message()
                val suspends = (t.symbol as? FunctionClass)?.takeIf { it.suspends && !it.reflective }
                val composes = t.symbol.isComposableFunction
                val plain = suspends?.plain(t) ?: if (composes) ClassType(emitter.module.library.classOrNull("kotlin/Function${t.args.size - 1}")!!, t.args, t.nullable, t.ext, contexts = t.contexts) else t
                if (suspends != null) result[ProtoBuf.Type.FLAGS_FIELD_NUMBER] = Flags.getTypeFlags(true, false)
                result[ProtoBuf.Type.CLASS_NAME_FIELD_NUMBER] = classId(plain.symbol)
                fill(result, plain.symbol, plain.args, expand)
                if (t.nullable) result[ProtoBuf.Type.NULLABLE_FIELD_NUMBER] = true
                noted(result, t.notes)
                if (composes) result[ProtoBuf.Type.ANNOTATION_FIELD_NUMBER] = marker(COMPOSABLE)
                if (name != null) result[ProtoBuf.Type.ANNOTATION_FIELD_NUMBER] = parameterName(name)
                if (t.ext) result[ProtoBuf.Type.ANNOTATION_FIELD_NUMBER] = marker("kotlin/ExtensionFunctionType")
                if (t.contexts > 0) result[ProtoBuf.Type.ANNOTATION_FIELD_NUMBER] = contextual(t.contexts)
                if (expand && written?.alias != null) result[ProtoBuf.Type.ABBREVIATED_TYPE_FIELD_NUMBER] = alias(written)
                return result
            }
            is ParamType -> {
                val result = Message()
                if (t.param in own) result[ProtoBuf.Type.TYPE_PARAMETER_NAME_FIELD_NUMBER] = id(t.param.name) else result[ProtoBuf.Type.TYPE_PARAMETER_FIELD_NUMBER] = ids.intern(t.param)
                if (t.definite) result[ProtoBuf.Type.FLAGS_FIELD_NUMBER] = Flags.getTypeFlags(false, true)
                if (t.nullable) result[ProtoBuf.Type.NULLABLE_FIELD_NUMBER] = true
                noted(result, t.notes)
                if (name != null) result[ProtoBuf.Type.ANNOTATION_FIELD_NUMBER] = parameterName(name)
                return result
            }
            is FlexType -> {
                val lower = type(t.lower)
                if (t.lower == t.upper) return lower
                val bound = type(t.upper)
                lower[ProtoBuf.Type.FLEXIBLE_TYPE_CAPABILITIES_ID_FIELD_NUMBER] = id(JvmProtoBufUtil.PLATFORM_TYPE_ID)
                if (isRaw(t)) for (b in listOf(lower, bound)) b[JvmProtoBuf.IS_RAW_FIELD_NUMBER] = true
                lower[ProtoBuf.Type.FLEXIBLE_UPPER_BOUND_FIELD_NUMBER] = bound
                return lower
            }
            is LitType -> return type(t.default())
            is CapturedType -> if (upper) return type(if (t.nullable) t.upper.with(true) else t.upper) else decline("captured type in a signature")
            is InterType -> decline("intersection type in a signature")
            is VarType -> decline("type is not inferred")
        }
    }

    private fun noted(result: Message, notes: List<TypeAnnotation>) {
        for (n in notes) n.note?.let { if (!it.absent) result[ProtoBuf.Type.ANNOTATION_FIELD_NUMBER] = annotation(it) }
    }

    /** An annotation whose arguments follow. */
    private fun marker(id: String) = Message().also { it[ProtoBuf.Annotation.ID_FIELD_NUMBER] = strings.className(id) }

    private fun Message.argument(name: Int, value: Message) {
        val result = Message()
        result[ProtoBuf.Annotation.Argument.NAME_ID_FIELD_NUMBER] = name
        result[ProtoBuf.Annotation.Argument.VALUE_FIELD_NUMBER] = value
        this[ProtoBuf.Annotation.ARGUMENT_FIELD_NUMBER] = result
    }

    private fun contextual(count: Int): Message = marker(CONTEXTUAL).also { it.argument(id("count"), value(count)) }

    /** An inner class takes its own arguments and leaves the rest to its outer classes. */
    private fun Level.fill(result: Message, c: ClassSymbol, args: List<Arg>, expand: Boolean) {
        val outer = if (c.inner) c.outer else null
        val own = if (outer == null) args.size else args.size - outer.params.size
        for (i in 0 until own) result[ProtoBuf.Type.ARGUMENT_FIELD_NUMBER] = argument(args[i], expand)
        if (outer == null || c is SourceClass && c.isLocal) return
        val around = Message()
        around[ProtoBuf.Type.CLASS_NAME_FIELD_NUMBER] = classId(outer)
        fill(around, outer, args.subList(own, args.size), true)
        result[ProtoBuf.Type.OUTER_TYPE_FIELD_NUMBER] = around
    }

    private fun Level.argument(a: Arg, expand: Boolean): Message {
        val result = Message()
        when (a.variance) {
            Variance.STAR -> { result[ProtoBuf.Type.Argument.PROJECTION_FIELD_NUMBER] = ProtoBuf.Type.Argument.Projection.STAR; return result }
            Variance.IN -> result[ProtoBuf.Type.Argument.PROJECTION_FIELD_NUMBER] = ProtoBuf.Type.Argument.Projection.IN
            Variance.OUT -> result[ProtoBuf.Type.Argument.PROJECTION_FIELD_NUMBER] = ProtoBuf.Type.Argument.Projection.OUT
            Variance.INV -> Unit
        }
        result[ProtoBuf.Type.Argument.TYPE_FIELD_NUMBER] = type(a.type, a.variance != Variance.IN, expand, a.name)
        return result
    }

    private fun Level.alias(w: Written): Message {
        val result = Message()
        result[ProtoBuf.Type.TYPE_ALIAS_NAME_FIELD_NUMBER] = strings.className(w.alias!!.id.removePrefix("/"))
        for (a in w.args) result[ProtoBuf.Type.ARGUMENT_FIELD_NUMBER] = argument(a, true)
        if (w.nullable) result[ProtoBuf.Type.NULLABLE_FIELD_NUMBER] = true
        return result
    }

    private fun parameterName(name: String): Message = marker("kotlin/ParameterName").also { it.argument(id("name"), value(name)) }

    private fun Level.param(p: TypeParam): Message {
        val result = Message()
        result[ProtoBuf.TypeParameter.ID_FIELD_NUMBER] = ids.intern(p)
        result[ProtoBuf.TypeParameter.NAME_FIELD_NUMBER] = id(p.name)
        if (p.reified) result[ProtoBuf.TypeParameter.REIFIED_FIELD_NUMBER] = true
        if (p.variance != Variance.INV) result[ProtoBuf.TypeParameter.VARIANCE_FIELD_NUMBER] = if (p.variance == Variance.IN) ProtoBuf.TypeParameter.Variance.IN else ProtoBuf.TypeParameter.Variance.OUT
        if (p.bounded) for (b in p.bounds) result[ProtoBuf.TypeParameter.UPPER_BOUND_FIELD_NUMBER] = type(b)
        return result
    }

    // ---- flags ----

    private fun visibility(v: Visibility): ProtoBuf.Visibility = when (v) {
        Visibility.PRIVATE -> ProtoBuf.Visibility.PRIVATE
        Visibility.PROTECTED -> ProtoBuf.Visibility.PROTECTED
        Visibility.INTERNAL -> ProtoBuf.Visibility.INTERNAL
        Visibility.LOCAL -> ProtoBuf.Visibility.LOCAL
        else -> ProtoBuf.Visibility.PUBLIC
    }

    private fun modality(m: Modality): ProtoBuf.Modality = when (m) {
        Modality.FINAL -> ProtoBuf.Modality.FINAL
        Modality.OPEN -> ProtoBuf.Modality.OPEN
        Modality.ABSTRACT -> ProtoBuf.Modality.ABSTRACT
        Modality.SEALED -> ProtoBuf.Modality.SEALED
    }

    /** An override answers to the declaration it overrides first. */
    private fun status(s: CallableSymbol): ProtoBuf.ReturnValueStatus {
        s.returnStatus?.let { return it }
        if (s is FunctionSymbol && s.notes.any { it.id == "kotlin/IgnorableReturnValue" || it.id == "com/google/errorprone/annotations/CanIgnoreReturnValue" }) return ProtoBuf.ReturnValueStatus.EXPLICITLY_IGNORABLE
        val c = s.owner
        if (c == null || !s.isOverride && s.origin != Origin.JAVA) return if (s.origin == Origin.SOURCE && emitter.module.options.mustUse) ProtoBuf.ReturnValueStatus.MUST_USE else ProtoBuf.ReturnValueStatus.UNSPECIFIED
        for (parent in c.supertypes) {
            val above = if (s is FunctionSymbol) parent.symbol.allFunctions(s.name).firstOrNull { overrides(s, Subst.NONE, it.symbol, substOf(substOf(parent)(it.owner) as ClassType)) }
            else parent.symbol.allProperties(s.name).firstOrNull { overridesProperty(s as PropertySymbol, Subst.NONE, it.symbol, substOf(substOf(parent)(it.owner) as ClassType)) }
            if (above != null) return status(above.symbol)
        }
        return ProtoBuf.ReturnValueStatus.UNSPECIFIED
    }

    /** Whether other modules are told that the value is a constant. The arithmetic on literals does not count. */
    private fun known(e: Expr): Boolean = when (e) {
        is Const -> e.value != null
        is Concat -> e.parts.all { known(it) }
        is GetProp -> e.prop.isConst
        is Call -> e.fn.origin == Origin.BUILTIN && e.args.isEmpty() && e.fn.name in conversions && e.dispatch?.let { known(it) } == true
        else -> false
    }

    // ---- members ----

    private fun method(name: String?, desc: String?): Message {
        val result = Message()
        if (name != null) result[JvmProtoBuf.JvmMethodSignature.NAME_FIELD_NUMBER] = id(name)
        if (desc != null) result[JvmProtoBuf.JvmMethodSignature.DESC_FIELD_NUMBER] = id(raw(desc))
        return result
    }

    /** The descriptor a reader derives from the Kotlin type alone. */
    private fun plainDesc(type: Type): String? {
        val t = settled(type).classType ?: return null
        return Parentheses.hide(ClassMapperLite.mapClass(if (t.symbol is SourceClass && t.symbol.isLocal) return null else (pairs?.named(t, gen.file) ?: t.symbol.id).removePrefix("/")))
    }

    private fun Level.context(p: Param): Message = valueParam(p, name = if (p.name == "_") "<unused var>" else p.name)

    private fun Level.valueParam(p: Param, default: Boolean = p.default, name: String = p.name): Message {
        val result = Message()
        val flags = Flags.getValueParameterFlags(p.notes.isNotEmpty(), default, p.crossinline, p.noinline)
        if (flags != ProtoBuf.ValueParameter.getDefaultInstance().flags) result[ProtoBuf.ValueParameter.FLAGS_FIELD_NUMBER] = flags
        result[ProtoBuf.ValueParameter.NAME_FIELD_NUMBER] = id(name)
        result[ProtoBuf.ValueParameter.TYPE_FIELD_NUMBER] = type(p.type)
        p.vararg?.let { result[ProtoBuf.ValueParameter.VARARG_ELEMENT_TYPE_FIELD_NUMBER] = type(it) }
        p.constant?.let { result[ProtoBuf.ValueParameter.ANNOTATION_PARAMETER_DEFAULT_VALUE_FIELD_NUMBER] = value(it) }
        for (n in p.notes) if (!n.absent) result[ProtoBuf.ValueParameter.ANNOTATION_FIELD_NUMBER] = annotation(n)
        return result
    }

    /** A function parameter of an inline function can only be checked for null by compilers that know to skip the check. */
    private fun checksFunctions(f: FunctionSymbol): Boolean =
        f.isInline && !f.isSuspend && f.visibility != Visibility.PRIVATE && (f.params.any { isFunction(it.type) } || f.receiver?.let { isFunction(it) } == true)

    private fun isFunction(t: Type) = settled(t).classType?.symbol is FunctionClass

    private fun Level.function(f: FunctionSymbol, name: String, desc: String): Message {
        val result = Message()
        val local = inner(f.typeParams)
        val kind = if (f in gen.fromDelegates) ProtoBuf.MemberKind.DELEGATION else if (f.intrinsic != null && !f.intrinsic!!.startsWith("serial:") && !f.intrinsic!!.startsWith("poko:")) ProtoBuf.MemberKind.SYNTHESIZED else ProtoBuf.MemberKind.DECLARATION
        val status = if (f.intrinsic != null && f.modality == Modality.OPEN && f.returnStatus == null) ProtoBuf.ReturnValueStatus.MUST_USE else status(f)
        val flags = Flags.getFunctionFlags(
            notes(f).isNotEmpty(), visibility(f.visibility), modality(f.modality), kind, f.isOperator, f.isInfix, f.isInline, f.isTailrec,
            f.isExternal, f.isSuspend, false, true, false, status,
        )
        if (flags != ProtoBuf.Function.getDefaultInstance().flags) result[ProtoBuf.Function.FLAGS_FIELD_NUMBER] = flags
        result[ProtoBuf.Function.NAME_FIELD_NUMBER] = id(f.name)
        result[ProtoBuf.Function.RETURN_TYPE_FIELD_NUMBER] = local.type(f.result)
        for (p in f.typeParams) result[ProtoBuf.Function.TYPE_PARAMETER_FIELD_NUMBER] = local.param(p)
        for (p in f.params.take(f.contexts)) { result[ProtoBuf.Function.CONTEXT_RECEIVER_TYPE_FIELD_NUMBER] = local.type(p.type); result[ProtoBuf.Function.CONTEXT_PARAMETER_FIELD_NUMBER] = local.context(p) }
        f.receiver?.let { result[ProtoBuf.Function.RECEIVER_TYPE_FIELD_NUMBER] = local.type(it, upper = false) }
        for (p in f.params.drop(f.contexts)) result[ProtoBuf.Function.VALUE_PARAMETER_FIELD_NUMBER] = local.valueParam(p, p.default && kind != ProtoBuf.MemberKind.DELEGATION)
        f.contract?.let { result[ProtoBuf.Function.CONTRACT_FIELD_NUMBER] = local.contract(it, f.contexts, f.params.size - f.contexts) }
        val plain = buildString {
            append('(')
            for (t in placed(0, f.receiver, f.params.drop(f.contexts).map { it.type })) append(plainDesc(t) ?: "?")
            append(')').append(plainDesc(f.result) ?: "?")
        }
        // K2 loses the name of a native method that a static one stands in for.
        val nameless = f.isExternal && f.traits?.static == true && (f.owner as? SourceClass)?.companionObject == true
        // It does not know them for the generated ones of a value class in common code either.
        val unnamed = f.node < 0 && f.owner?.value == true && f.intrinsic != null && gen.file.let { it.fragment !== it.module.fragment }
        if (!nameless && !unnamed && (name != f.name || plain != raw(desc))) result[JvmProtoBuf.METHOD_SIGNATURE_FIELD_NUMBER] = method(name.takeIf { it != f.name }, desc.takeIf { raw(it) != plain })
        if (emitter.module.options.checksParameters && checksFunctions(f)) result[ProtoBuf.Function.VERSION_REQUIREMENT_FIELD_NUMBER] = requirements.compiler(1, 3, 50)
        for (n in notes(f)) if (!n.absent) result[ProtoBuf.Function.ANNOTATION_FIELD_NUMBER] = annotation(n)
        // The Compose plugin reads from this that a class next to the one of an open function gives the defaults.
        if (f.defaultsApart && f.modality == Modality.OPEN) result[ProtoBuf.Function.COMPILER_PLUGIN_DATA_FIELD_NUMBER] = Message().also {
            it[ProtoBuf.CompilerPluginData.PLUGIN_ID_FIELD_NUMBER] = id("androidx.compose.compiler.plugins.kotlin")
            it[ProtoBuf.CompilerPluginData.DATA_FIELD_NUMBER] = Message().also { data -> data.add(2); data.add(5) }
        }
        return result
    }

    private fun mentioned(t: Type): List<TypeParam> = when (t) {
        is ParamType -> listOf(t.param)
        is ClassType -> t.args.filter { it.variance != Variance.STAR }.flatMap { mentioned(settled(it.type)) }
        is FlexType -> mentioned(t.lower)
        else -> emptyList()
    }

    /** A function has [contexts] context parameters, which K2 counts after its other [values]. */
    private fun Level.contract(c: Contract, contexts: Int, values: Int): Message {
        fun param(i: Int) = Message().also { it[ProtoBuf.Expression.VALUE_PARAMETER_REFERENCE_FIELD_NUMBER] = if (i == 0) 0 else if (i <= contexts) values + i else i - contexts }
        fun flags(e: Message): Int = e.number(ProtoBuf.Expression.FLAGS_FIELD_NUMBER) ?: 0
        fun flags(e: Message, flags: Int) { if (flags(e) != flags) e.replace(ProtoBuf.Expression.FLAGS_FIELD_NUMBER, flags) }
        fun condition(x: Condition): Message = when (x) {
            is IsTrue -> param(x.param)
            is IsNull -> param(x.param).also { flags(it, Flags.getContractExpressionFlags(x.negated, true)) }
            is IsType -> param(x.param).also {
                it[ProtoBuf.Expression.IS_INSTANCE_TYPE_ID_FIELD_NUMBER] = types[type(x.type)]
                flags(it, Flags.getContractExpressionFlags(x.negated, false))
            }
            is Opposite -> condition(x.condition).also { flags(it, Flags.IS_NEGATED.invert(flags(it))) }
            is Combined -> {
                val left = condition(x.left)
                // An operand that is a chain of the other operator cannot start this one.
                val chain = if ((if (x.and) ProtoBuf.Expression.OR_ARGUMENT_FIELD_NUMBER else ProtoBuf.Expression.AND_ARGUMENT_FIELD_NUMBER) !in left) left
                else Message().also { it[if (x.and) ProtoBuf.Expression.AND_ARGUMENT_FIELD_NUMBER else ProtoBuf.Expression.OR_ARGUMENT_FIELD_NUMBER] = left }
                chain[if (x.and) ProtoBuf.Expression.AND_ARGUMENT_FIELD_NUMBER else ProtoBuf.Expression.OR_ARGUMENT_FIELD_NUMBER] = condition(x.right)
                chain
            }
        }
        val result = Message()
        for (effect in c.effects) {
            val e = Message()
            when (effect) {
                is CallsInPlace -> {
                    e[ProtoBuf.Effect.EFFECT_TYPE_FIELD_NUMBER] = ProtoBuf.Effect.EffectType.CALLS
                    e[ProtoBuf.Effect.EFFECT_CONSTRUCTOR_ARGUMENT_FIELD_NUMBER] = param(effect.param)
                    effect.kind?.let { e[ProtoBuf.Effect.KIND_FIELD_NUMBER] = it }
                }
                is HoldsIn -> {
                    e[ProtoBuf.Effect.CONDITION_KIND_FIELD_NUMBER] = ProtoBuf.Effect.EffectConditionKind.HOLDSIN_CONDITION
                    e[ProtoBuf.Effect.CONCLUSION_OF_CONDITIONAL_EFFECT_FIELD_NUMBER] = condition(effect.condition)
                    e[ProtoBuf.Effect.EFFECT_CONSTRUCTOR_ARGUMENT_FIELD_NUMBER] = param(effect.param)
                }
                is Returns -> {
                    e[ProtoBuf.Effect.CONCLUSION_OF_CONDITIONAL_EFFECT_FIELD_NUMBER] = condition(effect.condition)
                    e[ProtoBuf.Effect.EFFECT_TYPE_FIELD_NUMBER] = if (effect.value == Returned.NOT_NULL) ProtoBuf.Effect.EffectType.RETURNS_NOT_NULL else ProtoBuf.Effect.EffectType.RETURNS_CONSTANT
                    val value = when (effect.value) {
                        Returned.TRUE -> ProtoBuf.Expression.ConstantValue.TRUE
                        Returned.FALSE -> ProtoBuf.Expression.ConstantValue.FALSE
                        Returned.NULL -> ProtoBuf.Expression.ConstantValue.NULL
                        else -> null
                    }
                    if (value != null) e[ProtoBuf.Effect.EFFECT_CONSTRUCTOR_ARGUMENT_FIELD_NUMBER] = Message().also { it[ProtoBuf.Expression.CONSTANT_VALUE_FIELD_NUMBER] = value }
                }
            }
            result[ProtoBuf.Contract.EFFECT_FIELD_NUMBER] = e
        }
        return result
    }

    private fun Level.constructor(f: FunctionSymbol, desc: String): Message {
        val result = Message()
        val flags = Flags.getConstructorFlags(f.notes.isNotEmpty(), visibility(f.visibility), !f.primary, true, status(f))
        if (flags != ProtoBuf.Constructor.getDefaultInstance().flags) result[ProtoBuf.Constructor.FLAGS_FIELD_NUMBER] = flags
        val local = inner(emptyList())
        for (p in f.params) result[ProtoBuf.Constructor.VALUE_PARAMETER_FIELD_NUMBER] = local.valueParam(p)
        if (f.owner!!.kind != ClassKind.ANNOTATION) result[JvmProtoBuf.CONSTRUCTOR_SIGNATURE_FIELD_NUMBER] = if (f.owner!!.value) method("constructor-impl", desc) else method("<init>", if (f.isHiddenConstructor && f.owner!!.modality != Modality.SEALED) desc.substringBefore(')') + "Lkotlin/jvm/internal/DefaultConstructorMarker;)V" else desc)
        for (n in f.notes) if (!n.absent) result[ProtoBuf.Constructor.ANNOTATION_FIELD_NUMBER] = annotation(n)
        return result
    }

    private fun Level.property(p: PropertySymbol): Message {
        val result = Message()
        // Nothing around a delegated variable declares the type parameters for it.
        val params = p.typeParams + if (p in gen.localDelegates) mentioned(settled(p.type)).distinct() else emptyList()
        val local = inner(params)
        val notes = notes(p)
        val localDelegate = p in gen.localDelegates
        val shown = visibility(if (localDelegate) Visibility.LOCAL else p.visibility)
        val modality = modality(p.modality)
        fun accessor(custom: Boolean, v: Visibility, own: List<Note>, inline: Boolean) = Flags.getAccessorFlags(own.isNotEmpty(), visibility(v), modality, custom || v != p.visibility, false, inline)
        val held = p.fieldNotes + (if (p.explicitField) emptyList() else p.delegateField?.fieldNotes.orEmpty())
        val annotated = notes.isNotEmpty() || p.jvmField || held.isNotEmpty()
        val plain = Flags.getAccessorFlags(annotated, shown, modality, false, false, false)
        val isLocal = p.visibility == Visibility.LOCAL
        val getter = if (localDelegate) plain else accessor(!isLocal && (p.customGetter || p.delegated), p.visibility, p.getterNotes, p.isInline)
        if (getter != plain) result[ProtoBuf.Property.GETTER_FLAGS_FIELD_NUMBER] = getter
        p.contract?.let { result[ProtoBuf.Property.GETTERCONTRACT_FIELD_NUMBER] = local.contract(it, p.contexts, 0) }
        if (p.isVar) {
            val setter = if (localDelegate) plain else accessor(!isLocal && (p.customSetter != null || p.delegated || p.setterParamNotes.isNotEmpty()), p.setterVisibility, p.setterNotes, p.setterInline)
            if (setter != plain) result[ProtoBuf.Property.SETTER_FLAGS_FIELD_NUMBER] = setter
            if (Flags.IS_NOT_DEFAULT.get(setter)) {
                val name = p.customSetter ?: if (p.delegated) "<set-?>" else "value"
                result[ProtoBuf.Property.SETTER_VALUE_PARAMETER_FIELD_NUMBER] = local.inner(emptyList()).valueParam(Param(name, p.type).also { it.notes = p.setterParamNotes })
            }
        }
        val constant = p.isConst || !p.isVar && (isPrimitive(descOf(p.type)) || p.type == Builtins.string || p.type.classType.let { it != null && !it.nullable && it.symbol.id in unsignedIntegers }) && p.initial?.let { known(it) } == true
        val flags = Flags.getPropertyFlags(
            annotated, shown, modality, if (p in gen.fromDelegates) ProtoBuf.MemberKind.DELEGATION else ProtoBuf.MemberKind.DECLARATION, p.isVar, true, p.isVar, constant, p.isConst, p.isLateinit,
            p.isExternal, p.delegated || localDelegate, false, false, status(p),
        )
        if (flags != ProtoBuf.Property.getDefaultInstance().flags) result[ProtoBuf.Property.FLAGS_FIELD_NUMBER] = flags
        result[ProtoBuf.Property.NAME_FIELD_NUMBER] = id(p.name)
        result[ProtoBuf.Property.RETURN_TYPE_FIELD_NUMBER] = local.type(p.type)
        for (t in params) result[ProtoBuf.Property.TYPE_PARAMETER_FIELD_NUMBER] = local.param(t)
        // The table of strings has them in the order in which K2 comes to them.
        for (c in p.contextParams) { result[ProtoBuf.Property.CONTEXT_RECEIVER_TYPE_FIELD_NUMBER] = local.type(c.type); result[ProtoBuf.Property.CONTEXT_PARAMETER_FIELD_NUMBER] = local.context(c) }
        p.receiver?.let { result[ProtoBuf.Property.RECEIVER_TYPE_FIELD_NUMBER] = local.type(it, upper = false) }
        if (!isLocal) signature(p)?.let { result[JvmProtoBuf.PROPERTY_SIGNATURE_FIELD_NUMBER] = it }
        if (p.jvmField && (p.owner as? SourceClass)?.let { it.companionObject && it.outer!!.isInterface } == true) result[JvmProtoBuf.FLAGS_FIELD_NUMBER] = JvmFlags.getPropertyFlags(true)
        for (n in p.getterNotes) if (!n.absent) result[ProtoBuf.Property.GETTER_ANNOTATION_FIELD_NUMBER] = annotation(n)
        for (n in p.setterNotes) if (!n.absent) result[ProtoBuf.Property.SETTER_ANNOTATION_FIELD_NUMBER] = annotation(n)
        for (n in notes) if (!n.absent) result[ProtoBuf.Property.ANNOTATION_FIELD_NUMBER] = annotation(n)
        if (p.jvmField) result[ProtoBuf.Property.BACKING_FIELD_ANNOTATION_FIELD_NUMBER] = annotation(jvmField)
        for (n in p.fieldNotes) if (!n.absent) result[ProtoBuf.Property.BACKING_FIELD_ANNOTATION_FIELD_NUMBER] = annotation(n)
        for (n in p.delegateField?.fieldNotes.orEmpty()) if (!n.absent) result[ProtoBuf.Property.DELEGATE_FIELD_ANNOTATION_FIELD_NUMBER] = annotation(n)
        return result
    }

    private fun signature(p: PropertySymbol): Message? {
        val result = Message()
        val field = p.delegateField ?: p.takeIf { it.hasField }
        if (p.annotated && (p.notes.isEmpty() || p.notes.any { !it.absent })) result[JvmProtoBuf.JvmPropertySignature.SYNTHETIC_METHOD_FIELD_NUMBER] = method(annotationsName(p), annotationsDesc(p))
        p.getter?.let { result[JvmProtoBuf.JvmPropertySignature.GETTER_FIELD_NUMBER] = method(it.name, getterDesc(p)) }
        p.setter?.let { if (p.isVar) result[JvmProtoBuf.JvmPropertySignature.SETTER_FIELD_NUMBER] = method(it.name, setterDesc(p)) }
        // The table of strings lists the field last.
        if (field != null) {
            val f = Message()
            val desc = raw(fieldDesc(field))
            if (field.fieldName != p.name) f[JvmProtoBuf.JvmFieldSignature.NAME_FIELD_NUMBER] = id(field.fieldName!!)
            if (desc != plainDesc(p.type)) f[JvmProtoBuf.JvmFieldSignature.DESC_FIELD_NUMBER] = id(desc)
            result[JvmProtoBuf.JvmPropertySignature.FIELD_FIELD_NUMBER] = f
        }
        return result.takeIf { !it.isEmpty }
    }

    // ---- annotations ----

    private fun notes(s: CallableSymbol): List<Note> = s.notes

    private fun annotation(n: Note): Message {
        val result = marker(n.id.removePrefix("/"))
        for ((name, v) in n.args) result.argument(id(name), value(v))
        return result
    }

    private fun value(v: Any): Message {
        val result = Message()
        when (v) {
            is String -> { result[Value.TYPE_FIELD_NUMBER] = Value.Type.STRING; result[Value.STRING_VALUE_FIELD_NUMBER] = id(v) }
            is Note -> { result[Value.TYPE_FIELD_NUMBER] = Value.Type.ANNOTATION; result[Value.ANNOTATION_FIELD_NUMBER] = annotation(v) }
            is List<*> -> { result[Value.TYPE_FIELD_NUMBER] = Value.Type.ARRAY; for (e in v) result[Value.ARRAY_ELEMENT_FIELD_NUMBER] = value(e!!) }
            is EntryValue -> { result[Value.TYPE_FIELD_NUMBER] = Value.Type.ENUM; result[Value.CLASS_ID_FIELD_NUMBER] = classId(v.enum); result[Value.ENUM_VALUE_ID_FIELD_NUMBER] = id(v.name) }
            is ClassValue -> {
                result[Value.TYPE_FIELD_NUMBER] = Value.Type.CLASS
                val levels = generateSequence(v.type) { t -> if (t.symbol.id == "kotlin/Array") t.args[0].type as ClassType else null }.toList()
                result[Value.CLASS_ID_FIELD_NUMBER] = classId(levels.last().symbol)
                if (levels.size > 1) result[Value.ARRAY_DIMENSION_COUNT_FIELD_NUMBER] = levels.size - 1
            }
            is UnsignedValue -> return value(v.number).also { it[Value.FLAGS_FIELD_NUMBER] = Flags.IS_UNSIGNED.toFlags(true) }
            is Float -> { result[Value.TYPE_FIELD_NUMBER] = Value.Type.FLOAT; result.float(Value.FLOAT_VALUE_FIELD_NUMBER, v) }
            is Double -> { result[Value.TYPE_FIELD_NUMBER] = Value.Type.DOUBLE; result.double(Value.DOUBLE_VALUE_FIELD_NUMBER, v) }
            is Boolean -> { result[Value.TYPE_FIELD_NUMBER] = Value.Type.BOOLEAN; result.signed(Value.INT_VALUE_FIELD_NUMBER, if (v) 1L else 0L) }
            is Char -> { result[Value.TYPE_FIELD_NUMBER] = Value.Type.CHAR; result.signed(Value.INT_VALUE_FIELD_NUMBER, v.code.toLong()) }
            is Byte -> { result[Value.TYPE_FIELD_NUMBER] = Value.Type.BYTE; result.signed(Value.INT_VALUE_FIELD_NUMBER, v.toLong()) }
            is Short -> { result[Value.TYPE_FIELD_NUMBER] = Value.Type.SHORT; result.signed(Value.INT_VALUE_FIELD_NUMBER, v.toLong()) }
            is Int -> { result[Value.TYPE_FIELD_NUMBER] = Value.Type.INT; result.signed(Value.INT_VALUE_FIELD_NUMBER, v.toLong()) }
            is Long -> { result[Value.TYPE_FIELD_NUMBER] = Value.Type.LONG; result.signed(Value.INT_VALUE_FIELD_NUMBER, v) }
            else -> decline("annotation value")
        }
        return result
    }

    // ---- containers ----

    private fun level(c: SourceClass): Level {
        val around = c.outer?.takeIf { !c.isLocal }?.let { level(it as SourceClass).ids }
        val ids = Interner(around)
        for (p in c.declaredParams) ids.intern(p)
        return Level(c.declaredParams, ids)
    }

    private fun classProto(c: SourceClass): Message {
        val result = Message()
        val level = level(c)
        val kind = when (c.kind) {
            ClassKind.CLASS -> ProtoBuf.Class.Kind.CLASS
            ClassKind.INTERFACE -> ProtoBuf.Class.Kind.INTERFACE
            ClassKind.ENUM -> ProtoBuf.Class.Kind.ENUM_CLASS
            ClassKind.ENUM_ENTRY -> ProtoBuf.Class.Kind.ENUM_ENTRY
            ClassKind.ANNOTATION -> ProtoBuf.Class.Kind.ANNOTATION_CLASS
            ClassKind.OBJECT -> if (c.companionObject) ProtoBuf.Class.Kind.COMPANION_OBJECT else ProtoBuf.Class.Kind.OBJECT
        }
        val nameless = c.anonymous || c.kind == ClassKind.ENUM_ENTRY
        // Entries with a body leave their enum final here, although its class is not.
        val closed = nameless || c.kind == ClassKind.ENUM
        val hidden = nameless || generateSequence(c.outer) { it.outer }.any { it.kind == ClassKind.ENUM_ENTRY }
        val flags = Flags.getClassFlags(
            c.value || c.notes.isNotEmpty(), visibility(if (hidden) Visibility.LOCAL else c.visibility), modality(if (closed) Modality.FINAL else c.modality), kind,
            c.inner, c.data, false, false, c.value, c.declaredFun, c.kind == ClassKind.ENUM,
        )
        if (flags != ProtoBuf.Class.getDefaultInstance().flags) result[ProtoBuf.Class.FLAGS_FIELD_NUMBER] = flags
        result[ProtoBuf.Class.FQ_NAME_FIELD_NUMBER] = classId(c)
        for (p in c.declaredParams) result[ProtoBuf.Class.TYPE_PARAMETER_FIELD_NUMBER] = level.param(p)
        val supertypes = if (c.kind == ClassKind.ENUM) c.supertypes.sortedBy { it.symbol.id == "kotlin/Enum" } else c.supertypes
        for (t in supertypes) if (!c.implicitAny || t !== c.supertypes[0] || c.supertypes.size == 1) result[ProtoBuf.Class.SUPERTYPE_FIELD_NUMBER] = level.type(t)
        if (!nameless) for (f in c.constructors) result[ProtoBuf.Class.CONSTRUCTOR_FIELD_NUMBER] = level.constructor(f, emitter.constructorDesc(f))
        val serial = emitter.serial(c)
        for ((f, name, desc) in serial?.hidden().orEmpty()) if (f.isConstructor) result[ProtoBuf.Class.CONSTRUCTOR_FIELD_NUMBER] = level.constructor(f, desc) else result[ProtoBuf.Class.FUNCTION_FIELD_NUMBER] = level.function(f, name, desc)
        val members = ArrayList<CallableSymbol>(c.allDeclaredFunctions.size + c.allDeclaredProperties.size + c.entries.size)
        for (f in c.allDeclaredFunctions) if (f.node >= 0) members.add(f)
        members.addAll(c.allDeclaredProperties)
        members.addAll(c.entries)
        members.sortBy { it.node }
        // The compiler's own members follow, and among them those of `Any` by name.
        val (override, added) = c.allDeclaredFunctions.filter { it.node < 0 }.partition { it.modality == Modality.OPEN }
        members.addAll(added)
        members.addAll((override + gen.fromDelegates.filterIsInstance<FunctionSymbol>()).sortedBy { it.name })
        members.addAll(gen.fromDelegates.filterIsInstance<PropertySymbol>().sortedBy { it.name })
        for (m in members) when (m) {
            is FunctionSymbol -> result[ProtoBuf.Class.FUNCTION_FIELD_NUMBER] = level.function(m, m.binaryName(), m.desc())
            is PropertySymbol -> if (m.enumEntry != null) result[ProtoBuf.Class.ENUM_ENTRY_FIELD_NUMBER] = Message().also { e ->
                e[ProtoBuf.EnumEntry.NAME_FIELD_NUMBER] = id(m.name)
                for (n in m.notes) if (!n.absent) e[ProtoBuf.EnumEntry.ANNOTATION_FIELD_NUMBER] = annotation(n)
            } else result[ProtoBuf.Class.PROPERTY_FIELD_NUMBER] = level.property(m)
        }
        val nested = Message()
        if (serial != null && serial.isWritten) nested.add(id(GENERATED))
        for (n in c.nestedList) nested.add(id(n.name))
        if (!nested.isEmpty) result[ProtoBuf.Class.NESTED_CLASS_NAME_FIELD_NUMBER] = nested
        for (a in c.aliases.values) result[ProtoBuf.Class.TYPE_ALIAS_FIELD_NUMBER] = level.aliasProto(a)
        if (c.modality == Modality.SEALED && !c.sealedInheritors.isNullOrEmpty()) result[ProtoBuf.Class.SEALED_SUBCLASS_FQ_NAME_FIELD_NUMBER] = Message().also { for (s in c.sealedInheritors!!) it.add(classId(s)) }
        c.companion?.let { result[ProtoBuf.Class.COMPANION_OBJECT_NAME_FIELD_NUMBER] = id(it.name) }
        if (emitter.module.name != JvmProtoBufUtil.DEFAULT_MODULE_NAME) result[JvmProtoBuf.CLASS_MODULE_NAME_FIELD_NUMBER] = id(emitter.module.name)
        for (p in gen.localDelegates) result[JvmProtoBuf.CLASS_LOCAL_VARIABLE_FIELD_NUMBER] = level.property(p)
        if (c.value) {
            result[ProtoBuf.Class.INLINE_CLASS_UNDERLYING_PROPERTY_NAME_FIELD_NUMBER] = id(c.underlyingName!!)
            if (c.properties(c.underlyingName!!).first { it.param != null }.visibility.let { it != Visibility.PUBLIC }) result[ProtoBuf.Class.INLINE_CLASS_UNDERLYING_TYPE_FIELD_NUMBER] = level.type(c.underlying!!)
            result[ProtoBuf.Class.ANNOTATION_FIELD_NUMBER] = annotation(jvmInline)
        }
        for (n in c.notes) if (!n.absent) result[ProtoBuf.Class.ANNOTATION_FIELD_NUMBER] = annotation(n)
        for (name in serial?.order.orEmpty()) result[SerializationPluginMetadataExtensions.PROPERTIES_NAMES_IN_PROGRAM_ORDER_FIELD_NUMBER] = id(name)
        if (c.kind == ClassKind.INTERFACE) {
            // Older compilers would look for the bodies in another class.
            if (!emitter.module.options.compatible) result[ProtoBuf.Class.VERSION_REQUIREMENT_FIELD_NUMBER] = requirements.compiler(1, 4, 0)
            result[JvmProtoBuf.JVM_CLASS_FLAGS_FIELD_NUMBER] = JvmFlags.getClassFlags(true, emitter.module.compatible(c))
        }
        types.message()?.let { result[ProtoBuf.Class.TYPE_TABLE_FIELD_NUMBER] = it }
        requirements.message()?.let { result[ProtoBuf.Class.VERSION_REQUIREMENT_TABLE_FIELD_NUMBER] = it }
        return result
    }

    /** The class that serializes [c]. */
    private fun serializerProto(c: SourceClass, serial: SerialEmitter): Message {
        val result = Message()
        val kind = if (c.params.isEmpty()) ProtoBuf.Class.Kind.OBJECT else ProtoBuf.Class.Kind.CLASS
        result[ProtoBuf.Class.FLAGS_FIELD_NUMBER] = Flags.getClassFlags(true, ProtoBuf.Visibility.PUBLIC, ProtoBuf.Modality.FINAL, kind, false, false, false, false, false, false, false)
        result[ProtoBuf.Class.FQ_NAME_FIELD_NUMBER] = strings.className(c.id.removePrefix("/") + "." + GENERATED)
        val ids = Interner(level(c).ids)
        for (p in serial.params) ids.intern(p)
        val level = Level(serial.params, ids)
        for (p in serial.params) result[ProtoBuf.Class.TYPE_PARAMETER_FIELD_NUMBER] = level.param(p)
        result[ProtoBuf.Class.SUPERTYPE_FIELD_NUMBER] = level.type(serial.interfaceType)
        for ((f, name, desc) in serial.constructors()) {
            val constructor = Message()
            constructor[ProtoBuf.Constructor.FLAGS_FIELD_NUMBER] = Flags.getConstructorFlags(false, visibility(f.visibility), !f.primary, true, ProtoBuf.ReturnValueStatus.UNSPECIFIED)
            for (p in f.params) constructor[ProtoBuf.Constructor.VALUE_PARAMETER_FIELD_NUMBER] = level.valueParam(p)
            constructor[JvmProtoBuf.CONSTRUCTOR_SIGNATURE_FIELD_NUMBER] = method(name, desc)
            result[ProtoBuf.Class.CONSTRUCTOR_FIELD_NUMBER] = constructor
        }
        for ((f, name, desc) in serial.functions()) result[ProtoBuf.Class.FUNCTION_FIELD_NUMBER] = level.function(f, name, desc)
        result[ProtoBuf.Class.PROPERTY_FIELD_NUMBER] = level.property(serial.descriptor)
        if (emitter.module.name != JvmProtoBufUtil.DEFAULT_MODULE_NAME) result[JvmProtoBuf.CLASS_MODULE_NAME_FIELD_NUMBER] = id(emitter.module.name)
        result[ProtoBuf.Class.ANNOTATION_FIELD_NUMBER] = annotation(Note("kotlin/Deprecated", true, listOf("message" to HIDDEN_CLASS, "level" to EntryValue(emitter.module.library.classOrNull("kotlin/DeprecationLevel")!!, "HIDDEN"))))
        serial.mark?.let { result[ProtoBuf.Class.ANNOTATION_FIELD_NUMBER] = annotation(it.note!!) }
        types.message()?.let { result[ProtoBuf.Class.TYPE_TABLE_FIELD_NUMBER] = it }
        return result
    }

    private fun fileProto(file: SourceFile): Message {
        val result = Message()
        val level = Level(emptyList(), Interner())
        val members: List<Pair<Int, Any>> = file.functions.map { it.node to it } + file.properties.map { it.node to it } + file.aliases.map { it.node to it }
        for ((_, m) in members.sortedBy { it.first }) when (m) {
            is FunctionSymbol -> result[ProtoBuf.Package.FUNCTION_FIELD_NUMBER] = level.function(m, m.binaryName(), m.desc())
            is PropertySymbol -> result[ProtoBuf.Package.PROPERTY_FIELD_NUMBER] = level.property(m)
            is AliasSymbol -> result[ProtoBuf.Package.TYPE_ALIAS_FIELD_NUMBER] = level.aliasProto(m)
        }
        if (emitter.module.name != JvmProtoBufUtil.DEFAULT_MODULE_NAME) result[JvmProtoBuf.PACKAGE_MODULE_NAME_FIELD_NUMBER] = id(emitter.module.name)
        for (p in gen.localDelegates) result[JvmProtoBuf.PACKAGE_LOCAL_VARIABLE_FIELD_NUMBER] = level.property(p)
        types.message()?.let { result[ProtoBuf.Package.TYPE_TABLE_FIELD_NUMBER] = it }
        requirements.message()?.let { result[ProtoBuf.Package.VERSION_REQUIREMENT_TABLE_FIELD_NUMBER] = it }
        return result
    }

    private fun Level.aliasProto(a: AliasSymbol): Message {
        val result = Message()
        val local = inner(a.params)
        val flags = Flags.getTypeAliasFlags(a.notes.isNotEmpty(), visibility(a.visibility))
        if (flags != ProtoBuf.TypeAlias.getDefaultInstance().flags) result[ProtoBuf.TypeAlias.FLAGS_FIELD_NUMBER] = flags
        result[ProtoBuf.TypeAlias.NAME_FIELD_NUMBER] = id(a.id.substringAfterLast('/').substringAfterLast('.'))
        for (p in a.params) result[ProtoBuf.TypeAlias.TYPE_PARAMETER_FIELD_NUMBER] = local.param(p)
        result[ProtoBuf.TypeAlias.UNDERLYING_TYPE_FIELD_NUMBER] = local.type(a.target, expand = false)
        result[ProtoBuf.TypeAlias.EXPANDED_TYPE_FIELD_NUMBER] = local.type(a.target)
        for (n in a.notes) if (!n.absent) result[ProtoBuf.TypeAlias.ANNOTATION_FIELD_NUMBER] = annotation(n)
        return result
    }

    /** A lambda as a function without a name. */
    private fun lambdaProto(literal: Literal): Message {
        val frame = literal.frame
        val f = FunctionSymbol(if (frame.isAnonymousFunction) "<no name provided>" else "<anonymous>")
        f.origin = Origin.SOURCE
        f.visibility = Visibility.LOCAL
        f.contexts = frame.contexts
        f.receiver = frame.receiver?.type
        f.params = frame.params.map { Param(it.name, it.type) }
        f.result = frame.given
        f.isSuspend = frame.suspends
        // Nothing around the lambda declares the type parameters for it.
        f.typeParams = (listOfNotNull(f.result, f.receiver) + f.params.map { it.type }).flatMap { mentioned(settled(it)) }.distinct()
        return Level(emptyList(), Interner()).function(f, literal.method, literal.desc)
    }

    fun write() {
        val symbol = gen.symbol
        when {
            symbol != null -> annotation(gen.cw, CLASS_KIND, if (gen.travels) STABLE or PUBLIC_ABI else STABLE, strings.write(classProto(symbol)))
            gen.serializes != null -> annotation(gen.cw, CLASS_KIND, STABLE, strings.write(serializerProto(gen.serializes!!, emitter.serial(gen.serializes!!)!!)))
            gen.literal != null -> annotation(gen.cw, SYNTHETIC_KIND, STABLE or (if (gen.travels) PUBLIC_ABI or (ProtoBuf.Visibility.PUBLIC_VALUE shl 8) else ProtoBuf.Visibility.LOCAL_VALUE shl 8), strings.write(lambdaProto(gen.literal!!)))
            gen.isFacade -> annotation(gen.cw, if (gen.file.multifile == null) FILE_KIND else PART_KIND, STABLE, strings.write(fileProto(gen.file)), gen.file.multifile)
            gen.keeps != null -> annotation(gen.cw, SYNTHETIC_KIND, STABLE or (if (gen.keeps == Keeps.PUBLIC) PUBLIC_ABI else 0) or (ProtoBuf.Visibility.PROTECTED_VALUE shl 8), null)
            gen.travels -> annotation(gen.cw, SYNTHETIC_KIND, STABLE or PUBLIC_ABI or (ProtoBuf.Visibility.PUBLIC_VALUE shl 8), null)
            else -> annotation(gen.cw, SYNTHETIC_KIND, STABLE or ((if (gen.known) ProtoBuf.Visibility.PUBLIC_VALUE else ProtoBuf.Visibility.LOCAL_VALUE) shl 8), null)
        }
    }

    private fun annotation(cw: ClassVisitor, kind: Int, extra: Int, data: List<String>?, of: String? = null) = writeMetadata(cw, kind, extra, data, strings.strings, of)
}

/** The annotation with what a class file cannot say about the Kotlin declarations in it. */
internal fun writeMetadata(cw: ClassVisitor, kind: Int, extra: Int, data: List<String>?, strings: List<String> = emptyList(), of: String? = null) {
    val out = cw.visitAnnotation("Lkotlin/Metadata;", true)
    out.visit("mv", MetadataVersion.INSTANCE.toArray())
    out.visit("k", kind)
    out.visit("xi", extra)
    fun array(name: String, values: List<String>) {
        val list = out.visitArray(name)
        for (s in values) list.visit(null, s)
        list.visitEnd()
    }
    if (data != null) {
        array("d1", data)
        if (strings.isNotEmpty() || kind != MULTIFILE_KIND) array("d2", strings)
    }
    if (of != null) out.visit("xs", of)
    out.visitEnd()
}

internal val jvmInline = Note("kotlin/jvm/JvmInline", true, emptyList())
private val jvmField = Note("kotlin/jvm/JvmField", false, emptyList())

/** The file that lists the facades of each package, by which other modules find top-level declarations. */
internal fun moduleFile(files: List<SourceFile>): ByteArray {
    val builder = JvmModuleProtoBuf.Module.newBuilder()
    builder.setStringTable(ProtoBuf.StringTable.getDefaultInstance())
    builder.setQualifiedNameTable(ProtoBuf.QualifiedNameTable.getDefaultInstance())
    for ((pack, parts) in files.groupBy { it.pack.replace('/', '.') }.toSortedMap()) {
        val found = PackageParts(pack)
        for (f in parts.sortedBy { it.facade }) found.addPart(f.facade, f.multifile)
        found.addTo(builder)
    }
    return builder.build().serializeToByteArray(MetadataVersion.INSTANCE, 0)
}
