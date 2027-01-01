package org.jetbrains.kotlin.direct

import org.jetbrains.kotlin.metadata.ProtoBuf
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
import org.jetbrains.kotlin.metadata.jvm.serialization.JvmStringTable
import org.jetbrains.kotlin.metadata.serialization.Interner
import org.jetbrains.kotlin.metadata.serialization.MutableTypeTable
import org.jetbrains.kotlin.metadata.serialization.MutableVersionRequirementTable
import org.jetbrains.kotlin.protobuf.ByteString
import org.jetbrains.kotlin.serialization.VersionRequirementUtils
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
    private val strings = JvmStringTable()
    private val pairs = gen.file.module.pairs
    private val requirements = MutableVersionRequirementTable()
    private val types = MutableTypeTable()

    /** The type parameters in reach of one declaration. Its own are written by name, the others by number. */
    private inner class Level(val own: List<TypeParam>, val ids: Interner<TypeParam>) {
        fun inner(own: List<TypeParam>) = Level(own, Interner(ids))
    }

    private fun id(name: String) = strings.getStringIndex(name)

    // ---- types ----

    private fun classId(c: ClassSymbol): Int {
        if (c !is SourceClass || !c.isLocal) return strings.getQualifiedClassNameIndex(c.id.removePrefix("/"), false)
        var top: SourceClass = c
        while (top.outer != null) top = top.outer as SourceClass
        val rest = c.jvmName.substring(top.jvmName.length)
        return strings.getQualifiedClassNameIndex(top.jvmName + rest.replace('$', '.'), true)
    }

    private fun Level.type(type: Type, upper: Boolean = true, expand: Boolean = true, name: String? = null): ProtoBuf.Type.Builder {
        when (val t = settled(type)) {
            is ClassType -> {
                val written = t.written
                if (!expand && written?.alias != null) return alias(written)
                val result = ProtoBuf.Type.newBuilder()
                val suspends = (t.symbol as? FunctionClass)?.takeIf { it.suspends && !it.reflective }
                val composes = t.symbol.isComposableFunction
                val plain = suspends?.plain(t) ?: if (composes) ClassType(emitter.module.library.classOrNull("kotlin/Function${t.args.size - 1}")!!, t.args, t.nullable, t.ext, contexts = t.contexts) else t
                if (suspends != null) result.flags = Flags.getTypeFlags(true, false)
                result.className = classId(plain.symbol)
                fill(result, plain.symbol, plain.args, expand)
                if (t.nullable) result.nullable = true
                noted(result, t.notes)
                if (composes) result.addAnnotation(ProtoBuf.Annotation.newBuilder().setId(strings.getQualifiedClassNameIndex(COMPOSABLE, false)))
                if (name != null) result.addAnnotation(parameterName(name))
                if (t.ext) result.addAnnotation(ProtoBuf.Annotation.newBuilder().setId(strings.getQualifiedClassNameIndex("kotlin/ExtensionFunctionType", false)))
                if (t.contexts > 0) result.addAnnotation(contextual(t.contexts))
                if (expand && written?.alias != null) result.setAbbreviatedType(alias(written))
                return result
            }
            is ParamType -> {
                val result = ProtoBuf.Type.newBuilder()
                if (t.param in own) result.typeParameterName = id(t.param.name) else result.typeParameter = ids.intern(t.param)
                if (t.definite) result.flags = Flags.getTypeFlags(false, true)
                if (t.nullable) result.nullable = true
                noted(result, t.notes)
                if (name != null) result.addAnnotation(parameterName(name))
                return result
            }
            is FlexType -> {
                val lower = type(t.lower)
                if (t.lower == t.upper) return lower
                val bound = type(t.upper)
                lower.flexibleTypeCapabilitiesId = id(JvmProtoBufUtil.PLATFORM_TYPE_ID)
                if (isRaw(t)) for (b in listOf(lower, bound)) b.setExtension(JvmProtoBuf.isRaw, true)
                lower.setFlexibleUpperBound(bound)
                return lower
            }
            is LitType -> return type(t.default())
            is CapturedType -> if (upper) return type(if (t.nullable) t.upper.with(true) else t.upper) else decline("captured type in a signature")
            is InterType -> decline("intersection type in a signature")
            is VarType -> decline("type is not inferred")
        }
    }

    private fun noted(result: ProtoBuf.Type.Builder, notes: List<TypeAnnotation>) {
        for (n in notes) n.note?.let { if (!it.absent) result.addAnnotation(annotation(it)) }
    }

    private fun contextual(count: Int): ProtoBuf.Annotation.Builder {
        val value = ProtoBuf.Annotation.Argument.Value.newBuilder().setType(ProtoBuf.Annotation.Argument.Value.Type.INT).setIntValue(count.toLong())
        return ProtoBuf.Annotation.newBuilder().setId(strings.getQualifiedClassNameIndex(CONTEXTUAL, false)).addArgument(ProtoBuf.Annotation.Argument.newBuilder().setNameId(id("count")).setValue(value))
    }

    /** An inner class takes its own arguments and leaves the rest to its outer classes. */
    private fun Level.fill(result: ProtoBuf.Type.Builder, c: ClassSymbol, args: List<Arg>, expand: Boolean) {
        val outer = if (c.inner) c.outer else null
        val own = if (outer == null) args.size else args.size - outer.params.size
        for (i in 0 until own) result.addArgument(argument(args[i], expand))
        if (outer == null || c is SourceClass && c.isLocal) return
        val around = ProtoBuf.Type.newBuilder()
        around.className = classId(outer)
        fill(around, outer, args.subList(own, args.size), true)
        result.setOuterType(around)
    }

    private fun Level.argument(a: Arg, expand: Boolean): ProtoBuf.Type.Argument.Builder {
        val result = ProtoBuf.Type.Argument.newBuilder()
        when (a.variance) {
            Variance.STAR -> { result.projection = ProtoBuf.Type.Argument.Projection.STAR; return result }
            Variance.IN -> result.projection = ProtoBuf.Type.Argument.Projection.IN
            Variance.OUT -> result.projection = ProtoBuf.Type.Argument.Projection.OUT
            Variance.INV -> Unit
        }
        return result.setType(type(a.type, a.variance != Variance.IN, expand, a.name))
    }

    private fun Level.alias(w: Written): ProtoBuf.Type.Builder {
        val result = ProtoBuf.Type.newBuilder()
        result.typeAliasName = strings.getQualifiedClassNameIndex(w.alias!!.id.removePrefix("/"), false)
        for (a in w.args) result.addArgument(argument(a, true))
        if (w.nullable) result.nullable = true
        return result
    }

    private fun parameterName(name: String): ProtoBuf.Annotation.Builder {
        val result = ProtoBuf.Annotation.newBuilder().setId(strings.getQualifiedClassNameIndex("kotlin/ParameterName", false))
        val value = ProtoBuf.Annotation.Argument.Value.newBuilder().setType(ProtoBuf.Annotation.Argument.Value.Type.STRING)
        val key = id("name")
        value.stringValue = id(name)
        return result.addArgument(ProtoBuf.Annotation.Argument.newBuilder().setNameId(key).setValue(value))
    }

    private fun Level.param(p: TypeParam): ProtoBuf.TypeParameter.Builder {
        val result = ProtoBuf.TypeParameter.newBuilder()
        result.id = ids.intern(p)
        result.name = id(p.name)
        if (p.reified) result.reified = true
        if (p.variance != Variance.INV) result.variance = if (p.variance == Variance.IN) ProtoBuf.TypeParameter.Variance.IN else ProtoBuf.TypeParameter.Variance.OUT
        if (p.bounded) for (b in p.bounds) result.addUpperBound(type(b))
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

    private fun method(name: String?, desc: String?): JvmProtoBuf.JvmMethodSignature {
        val result = JvmProtoBuf.JvmMethodSignature.newBuilder()
        if (name != null) result.name = id(name)
        if (desc != null) result.desc = id(raw(desc))
        return result.build()
    }

    /** The descriptor a reader derives from the Kotlin type alone. */
    private fun plainDesc(type: Type): String? {
        val t = settled(type).classType ?: return null
        return Parentheses.hide(ClassMapperLite.mapClass(if (t.symbol is SourceClass && t.symbol.isLocal) return null else (pairs?.named(t, gen.file) ?: t.symbol.id).removePrefix("/")))
    }

    private fun Level.context(p: Param): ProtoBuf.ValueParameter.Builder = valueParam(p, name = if (p.name == "_") "<unused var>" else p.name)

    private fun Level.valueParam(p: Param, default: Boolean = p.default, name: String = p.name): ProtoBuf.ValueParameter.Builder {
        val result = ProtoBuf.ValueParameter.newBuilder()
        val flags = Flags.getValueParameterFlags(p.notes.isNotEmpty(), default, p.crossinline, p.noinline)
        if (flags != result.flags) result.flags = flags
        result.name = id(name)
        result.setType(type(p.type))
        p.vararg?.let { result.setVarargElementType(type(it)) }
        p.constant?.let { result.setAnnotationParameterDefaultValue(value(it)) }
        for (n in p.notes) if (!n.absent) result.addAnnotation(annotation(n))
        return result
    }

    /** A function parameter of an inline function can only be checked for null by compilers that know to skip the check. */
    private fun checksFunctions(f: FunctionSymbol): Boolean =
        f.isInline && !f.isSuspend && f.visibility != Visibility.PRIVATE && (f.params.any { isFunction(it.type) } || f.receiver?.let { isFunction(it) } == true)

    private fun isFunction(t: Type) = settled(t).classType?.symbol is FunctionClass

    private fun Level.function(f: FunctionSymbol, name: String, desc: String): ProtoBuf.Function.Builder {
        val result = ProtoBuf.Function.newBuilder()
        val local = inner(f.typeParams)
        val kind = if (f in gen.fromDelegates) ProtoBuf.MemberKind.DELEGATION else if (f.intrinsic != null && !f.intrinsic!!.startsWith("serial:")) ProtoBuf.MemberKind.SYNTHESIZED else ProtoBuf.MemberKind.DECLARATION
        val status = if (f.intrinsic != null && f.modality == Modality.OPEN) ProtoBuf.ReturnValueStatus.MUST_USE else status(f)
        val flags = Flags.getFunctionFlags(
            notes(f).isNotEmpty(), visibility(f.visibility), modality(f.modality), kind, f.isOperator, f.isInfix, f.isInline, f.isTailrec,
            f.isExternal, f.isSuspend, false, true, false, status,
        )
        if (flags != result.flags) result.flags = flags
        result.name = id(f.name)
        result.setReturnType(local.type(f.result))
        for (p in f.typeParams) result.addTypeParameter(local.param(p))
        for (p in f.params.take(f.contexts)) result.addContextReceiverType(local.type(p.type)).addContextParameter(local.context(p))
        f.receiver?.let { result.setReceiverType(local.type(it, upper = false)) }
        for (p in f.params.drop(f.contexts)) result.addValueParameter(local.valueParam(p, p.default && kind != ProtoBuf.MemberKind.DELEGATION))
        f.contract?.let { result.setContract(local.contract(it, f.contexts, f.params.size - f.contexts)) }
        val plain = buildString {
            append('(')
            for (t in placed(0, f.receiver, f.params.drop(f.contexts).map { it.type })) append(plainDesc(t) ?: "?")
            append(')').append(plainDesc(f.result) ?: "?")
        }
        // K2 loses the name of a native method that a static one stands in for.
        val nameless = f.isExternal && f.traits?.static == true && (f.owner as? SourceClass)?.companionObject == true
        // It does not know them for the generated ones of a value class in common code either.
        val unnamed = f.node < 0 && f.owner?.value == true && f.intrinsic != null && gen.file.let { it.fragment !== it.module.fragment }
        if (!nameless && !unnamed && (name != f.name || plain != raw(desc))) result.setExtension(JvmProtoBuf.methodSignature, method(name.takeIf { it != f.name }, desc.takeIf { raw(it) != plain }))
        if (emitter.module.options.checksParameters && checksFunctions(f)) result.addVersionRequirement(VersionRequirementUtils.writeVersionRequirement(1, 3, 50, ProtoBuf.VersionRequirement.VersionKind.COMPILER_VERSION, requirements))
        for (n in notes(f)) if (!n.absent) result.addAnnotation(annotation(n))
        // The Compose plugin reads from this that a class next to the one of an open function gives the defaults.
        if (f.defaultsApart && f.modality == Modality.OPEN) result.addCompilerPluginData(ProtoBuf.CompilerPluginData.newBuilder().setPluginId(id("androidx.compose.compiler.plugins.kotlin")).setData(ByteString.copyFrom(byteArrayOf(2, 5))))
        return result
    }

    private fun mentioned(t: Type): List<TypeParam> = when (t) {
        is ParamType -> listOf(t.param)
        is ClassType -> t.args.filter { it.variance != Variance.STAR }.flatMap { mentioned(settled(it.type)) }
        is FlexType -> mentioned(t.lower)
        else -> emptyList()
    }

    /** A function has [contexts] context parameters, which K2 counts after its other [values]. */
    private fun Level.contract(c: Contract, contexts: Int, values: Int): ProtoBuf.Contract.Builder {
        fun param(i: Int) = ProtoBuf.Expression.newBuilder().also { it.valueParameterReference = if (i == 0) 0 else if (i <= contexts) values + i else i - contexts }
        fun flags(e: ProtoBuf.Expression.Builder, flags: Int) { if (e.flags != flags) e.flags = flags }
        fun condition(x: Condition): ProtoBuf.Expression.Builder = when (x) {
            is IsTrue -> param(x.param)
            is IsNull -> param(x.param).also { flags(it, Flags.getContractExpressionFlags(x.negated, true)) }
            is IsType -> param(x.param).also {
                it.isInstanceTypeId = types[type(x.type)]
                flags(it, Flags.getContractExpressionFlags(x.negated, false))
            }
            is Opposite -> condition(x.condition).also { flags(it, Flags.IS_NEGATED.invert(it.flags)) }
            is Combined -> {
                val left = condition(x.left)
                // An operand that is a chain of the other operator cannot start this one.
                val chain = if ((if (x.and) left.orArgumentCount else left.andArgumentCount) == 0) left
                else ProtoBuf.Expression.newBuilder().also { if (x.and) it.addAndArgument(left) else it.addOrArgument(left) }
                if (x.and) chain.addAndArgument(condition(x.right)) else chain.addOrArgument(condition(x.right))
                chain
            }
        }
        val result = ProtoBuf.Contract.newBuilder()
        for (effect in c.effects) {
            val e = ProtoBuf.Effect.newBuilder()
            when (effect) {
                is CallsInPlace -> {
                    e.effectType = ProtoBuf.Effect.EffectType.CALLS
                    e.addEffectConstructorArgument(param(effect.param))
                    effect.kind?.let { e.kind = it }
                }
                is HoldsIn -> {
                    e.conditionKind = ProtoBuf.Effect.EffectConditionKind.HOLDSIN_CONDITION
                    e.setConclusionOfConditionalEffect(condition(effect.condition))
                    e.addEffectConstructorArgument(param(effect.param))
                }
                is Returns -> {
                    e.setConclusionOfConditionalEffect(condition(effect.condition))
                    e.effectType = if (effect.value == Returned.NOT_NULL) ProtoBuf.Effect.EffectType.RETURNS_NOT_NULL else ProtoBuf.Effect.EffectType.RETURNS_CONSTANT
                    val value = when (effect.value) {
                        Returned.TRUE -> ProtoBuf.Expression.ConstantValue.TRUE
                        Returned.FALSE -> ProtoBuf.Expression.ConstantValue.FALSE
                        Returned.NULL -> ProtoBuf.Expression.ConstantValue.NULL
                        else -> null
                    }
                    if (value != null) e.addEffectConstructorArgument(ProtoBuf.Expression.newBuilder().also { it.constantValue = value })
                }
            }
            result.addEffect(e)
        }
        return result
    }

    private fun Level.constructor(f: FunctionSymbol, desc: String): ProtoBuf.Constructor.Builder {
        val result = ProtoBuf.Constructor.newBuilder()
        val flags = Flags.getConstructorFlags(f.notes.isNotEmpty(), visibility(f.visibility), !f.primary, true, status(f))
        if (flags != result.flags) result.flags = flags
        val local = inner(emptyList())
        for (p in f.params) result.addValueParameter(local.valueParam(p))
        if (f.owner!!.kind != ClassKind.ANNOTATION) result.setExtension(JvmProtoBuf.constructorSignature, if (f.owner!!.value) method("constructor-impl", desc) else method("<init>", if (f.isHiddenConstructor && f.owner!!.modality != Modality.SEALED) desc.substringBefore(')') + "Lkotlin/jvm/internal/DefaultConstructorMarker;)V" else desc))
        for (n in f.notes) if (!n.absent) result.addAnnotation(annotation(n))
        return result
    }

    private fun Level.property(p: PropertySymbol): ProtoBuf.Property.Builder {
        val result = ProtoBuf.Property.newBuilder()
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
        if (getter != plain) result.getterFlags = getter
        p.contract?.let { result.setGetterContract(local.contract(it, p.contexts, 0)) }
        if (p.isVar) {
            val setter = if (localDelegate) plain else accessor(!isLocal && (p.customSetter != null || p.delegated || p.setterParamNotes.isNotEmpty()), p.setterVisibility, p.setterNotes, p.setterInline)
            if (setter != plain) result.setterFlags = setter
            if (Flags.IS_NOT_DEFAULT.get(setter)) {
                val name = p.customSetter ?: if (p.delegated) "<set-?>" else "value"
                result.setSetterValueParameter(local.inner(emptyList()).valueParam(Param(name, p.type).also { it.notes = p.setterParamNotes }))
            }
        }
        val constant = p.isConst || !p.isVar && (isPrimitive(descOf(p.type)) || p.type == Builtins.string || p.type.classType.let { it != null && !it.nullable && it.symbol.id in unsignedIntegers }) && p.initial?.let { known(it) } == true
        val flags = Flags.getPropertyFlags(
            annotated, shown, modality, if (p in gen.fromDelegates) ProtoBuf.MemberKind.DELEGATION else ProtoBuf.MemberKind.DECLARATION, p.isVar, true, p.isVar, constant, p.isConst, p.isLateinit,
            p.isExternal, p.delegated || localDelegate, false, false, status(p),
        )
        if (flags != result.flags) result.flags = flags
        result.name = id(p.name)
        result.setReturnType(local.type(p.type))
        for (t in params) result.addTypeParameter(local.param(t))
        // The table of strings has them in the order in which K2 comes to them.
        for (c in p.contextParams) result.addContextReceiverType(local.type(c.type)).addContextParameter(local.context(c))
        p.receiver?.let { result.setReceiverType(local.type(it, upper = false)) }
        if (!isLocal) signature(p)?.let { result.setExtension(JvmProtoBuf.propertySignature, it) }
        if (p.jvmField && (p.owner as? SourceClass)?.let { it.companionObject && it.outer!!.isInterface } == true) result.setExtension(JvmProtoBuf.flags, JvmFlags.getPropertyFlags(true))
        for (n in p.getterNotes) if (!n.absent) result.addGetterAnnotation(annotation(n))
        for (n in p.setterNotes) if (!n.absent) result.addSetterAnnotation(annotation(n))
        for (n in notes) if (!n.absent) result.addAnnotation(annotation(n))
        if (p.jvmField) result.addBackingFieldAnnotation(annotation(jvmField))
        for (n in p.fieldNotes) if (!n.absent) result.addBackingFieldAnnotation(annotation(n))
        for (n in p.delegateField?.fieldNotes.orEmpty()) if (!n.absent) result.addDelegateFieldAnnotation(annotation(n))
        return result
    }

    private fun signature(p: PropertySymbol): JvmProtoBuf.JvmPropertySignature? {
        val result = JvmProtoBuf.JvmPropertySignature.newBuilder()
        val field = p.delegateField ?: p.takeIf { it.hasField }
        if (p.annotated && (p.notes.isEmpty() || p.notes.any { !it.absent })) result.syntheticMethod = method(annotationsName(p), annotationsDesc(p))
        p.getter?.let { result.getter = method(it.name, getterDesc(p)) }
        p.setter?.let { if (p.isVar) result.setter = method(it.name, setterDesc(p)) }
        // The table of strings lists the field last.
        if (field != null) {
            val f = JvmProtoBuf.JvmFieldSignature.newBuilder()
            val desc = raw(fieldDesc(field))
            if (field.fieldName != p.name) f.name = id(field.fieldName!!)
            if (desc != plainDesc(p.type)) f.desc = id(desc)
            result.setField(f)
        }
        return result.build().takeIf { it.serializedSize > 0 }
    }

    // ---- annotations ----

    private fun notes(s: CallableSymbol): List<Note> = s.notes

    private fun annotation(n: Note): ProtoBuf.Annotation.Builder {
        val result = ProtoBuf.Annotation.newBuilder().setId(strings.getQualifiedClassNameIndex(n.id.removePrefix("/"), false))
        for ((name, v) in n.args) result.addArgument(ProtoBuf.Annotation.Argument.newBuilder().setNameId(id(name)).setValue(value(v)))
        return result
    }

    private fun value(v: Any): ProtoBuf.Annotation.Argument.Value.Builder {
        val result = ProtoBuf.Annotation.Argument.Value.newBuilder()
        when (v) {
            is String -> { result.type = ProtoBuf.Annotation.Argument.Value.Type.STRING; result.stringValue = id(v) }
            is Note -> { result.type = ProtoBuf.Annotation.Argument.Value.Type.ANNOTATION; result.setAnnotation(annotation(v)) }
            is List<*> -> { result.type = ProtoBuf.Annotation.Argument.Value.Type.ARRAY; for (e in v) result.addArrayElement(value(e!!)) }
            is EntryValue -> { result.type = ProtoBuf.Annotation.Argument.Value.Type.ENUM; result.classId = classId(v.enum); result.enumValueId = id(v.name) }
            is ClassValue -> {
                result.type = ProtoBuf.Annotation.Argument.Value.Type.CLASS
                val levels = generateSequence(v.type) { t -> if (t.symbol.id == "kotlin/Array") t.args[0].type as ClassType else null }.toList()
                result.classId = classId(levels.last().symbol)
                if (levels.size > 1) result.arrayDimensionCount = levels.size - 1
            }
            is UnsignedValue -> return value(v.number).also { it.flags = Flags.IS_UNSIGNED.toFlags(true) }
            is Float -> { result.type = ProtoBuf.Annotation.Argument.Value.Type.FLOAT; result.floatValue = v }
            is Double -> { result.type = ProtoBuf.Annotation.Argument.Value.Type.DOUBLE; result.doubleValue = v }
            is Boolean -> { result.type = ProtoBuf.Annotation.Argument.Value.Type.BOOLEAN; result.intValue = if (v) 1 else 0 }
            is Char -> { result.type = ProtoBuf.Annotation.Argument.Value.Type.CHAR; result.intValue = v.code.toLong() }
            is Byte -> { result.type = ProtoBuf.Annotation.Argument.Value.Type.BYTE; result.intValue = v.toLong() }
            is Short -> { result.type = ProtoBuf.Annotation.Argument.Value.Type.SHORT; result.intValue = v.toLong() }
            is Int -> { result.type = ProtoBuf.Annotation.Argument.Value.Type.INT; result.intValue = v.toLong() }
            is Long -> { result.type = ProtoBuf.Annotation.Argument.Value.Type.LONG; result.intValue = v }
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

    private fun classProto(c: SourceClass): ProtoBuf.Class {
        val result = ProtoBuf.Class.newBuilder()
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
        if (flags != result.flags) result.flags = flags
        result.fqName = classId(c)
        for (p in c.declaredParams) result.addTypeParameter(level.param(p))
        val supertypes = if (c.kind == ClassKind.ENUM) c.supertypes.sortedBy { it.symbol.id == "kotlin/Enum" } else c.supertypes
        for (t in supertypes) if (!c.implicitAny || t !== c.supertypes[0] || c.supertypes.size == 1) result.addSupertype(level.type(t))
        if (!nameless) for (f in c.constructors) result.addConstructor(level.constructor(f, emitter.constructorDesc(f)))
        val serial = emitter.serial(c)
        for ((f, name, desc) in serial?.hidden().orEmpty()) if (f.isConstructor) result.addConstructor(level.constructor(f, desc)) else result.addFunction(level.function(f, name, desc))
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
            is FunctionSymbol -> result.addFunction(level.function(m, m.binaryName(), m.desc()))
            is PropertySymbol -> if (m.enumEntry != null) result.addEnumEntry(ProtoBuf.EnumEntry.newBuilder().setName(id(m.name)).also { e -> for (n in m.notes) if (!n.absent) e.addAnnotation(annotation(n)) }) else result.addProperty(level.property(m))
        }
        if (serial != null && serial.isWritten) result.addNestedClassName(id(GENERATED))
        for (n in c.nestedList) result.addNestedClassName(id(n.name))
        for (a in c.aliases.values) result.addTypeAlias(level.aliasProto(a))
        if (c.modality == Modality.SEALED) for (s in c.sealedInheritors.orEmpty()) result.addSealedSubclassFqName(classId(s))
        c.companion?.let { result.companionObjectName = id(it.name) }
        if (emitter.module.name != JvmProtoBufUtil.DEFAULT_MODULE_NAME) result.setExtension(JvmProtoBuf.classModuleName, id(emitter.module.name))
        for (p in gen.localDelegates) result.addExtension(JvmProtoBuf.classLocalVariable, level.property(p).build())
        if (c.value) {
            result.inlineClassUnderlyingPropertyName = id(c.underlyingName!!)
            if (c.properties(c.underlyingName!!).first { it.param != null }.visibility.let { it != Visibility.PUBLIC }) result.setInlineClassUnderlyingType(level.type(c.underlying!!))
            result.addAnnotation(annotation(jvmInline))
        }
        for (n in c.notes) if (!n.absent) result.addAnnotation(annotation(n))
        for (name in serial?.order.orEmpty()) result.addExtension(SerializationPluginMetadataExtensions.propertiesNamesInProgramOrder, id(name))
        if (c.kind == ClassKind.INTERFACE) {
            // Older compilers would look for the bodies in another class.
            if (!emitter.module.options.compatible) result.addVersionRequirement(VersionRequirementUtils.writeVersionRequirement(1, 4, 0, ProtoBuf.VersionRequirement.VersionKind.COMPILER_VERSION, requirements))
            result.setExtension(JvmProtoBuf.jvmClassFlags, JvmFlags.getClassFlags(true, emitter.module.compatible(c)))
        }
        types.serialize()?.let { result.typeTable = it }
        requirements.serialize()?.let { result.versionRequirementTable = it }
        return result.build()
    }

    /** The class that serializes [c]. */
    private fun serializerProto(c: SourceClass, serial: SerialEmitter): ProtoBuf.Class {
        val result = ProtoBuf.Class.newBuilder()
        val kind = if (c.params.isEmpty()) ProtoBuf.Class.Kind.OBJECT else ProtoBuf.Class.Kind.CLASS
        result.flags = Flags.getClassFlags(true, ProtoBuf.Visibility.PUBLIC, ProtoBuf.Modality.FINAL, kind, false, false, false, false, false, false, false)
        result.fqName = strings.getQualifiedClassNameIndex(c.id.removePrefix("/") + "." + GENERATED, false)
        val ids = Interner(level(c).ids)
        for (p in serial.params) ids.intern(p)
        val level = Level(serial.params, ids)
        for (p in serial.params) result.addTypeParameter(level.param(p))
        result.addSupertype(level.type(serial.interfaceType))
        for ((f, name, desc) in serial.constructors()) {
            val constructor = ProtoBuf.Constructor.newBuilder()
            constructor.flags = Flags.getConstructorFlags(false, visibility(f.visibility), !f.primary, true, ProtoBuf.ReturnValueStatus.UNSPECIFIED)
            for (p in f.params) constructor.addValueParameter(level.valueParam(p))
            constructor.setExtension(JvmProtoBuf.constructorSignature, method(name, desc))
            result.addConstructor(constructor)
        }
        for ((f, name, desc) in serial.functions()) result.addFunction(level.function(f, name, desc))
        result.addProperty(level.property(serial.descriptor))
        if (emitter.module.name != JvmProtoBufUtil.DEFAULT_MODULE_NAME) result.setExtension(JvmProtoBuf.classModuleName, id(emitter.module.name))
        result.addAnnotation(annotation(Note("kotlin/Deprecated", true, listOf("message" to HIDDEN_CLASS, "level" to EntryValue(emitter.module.library.classOrNull("kotlin/DeprecationLevel")!!, "HIDDEN")))))
        serial.mark?.let { result.addAnnotation(annotation(it.note!!)) }
        types.serialize()?.let { result.typeTable = it }
        return result.build()
    }

    private fun fileProto(file: SourceFile): ProtoBuf.Package {
        val result = ProtoBuf.Package.newBuilder()
        val level = Level(emptyList(), Interner())
        val members: List<Pair<Int, Any>> = file.functions.map { it.node to it } + file.properties.map { it.node to it } + file.aliases.map { it.node to it }
        for ((_, m) in members.sortedBy { it.first }) when (m) {
            is FunctionSymbol -> result.addFunction(level.function(m, m.binaryName(), m.desc()))
            is PropertySymbol -> result.addProperty(level.property(m))
            is AliasSymbol -> result.addTypeAlias(level.aliasProto(m))
        }
        if (emitter.module.name != JvmProtoBufUtil.DEFAULT_MODULE_NAME) result.setExtension(JvmProtoBuf.packageModuleName, id(emitter.module.name))
        for (p in gen.localDelegates) result.addExtension(JvmProtoBuf.packageLocalVariable, level.property(p).build())
        types.serialize()?.let { result.typeTable = it }
        requirements.serialize()?.let { result.versionRequirementTable = it }
        return result.build()
    }

    private fun Level.aliasProto(a: AliasSymbol): ProtoBuf.TypeAlias.Builder {
        val result = ProtoBuf.TypeAlias.newBuilder()
        val local = inner(a.params)
        val flags = Flags.getTypeAliasFlags(a.notes.isNotEmpty(), visibility(a.visibility))
        if (flags != result.flags) result.flags = flags
        result.name = id(a.id.substringAfterLast('/').substringAfterLast('.'))
        for (p in a.params) result.addTypeParameter(local.param(p))
        result.setUnderlyingType(local.type(a.target, expand = false))
        result.setExpandedType(local.type(a.target))
        for (n in a.notes) if (!n.absent) result.addAnnotation(annotation(n))
        return result
    }

    /** A lambda as a function without a name. */
    private fun lambdaProto(literal: Literal): ProtoBuf.Function {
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
        return Level(emptyList(), Interner()).function(f, literal.method, literal.desc).build()
    }

    fun write() {
        val symbol = gen.symbol
        when {
            symbol != null -> annotation(gen.cw, CLASS_KIND, if (gen.travels) STABLE or PUBLIC_ABI else STABLE, JvmProtoBufUtil.writeData(classProto(symbol), strings))
            gen.serializes != null -> annotation(gen.cw, CLASS_KIND, STABLE, JvmProtoBufUtil.writeData(serializerProto(gen.serializes!!, emitter.serial(gen.serializes!!)!!), strings))
            gen.literal != null -> annotation(gen.cw, SYNTHETIC_KIND, STABLE or (if (gen.travels) PUBLIC_ABI or (ProtoBuf.Visibility.PUBLIC_VALUE shl 8) else ProtoBuf.Visibility.LOCAL_VALUE shl 8), JvmProtoBufUtil.writeData(lambdaProto(gen.literal!!), strings))
            gen.isFacade -> annotation(gen.cw, if (gen.file.multifile == null) FILE_KIND else PART_KIND, STABLE, JvmProtoBufUtil.writeData(fileProto(gen.file), strings), gen.file.multifile)
            gen.keeps != null -> annotation(gen.cw, SYNTHETIC_KIND, STABLE or (if (gen.keeps == Keeps.PUBLIC) PUBLIC_ABI else 0) or (ProtoBuf.Visibility.PROTECTED_VALUE shl 8), null)
            gen.travels -> annotation(gen.cw, SYNTHETIC_KIND, STABLE or PUBLIC_ABI or (ProtoBuf.Visibility.PUBLIC_VALUE shl 8), null)
            else -> annotation(gen.cw, SYNTHETIC_KIND, STABLE or ((if (gen.known) ProtoBuf.Visibility.PUBLIC_VALUE else ProtoBuf.Visibility.LOCAL_VALUE) shl 8), null)
        }
    }

    private fun annotation(cw: ClassVisitor, kind: Int, extra: Int, data: Array<String>?, of: String? = null) = writeMetadata(cw, kind, extra, data?.asList(), strings.strings, of)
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
