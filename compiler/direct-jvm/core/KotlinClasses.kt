package org.jetbrains.kotlin.direct

import org.jetbrains.kotlin.builtins.jvm.JavaToKotlinClassMap
import org.jetbrains.kotlin.load.java.JvmAbi
import org.jetbrains.kotlin.metadata.ProtoBuf
import org.jetbrains.kotlin.builtins.jvm.JvmBuiltInsSignatures
import org.jetbrains.kotlin.metadata.deserialization.Flags
import org.jetbrains.kotlin.metadata.deserialization.NameResolver
import org.jetbrains.kotlin.metadata.deserialization.TypeTable
import org.jetbrains.kotlin.metadata.deserialization.abbreviatedType
import org.jetbrains.kotlin.metadata.deserialization.flexibleUpperBound
import org.jetbrains.kotlin.metadata.deserialization.outerType
import org.jetbrains.kotlin.metadata.deserialization.receiverType
import org.jetbrains.kotlin.metadata.deserialization.expandedType
import org.jetbrains.kotlin.metadata.deserialization.returnType
import org.jetbrains.kotlin.metadata.deserialization.supertypes
import org.jetbrains.kotlin.metadata.deserialization.type
import org.jetbrains.kotlin.metadata.deserialization.upperBounds
import org.jetbrains.kotlin.metadata.deserialization.varargElementType
import org.jetbrains.kotlin.metadata.jvm.JvmProtoBuf
import org.jetbrains.kotlin.metadata.jvm.deserialization.JvmProtoBufUtil
import org.jetbrains.kotlin.name.FqNameUnsafe
import org.jetbrains.kotlin.serialization.deserialization.builtins.BuiltInSerializerProtocol

/** How the types of composable functions are named where they do not pass for other functions. */
private const val COMPOSABLE_TYPE = "ComposableFunction"

/** Turns the protobuf declarations of one class file or one builtins file into symbols. */
class ProtoSource(
    val library: Library, val names: NameResolver, val table: TypeTable, val file: ClassFile?, val facade: String, val origin: Origin,
) {
    var proto: ProtoBuf.Package? = null

    /** Type parameters in scope. Ids are unique along the chain of enclosing declarations. */
    inner class Scope(val own: List<TypeParam>, private val ids: IntArray, private val names: List<String>, private val parent: Scope?, private val lenient: Boolean = false) {
        /** A class that the declaration names and the class path lacks. Only a use of the declaration needs it. */
        var lacking: String? = null
            private set

        private fun param(id: Int): TypeParam {
            for (i in ids.indices) if (ids[i] == id) return own[i]
            return parent?.param(id) ?: decline("unknown type parameter in metadata")
        }

        private fun named(name: String): TypeParam {
            val at = names.indexOf(name)
            return if (at >= 0) own[at] else parent?.named(name) ?: decline("unknown type parameter in metadata")
        }

        fun type(p: ProtoBuf.Type): Type {
            if (p.hasFlexibleTypeCapabilitiesId()) {
                return flexible(simple(p), type(p.flexibleUpperBound(table)!!))
            }
            return simple(p)
        }

        private fun simple(p: ProtoBuf.Type): Type {
            if (p.hasTypeParameter() || p.hasTypeParameterName()) {
                val param = if (p.hasTypeParameter()) param(p.typeParameter) else named(this@ProtoSource.names.getString(p.typeParameterName))
                // In the library, every place that names such a parameter is marked.
                if (annotated(p) { names(it) == "kotlin/internal/NoInfer" }) param.named = true
                return ParamType(param, p.nullable, Flags.DEFINITELY_NOT_NULL_TYPE.get(p.flags))
            }
            if (!p.hasClassName()) decline("type without a class in metadata")
            val id = this@ProtoSource.names.getQualifiedClassName(p.className)
            val args = ArrayList<Arg>(p.argumentCount)
            var level: ProtoBuf.Type? = p
            while (level != null) {
                for (a in level.argumentList) args.add(arg(a))
                level = level.outerType(table)
            }
            if (Flags.SUSPEND_TYPE.get(p.flags)) {
                // Encoded as a function that takes a continuation and returns Any?.
                val continuation = args[args.size - 2].type as ClassType
                val inputs = args.dropLast(2) + continuation.args.single().let { Arg(Variance.INV, it.type) }
                val function = "kotlin/coroutines/SuspendFunction${inputs.size - 1}"
                val symbol = if (lenient && library.isLargeFunction(function)) AbsentClass(function, inputs.size).also { lacking = function } else library.classOrNull(function)!!
                return ClassType(symbol, inputs, p.nullable, extension(p), contexts = contexts(p))
            }
            val symbol = (if (lenient && library.isLargeFunction(id)) null else library.classOrNull(id)) ?: if (lenient) AbsentClass(id, args.size).also { lacking = id } else decline("missing class $id")
            if (args.size != symbol.parameterCount) decline("different classes of one name")
            if (annotated(p) { library.isScopeMarker("L${names(it)};") }) decline("scope marker on a type")
            val written = p.abbreviatedType(table)?.takeIf { it.hasTypeAliasName() }?.let { a -> alias(this@ProtoSource.names.getQualifiedClassName(a.typeAliasName))?.let { Written(it, a.argumentList.map(::arg), a.nullable) } }
            if (args.isEmpty()) return if (written == null) symbol.plain(p.nullable) else ClassType(symbol, args, p.nullable, written = written)
            return ClassType(symbol, args, p.nullable, id.startsWith("kotlin/Function") && extension(p), written, contexts(p))
        }

        private fun alias(id: String) = library.packageScope(id.substringBeforeLast('/', "")).alias(id.substringAfterLast('/'))

        private fun contexts(p: ProtoBuf.Type): Int = p.annotationList.firstOrNull { names(it) == CONTEXTUAL }?.getArgument(0)?.value?.intValue?.toInt() ?: 0

        private fun extension(p: ProtoBuf.Type) = annotated(p) { names(it) == "kotlin/ExtensionFunctionType" }

        private fun names(a: ProtoBuf.Annotation) = this@ProtoSource.names.getQualifiedClassName(a.id)

        /** The name that a function type gives a parameter. */
        private fun name(p: ProtoBuf.Type): String? =
            p.annotationList.firstOrNull { names(it) == "kotlin/ParameterName" }?.let { this@ProtoSource.names.getString(it.getArgument(0).value.stringValue) }

        private fun arg(a: ProtoBuf.Type.Argument): Arg {
            if (a.projection == ProtoBuf.Type.Argument.Projection.STAR) return Arg(Variance.STAR, Builtins.anyOrNull)
            val type = a.type(table)!!
            val variance = when (a.projection) { ProtoBuf.Type.Argument.Projection.IN -> Variance.IN; ProtoBuf.Type.Argument.Projection.OUT -> Variance.OUT; else -> Variance.INV }
            return Arg(variance, type(type), name(type))
        }
    }

    /** The type that an alias stands for. Its annotations go wherever the alias does. */
    fun aliased(p: ProtoBuf.Type, scope: Scope): Type {
        if (noted(p)) decline("annotated type in an alias of a library")
        return scope.type(p)
    }

    private fun noted(p: ProtoBuf.Type): Boolean = annotated(p) { names.getQualifiedClassName(it.id) !in structural } || p.argumentList.any { a -> a.type(table)?.let { noted(it) } == true }

    /** Annotations that say what a type is. */
    private val structural = setOf("kotlin/ExtensionFunctionType", CONTEXTUAL, "kotlin/ParameterName", "kotlin/UnsafeVariance")

    /** Whether a type is that of a composable function, or has one in it. */
    fun composes(p: ProtoBuf.Type): Boolean = annotated(p) { names.getQualifiedClassName(it.id) == COMPOSABLE } || p.hasClassName() && COMPOSABLE_TYPE in names.getQualifiedClassName(p.className) ||
        p.argumentList.any { a -> a.type(table)?.let(::composes) == true } || p.flexibleUpperBound(table)?.let(::composes) == true || p.outerType(table)?.let(::composes) == true

    private fun composes(params: List<ProtoBuf.TypeParameter>, inputs: List<ProtoBuf.ValueParameter>, types: List<ProtoBuf.Type?>): Boolean =
        params.any(::composes) || inputs.any { composes(it.type(table)) } || types.any { it != null && composes(it) }

    fun composes(p: ProtoBuf.TypeParameter): Boolean = p.upperBounds(table).any(::composes)

    /** Whether the code behind a declaration wants a composer, or its type is one of composable functions. */
    fun composes(f: ProtoBuf.Function): Boolean =
        composes(f.typeParameterList, f.contextParameterList + f.valueParameterList, listOf(f.receiverType(table), f.returnType(table))) || JvmProtoBufUtil.getJvmMethodSignature(f, names, table)?.let { composes(it.name, it.desc) } == true

    fun composes(p: ProtoBuf.Property): Boolean =
        composes(p.typeParameterList, p.contextParameterList, listOf(p.receiverType(table), p.returnType(table))) ||
            p.hasExtension(JvmProtoBuf.propertySignature) && p.getExtension(JvmProtoBuf.propertySignature).let { s -> listOf(s.getter, s.setter).any { it.hasName() && composes(names.getString(it.name), names.getString(it.desc)) } }

    fun composes(c: ProtoBuf.Constructor): Boolean = c.valueParameterList.any { composes(it.type(table)) }

    private fun composes(name: String, desc: String): Boolean = COMPOSER in desc || file?.method(name, file.descriptor(name, desc))?.annotations?.any { it.name == COMPOSABLE } == true

    /** Compilers before annotations became part of the core format write them as an extension. */
    private fun annotated(p: ProtoBuf.Type, test: (ProtoBuf.Annotation) -> Boolean): Boolean =
        p.annotationList.any(test) || p.getExtension(BuiltInSerializerProtocol.typeAnnotation).any(test)

    fun scope(params: List<ProtoBuf.TypeParameter>, parent: Scope?, lenient: Boolean = false): Scope {
        if (params.isEmpty()) return Scope(emptyList(), IntArray(0), emptyList(), parent, lenient)
        val own = params.map {
            val variance = when (it.variance) {
                ProtoBuf.TypeParameter.Variance.IN -> Variance.IN
                ProtoBuf.TypeParameter.Variance.OUT -> Variance.OUT
                else -> Variance.INV
            }
            TypeParam(names.getString(it.name), variance, it.reified)
        }
        val scope = Scope(own, IntArray(params.size) { params[it].id }, own.map { it.name }, parent, lenient)
        for (i in params.indices) own[i].bounds = params[i].upperBounds(table).map { scope.type(it) }.ifEmpty { listOf(Builtins.anyOrNull) }
        return scope
    }

    val restrictsSuspension: Boolean = file?.annotations?.any { it.desc == "Lkotlin/coroutines/RestrictsSuspension;" } == true

    fun visibility(flags: Int): Visibility = when (Flags.VISIBILITY.get(flags)) {
        ProtoBuf.Visibility.INTERNAL -> Visibility.INTERNAL
        ProtoBuf.Visibility.PRIVATE, ProtoBuf.Visibility.PRIVATE_TO_THIS -> Visibility.PRIVATE
        ProtoBuf.Visibility.PROTECTED -> Visibility.PROTECTED
        ProtoBuf.Visibility.PUBLIC -> Visibility.PUBLIC
        else -> Visibility.LOCAL
    }

    fun modality(flags: Int): Modality = when (Flags.MODALITY.get(flags)) {
        ProtoBuf.Modality.OPEN -> Modality.OPEN
        ProtoBuf.Modality.ABSTRACT -> Modality.ABSTRACT
        ProtoBuf.Modality.SEALED -> Modality.SEALED
        else -> Modality.FINAL
    }

    private fun param(p: ProtoBuf.ValueParameter, scope: Scope): Param {
        val vararg = p.varargElementType(table)?.let { scope.type(it) }
        return Param(
            names.getString(p.name), scope.type(p.type(table)), Flags.DECLARES_DEFAULT_VALUE.get(p.flags), vararg,
            Flags.IS_CROSSINLINE.get(p.flags), Flags.IS_NOINLINE.get(p.flags),
        )
    }

    private fun reached(version: Any?): Boolean {
        val (major, minor) = (version as? String)?.split('.')?.mapNotNull { it.toIntOrNull() }?.takeIf { it.size >= 2 } ?: return false
        return major < 2 || major == 2 && minor <= 5
    }

    /** A builtin has no class file, so its annotations are in the protobuf. */
    private fun data(a: ProtoBuf.Annotation) = AnnotationData("L${names.getQualifiedClassName(a.id).replace('.', '$')};").also { data ->
        for (argument in a.argumentList) data.read[names.getString(argument.nameId)] = argument.value.let { v ->
            when (v.type) {
                ProtoBuf.Annotation.Argument.Value.Type.STRING -> names.getString(v.stringValue)
                ProtoBuf.Annotation.Argument.Value.Type.ENUM -> names.getString(v.enumValueId)
                else -> null
            }
        }
    }

    /** Annotations that change how a call resolves. */
    private val static = "Lkotlin/jvm/JvmStatic;"

    fun annotate(symbol: CallableSymbol, annotations: List<AnnotationData>) {
        for (a in annotations) when (a.desc) {
            "Lkotlin/Deprecated;" -> when (a.values["level"]) {
                "HIDDEN" -> symbol.hidden = true
                "ERROR" -> symbol.optIn = symbol.optIn + FORBIDDEN
            }
            "Lkotlin/DeprecatedSinceKotlin;" ->
                if (reached(a.values["hiddenSince"])) symbol.hidden = true else if (reached(a.values["errorSince"])) symbol.optIn = symbol.optIn + FORBIDDEN
            "Lkotlin/internal/LowPriorityInOverloadResolution;" -> symbol.lowPriority = true
            "Lkotlin/PublishedApi;" -> symbol.published = true
            "Lkotlin/internal/HidesMembers;" -> symbol.hidesMembers = true
            "Lkotlin/OverloadResolutionByLambdaReturnType;" -> (symbol as? FunctionSymbol)?.lambdaOverload = true
            else -> if (library.isOptInMarker(a.desc)) symbol.optIn = symbol.optIn + a.name
        }
    }

    /** What the annotations of a class or an alias ask of its uses. */
    fun optIn(annotations: List<AnnotationData>): List<String> = annotations.mapNotNull { a ->
        when (a.desc) {
            "Lkotlin/Deprecated;" -> FORBIDDEN.takeIf { a.values["level"] == "HIDDEN" || a.values["level"] == "ERROR" }
            "Lkotlin/DeprecatedSinceKotlin;" -> FORBIDDEN.takeIf { reached(a.values["hiddenSince"]) || reached(a.values["errorSince"]) }
            else -> a.name.takeIf { library.isOptInMarker(a.desc) }
        }
    }

    fun classAnnotations(proto: ProtoBuf.Class): List<AnnotationData> = file?.annotations ?: proto.annotationList.ifEmpty { proto.getExtension(BuiltInSerializerProtocol.classAnnotation) }.map { data(it) }

    /** The targets that an annotation class without a class file names, null for those of a class that names none. */
    fun targets(proto: ProtoBuf.Class): Set<String>? =
        proto.annotationList.ifEmpty { proto.getExtension(BuiltInSerializerProtocol.classAnnotation) }.find { names.getQualifiedClassName(it.id) == "kotlin/annotation/Target" }
            ?.argumentList?.single()?.value?.arrayElementList?.mapTo(HashSet()) { names.getString(it.enumValueId) }

    fun scopeMarkers(annotations: List<AnnotationData>): List<String> = annotations.filter { library.isScopeMarker(it.desc) }.map { it.name }

    fun optIn(a: ProtoBuf.TypeAlias): List<String> = optIn(a.annotationList.map { data(it) })
    fun scopeMarkers(a: ProtoBuf.TypeAlias): List<String> = scopeMarkers(a.annotationList.map { data(it) })

    private val generated = setOf("hashCode", "toString", "equals")

    fun function(f: ProtoBuf.Function, owner: KotlinClass?): FunctionSymbol {
        val scope = scope(f.typeParameterList, owner?.scope, lenient = true)
        val symbol = FunctionSymbol(names.getString(f.name))
        symbol.lacking = scope::lacking
        symbol.owner = owner
        symbol.origin = origin
        symbol.typeParams = scope.own
        symbol.receiver = f.receiverType(table)?.let { scope.type(it) }
        if (f.hasCompanionExtensionReceiverType() || f.hasCompanionExtensionReceiverTypeId()) symbol.hidden = true
        symbol.contexts = f.contextParameterCount
        symbol.params = f.contextParameterList.map { param(it, scope) } + f.valueParameterList.map { param(it, scope) }
        val result = f.returnType(table)
        symbol.infer { scope.type(result) }
        symbol.visibility = visibility(f.flags)
        symbol.modality = modality(f.flags)
        symbol.isOperator = Flags.IS_OPERATOR.get(f.flags)
        symbol.isInfix = Flags.IS_INFIX.get(f.flags)
        symbol.isInline = Flags.IS_INLINE.get(f.flags)
        symbol.isSuspend = Flags.IS_SUSPEND.get(f.flags)
        symbol.returnStatus = Flags.RETURN_VALUE_STATUS_FUNCTION.get(f.flags)
        symbol.isStatic = Flags.IS_STATIC_FUNCTION.get(f.flags)
        symbol.stableNames = !Flags.IS_FUNCTION_WITH_NON_STABLE_PARAMETER_NAMES.get(f.flags)
        symbol.jvmOwner = owner?.jvmName ?: facade
        if (f.hasContract()) symbol.contracted = lazy(LazyThreadSafetyMode.PUBLICATION) { ContractLoader(table, symbol.contexts, symbol.params.map { it.type }, symbol.receiver) { scope.type(it) }.load(f.contract) }
        if (file != null) {
            val signature = JvmProtoBufUtil.getJvmMethodSignature(f, names, table)
            if (signature != null) {
                val desc = file.descriptor(signature.name, signature.desc)
                // The metadata of a value class does not say where the code of a generated member is.
                val held = if (owner?.value == true && signature.name in generated) file.methods.singleOrNull { it.name == signature.name + "-impl" } else null
                symbol.jvmName = held?.name ?: signature.name
                symbol.jvmDesc = held?.desc ?: desc
                symbol.body = file.name
                if (symbol.isInline && !library.inlines(file)) symbol.optIn = symbol.optIn + NEWER
                (held ?: file.method(signature.name, desc))?.let { m ->
                    annotate(symbol, m.annotations)
                    if (m.annotations.any { it.desc == static }) symbol.traits = Traits().also { it.static = true }
                    // An inline-only function is private in the class file. A call has no choice but to inline it.
                    symbol.inlineOnly = m.access and org.jetbrains.org.objectweb.asm.Opcodes.ACC_PRIVATE != 0
                }
            }
        } else {
            if (owner == null) symbol.intrinsic = symbol.name
            annotate(symbol, f.getExtension(BuiltInSerializerProtocol.functionAnnotation).map(::data))
            if (symbol.returnStatus == ProtoBuf.ReturnValueStatus.EXPLICITLY_IGNORABLE) symbol.notes = listOf(Note("kotlin/IgnorableReturnValue", true, emptyList()))
        }
        return symbol
    }

    private fun accessor(file: ClassFile, signature: JvmProtoBuf.JvmMethodSignature): Accessor {
        val name = names.getString(signature.name)
        return Accessor(name, file.descriptor(name, names.getString(signature.desc)))
    }

    fun property(p: ProtoBuf.Property, owner: KotlinClass?): PropertySymbol {
        val scope = scope(p.typeParameterList, owner?.scope, lenient = true)
        val symbol = PropertySymbol(names.getString(p.name))
        symbol.lacking = scope::lacking
        symbol.owner = owner
        symbol.origin = origin
        symbol.typeParams = scope.own
        symbol.receiver = p.receiverType(table)?.let { scope.type(it) }
        if (p.hasCompanionExtensionReceiverType() || p.hasCompanionExtensionReceiverTypeId()) symbol.hidden = true
        symbol.contextParams = p.contextParameterList.map { param(it, scope) }
        val type = p.returnType(table)
        symbol.infer { scope.type(type) }
        symbol.visibility = visibility(p.flags)
        symbol.modality = modality(p.flags)
        symbol.isVar = Flags.IS_VAR.get(p.flags)
        symbol.isConst = Flags.IS_CONST.get(p.flags)
        symbol.returnStatus = Flags.RETURN_VALUE_STATUS_PROPERTY.get(p.flags)
        symbol.isLateinit = Flags.IS_LATEINIT.get(p.flags)
        symbol.isStatic = Flags.IS_STATIC_PROPERTY.get(p.flags)
        symbol.delegated = Flags.IS_DELEGATED.get(p.flags)
        symbol.setterVisibility = if (p.hasSetterFlags()) visibility(p.setterFlags) else symbol.visibility
        symbol.customGetter = p.hasGetterFlags() && Flags.IS_NOT_DEFAULT.get(p.getterFlags)
        if (p.hasSetterFlags() && Flags.IS_NOT_DEFAULT.get(p.setterFlags)) symbol.customSetter = if (p.hasSetterValueParameter()) names.getString(p.setterValueParameter.name) else "value"
        if (p.hasGetterContract()) symbol.contracted = lazy(LazyThreadSafetyMode.PUBLICATION) { ContractLoader(table, symbol.contexts, symbol.contextParams.map { it.type }, symbol.receiver) { scope.type(it) }.load(p.getterContract) }
        symbol.jvmOwner = owner?.jvmName ?: facade
        if (file == null) {
            annotate(symbol, p.getExtension(BuiltInSerializerProtocol.propertyAnnotation).map(::data))
            symbol.getter = Accessor(builtinGetter(symbol.name, owner?.id), null)
            if (p.hasExtension(BuiltInSerializerProtocol.compileTimeValue)) {
                val value = p.getExtension(BuiltInSerializerProtocol.compileTimeValue)
                symbol.constant = when (value.type) {
                    ProtoBuf.Annotation.Argument.Value.Type.INT -> value.intValue.toInt()
                    ProtoBuf.Annotation.Argument.Value.Type.LONG -> value.intValue
                    ProtoBuf.Annotation.Argument.Value.Type.SHORT -> value.intValue.toShort()
                    ProtoBuf.Annotation.Argument.Value.Type.BYTE -> value.intValue.toByte()
                    ProtoBuf.Annotation.Argument.Value.Type.CHAR -> value.intValue.toInt().toChar()
                    ProtoBuf.Annotation.Argument.Value.Type.FLOAT -> value.floatValue
                    ProtoBuf.Annotation.Argument.Value.Type.DOUBLE -> value.doubleValue
                    else -> null
                }
            }
            return symbol
        }
        val signature = p.getExtension(JvmProtoBuf.propertySignature)
        if (signature.hasGetter()) {
            val getter = accessor(file, signature.getter)
            symbol.getter = getter
            file.method(getter.name, getter.desc!!)?.let {
                symbol.isInline = Flags.IS_INLINE_ACCESSOR.get(p.getterFlags)
                symbol.inlineOnly = it.access and org.jetbrains.org.objectweb.asm.Opcodes.ACC_PRIVATE != 0
                symbol.body = file.name
            }
        }
        if (signature.hasSetter()) symbol.setter = accessor(file, signature.setter)
        for (a in listOfNotNull(symbol.getter, symbol.setter)) a.optIn = file.method(a.base, a.desc!!)?.annotations?.let(::optIn).orEmpty()
        if (!library.inlines(file)) {
            if (symbol.isInline) symbol.getter!!.let { it.optIn += NEWER }
            if (p.hasSetterFlags() && Flags.IS_INLINE_ACCESSOR.get(p.setterFlags)) symbol.setter?.let { it.optIn += NEWER }
        }
        val own = if (signature.hasSyntheticMethod()) file.method(names.getString(signature.syntheticMethod.name), names.getString(signature.syntheticMethod.desc)) else null
        if (own != null) annotate(symbol, own.annotations)
        if (owner?.isObject == true) for (a in listOfNotNull(symbol.getter, symbol.setter))
            if ((own?.annotations.orEmpty() + file.method(a.base, a.desc!!)?.annotations.orEmpty()).any { it.desc == static }) a.traits = Traits().also { it.static = true }
        val field = JvmProtoBufUtil.getJvmFieldSignature(p, names, table)
        if (field != null) {
            symbol.fieldName = field.name
            symbol.fieldDesc = file.fields.find { it.name == field.name && moved(field.desc, it.desc) }?.desc ?: field.desc
            symbol.hasField = true
            // The fields of a companion are static fields of the class around it. An interface only has some of them.
            val moved = owner != null && owner.companionObject && (!owner.outer!!.isInterface || JvmProtoBufUtil.isMovedFromInterfaceCompanion(p))
            symbol.fieldOwner = if (moved) owner.outer!!.jvmName else symbol.jvmOwner
            symbol.fieldStatic = owner == null || owner.isObject
            if (symbol.isConst) {
                val holder = if (moved) library.classFile(symbol.fieldOwner) else file
                // The parts of a multifile class leave their constants to the class.
                val value = (holder?.fields?.find { it.name == field.name } ?: if (owner == null) library.classFile(symbol.jvmOwner)?.fields?.find { it.name == field.name } else null)?.value
                symbol.constant = when {
                    value is Int && field.desc == "Z" -> value != 0
                    value is Int && field.desc == "C" -> value.toChar()
                    value is Int && field.desc == "B" -> value.toByte()
                    value is Int && field.desc == "S" -> value.toShort()
                    else -> value
                }
            }
        }
        return symbol
    }

    fun constructor(c: ProtoBuf.Constructor, owner: KotlinClass): FunctionSymbol {
        val symbol = FunctionSymbol("<init>")
        symbol.owner = owner
        symbol.origin = origin
        symbol.isConstructor = true
        symbol.primary = !Flags.IS_SECONDARY.get(c.flags)
        symbol.params = c.valueParameterList.map { param(it, owner.scope) }
        symbol.result = owner.self
        symbol.visibility = visibility(c.flags)
        symbol.jvmOwner = owner.jvmName
        if (file != null) {
            val signature = JvmProtoBufUtil.getJvmConstructorSignature(c, names, table)
            symbol.jvmDesc = signature?.let { file.descriptor("<init>", it.desc) }
            symbol.jvmDesc?.let { file.method("<init>", it) }?.let { annotate(symbol, it.annotations) }
        } else annotate(symbol, c.getExtension(BuiltInSerializerProtocol.constructorAnnotation).map(::data))
        return symbol
    }
}

/** The JVM name of a property that a builtin class declares and a Java class implements. */
internal fun builtinGetter(name: String, owner: String?): String = when {
    name == "size" || name == "length" || owner == "kotlin/Enum" -> name
    owner != null && owner.startsWith("kotlin/collections/") && name == "values" -> name
    name == "keys" -> "keySet"
    name == "entries" -> "entrySet"
    else -> JvmAbi.getterName(name)
}

/** Stands in a signature for a class that the class path lacks, or for a function type with too many parameters. Nothing that the program has is a value of it. */
private class AbsentClass(id: String, arity: Int) : ClassSymbol(id, Origin.KOTLIN) {
    override val kind get() = ClassKind.CLASS
    override val modality get() = Modality.FINAL
    override val visibility get() = Visibility.PUBLIC
    override val outer: ClassSymbol? get() = null
    override val params: List<TypeParam> = List(arity) { TypeParam("T$it", Variance.INV).also { p -> p.bounds = listOf(Builtins.anyOrNull) } }
    override val supertypes: List<ClassType> get() = emptyList()
    override val constructors: List<FunctionSymbol> get() = emptyList()
    override fun functions(name: String): List<FunctionSymbol> = emptyList()
    override fun properties(name: String): List<PropertySymbol> = emptyList()
    override fun nested(name: String): ClassSymbol? = null
    override val companion: ClassSymbol? get() = null
    override val memberNames: Set<String> get() = emptySet()
    override val jvmName: String get() = id.replace('.', '$')
}

class KotlinClass(id: String, private val source: ProtoSource, private val proto: ProtoBuf.Class, private val library: Library, optional: Boolean = false) :
    ClassSymbol(id, source.origin) {
    override val outer: ClassSymbol? by lazy(LazyThreadSafetyMode.PUBLICATION) {
        if ('.' in id.substringAfterLast('/')) library.classOrNull(id.substringBeforeLast('.')) else null
    }
    override val kind: ClassKind = when (Flags.CLASS_KIND.get(proto.flags)!!) {
        ProtoBuf.Class.Kind.INTERFACE -> ClassKind.INTERFACE
        ProtoBuf.Class.Kind.ENUM_CLASS -> ClassKind.ENUM
        ProtoBuf.Class.Kind.ENUM_ENTRY -> ClassKind.ENUM_ENTRY
        ProtoBuf.Class.Kind.ANNOTATION_CLASS -> ClassKind.ANNOTATION
        ProtoBuf.Class.Kind.OBJECT, ProtoBuf.Class.Kind.COMPANION_OBJECT -> ClassKind.OBJECT
        else -> ClassKind.CLASS
    }
    override val companionObject = Flags.CLASS_KIND.get(proto.flags) == ProtoBuf.Class.Kind.COMPANION_OBJECT
    override val optionalTargets: Set<String>? = if (optional) source.targets(proto) ?: defaultTargets else null
    override val modality = source.modality(proto.flags)
    override val visibility = source.visibility(proto.flags)
    override val inner = Flags.IS_INNER.get(proto.flags)
    override val data = Flags.IS_DATA.get(proto.flags)
    override val value = Flags.IS_VALUE_CLASS.get(proto.flags)
    override val functional = Flags.IS_FUN_INTERFACE.get(proto.flags)
    override val restrictsSuspension: Boolean get() = source.restrictsSuspension
    override val ownScopeMarkers: List<String> by lazy(LazyThreadSafetyMode.PUBLICATION) { source.scopeMarkers(source.classAnnotations(proto)) }
    override val published: Boolean by lazy(LazyThreadSafetyMode.PUBLICATION) { visibility == Visibility.INTERNAL && source.classAnnotations(proto).any { it.desc == "Lkotlin/PublishedApi;" } }
    override val optIn: List<String> by lazy(LazyThreadSafetyMode.PUBLICATION) { source.optIn(source.classAnnotations(proto)) + outer?.optIn.orEmpty() }
    override val subclassOptIn: List<String> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        library.subclassMarkers(source.classAnnotations(proto))
    }
    override val jvmName: String = if (origin == Origin.BUILTIN) {
        val mapped = JavaToKotlinClassMap.mapKotlinToJava(FqNameUnsafe(id.replace('/', '.')))
        mapped?.let { library.idOf(it).replace('.', '$') } ?: id.replace('.', '$')
    } else source.file?.name ?: id.replace('.', '$')

    /** The names of the members that only code of the Compose plugin can use. */
    private val composed: Set<String> = if (!library.composes) emptySet() else {
        if (proto.supertypes(source.table).any(source::composes) || proto.typeParameterList.any(source::composes)) decline("composable code: $id")
        (proto.functionList.filter(source::composes).map { it.name } + proto.propertyList.filter(source::composes).map { it.name }).mapTo(HashSet()) { source.names.getString(it) } +
            if (proto.constructorList.any(source::composes)) setOf("<init>") else emptySet()
    }

    private fun checkUse(name: String) { if (composed.isNotEmpty() && name in composed) decline("composable code: $name of $id") }

    internal val scope: ProtoSource.Scope by lazy(LazyThreadSafetyMode.PUBLICATION) {
        source.scope(proto.typeParameterList, if (inner) (outer as KotlinClass).scope else null)
    }
    override val params: List<TypeParam> by lazy(LazyThreadSafetyMode.PUBLICATION) { if (inner) scope.own + outer!!.params else scope.own }
    override val parameterCount: Int get() = proto.typeParameterCount + if (inner) outer!!.parameterCount else 0
    override val supertypes: List<ClassType> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        val list = proto.supertypes(source.table).mapTo(ArrayList()) { scope.type(it) as ClassType }
        // Java makes some builtin classes serializable, which their Kotlin declaration does not say.
        if (origin == Origin.BUILTIN && JvmBuiltInsSignatures.isSerializableInJava(FqNameUnsafe(id.replace('/', '.')))) library.classOrNull("java/io/Serializable")?.let { list.add(it.plain(false)) }
        if (isArray(this)) library.classOrNull("kotlin/Cloneable")?.let { list.add(it.plain(false)) }
        list.ifEmpty { if (id == "kotlin/Any" || id == "kotlin/Nothing") emptyList() else listOf(Builtins.any) }
    }
    override val constructors: List<FunctionSymbol> by lazy(LazyThreadSafetyMode.PUBLICATION) { checkUse("<init>"); proto.constructorList.map { source.constructor(it, this) } }
    private val functions: Map<String, List<FunctionSymbol>> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        val declared = proto.functionList.map { source.function(it, this) }
        if (data) shareMarkers(declared)
        (if (isArray(this)) declared + copying() else declared).groupBy { it.name }
    }
    private val properties: Map<String, List<PropertySymbol>> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        proto.propertyList.map { source.property(it, this) }.groupBy { it.name }
    }

    /** Who reads a property through its component needs the same opt-in. */
    private fun shareMarkers(functions: List<FunctionSymbol>) {
        val primary = proto.constructorList.firstOrNull { !Flags.IS_SECONDARY.get(it.flags) } ?: return
        for ((i, p) in primary.valueParameterList.withIndex()) {
            val markers = properties[source.names.getString(p.name)]?.singleOrNull { it.receiver == null }?.optIn.orEmpty() - FORBIDDEN
            if (markers.isNotEmpty()) functions.find { it.name == "component${i + 1}" && it.params.isEmpty() && it.receiver == null }?.let { it.optIn += markers }
        }
    }

    /** The `clone` of an array, which its declaration leaves out. */
    private fun copying() = FunctionSymbol("clone").also {
        it.owner = this
        it.origin = origin
        it.isOverride = true
        it.result = self
        it.jvmDesc = "()Ljava/lang/Object;"
    }

    /** JDK methods a mapped class has beyond its Kotlin declaration, such as `List.stream`. */
    private val platform: JavaClass? by lazy(LazyThreadSafetyMode.PUBLICATION) {
        if (origin != Origin.BUILTIN || id in primitives || !jvmName.startsWith("java/")) null
        else library.classFile(jvmName)?.let { JavaClass(jvmName.replace('$', '.'), it, library) }
    }

    override fun functions(name: String): List<FunctionSymbol> {
        checkUse(name)
        return functions[name] ?: platform?.mappedFunctions(name, this).orEmpty()
    }
    internal fun platformFunctions(name: String): List<FunctionSymbol> = platform?.mappedFunctions(name, this, all = true).orEmpty()
    override fun properties(name: String): List<PropertySymbol> {
        checkUse(name)
        return properties[name].orEmpty()
    }
    private val nestedNames = proto.nestedClassNameList.mapTo(HashSet()) { source.names.getString(it) }
    private val entryNames = proto.enumEntryList.map { source.names.getString(it.name) }
    override fun nested(name: String): ClassSymbol? = if (name in nestedNames) library.classOrNull("$id.$name") else null
    private val aliases: Map<String, AliasSymbol> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        proto.typeAliasList.associate { a ->
            val name = source.names.getString(a.name)
            val inner = source.scope(a.typeParameterList, scope)
            name to AliasSymbol("$id.$name", inner.own) { source.aliased(a.expandedType(source.table), inner) }
                .also { it.owner = this; it.needs = { source.optIn(a) }; it.marks = { source.scopeMarkers(a) }; it.visibility = source.visibility(a.flags) }
        }
    }
    override fun alias(name: String): AliasSymbol? = if (proto.typeAliasCount == 0) null else aliases[name]
    override val companion: ClassSymbol? get() = if (proto.hasCompanionObjectName()) nested(source.names.getString(proto.companionObjectName)) else null

    /** Leaves out the composable members that a class below this one has without any code for them. */
    override val memberNames: Set<String> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        val all = functions.keys + properties.keys
        if (composed.isEmpty() || isInterface) all
        else all - composed.filterTo(HashSet()) { n -> functions[n].orEmpty().none { it.modality == Modality.ABSTRACT } && properties[n].orEmpty().none { it.modality == Modality.ABSTRACT } }
    }
    override val entries: List<PropertySymbol> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        entryNames.map { entry ->
            PropertySymbol(entry).also {
                it.owner = this
                it.origin = origin
                it.type = self
                it.isStatic = true
                it.hasField = true
                it.fieldStatic = true
                it.fieldName = entry
                it.fieldDesc = "L$jvmName;"
                it.fieldOwner = jvmName
                it.jvmOwner = jvmName
                it.enumEntry = this
                val notes = source.file?.fields?.find { f -> f.name == entry }?.annotations.orEmpty()
                // Until a later version, K2 only warns about a deprecated entry of a library.
                source.annotate(it, if (library.progressive) notes else notes.filter { n -> !n.name.startsWith("kotlin/Deprecated") })
            }
        }
    }
    override fun staticFunctions(name: String): List<FunctionSymbol> = if (kind != ClassKind.ENUM) emptyList() else enumFunctions.filter { it.name == name }

    /** `values` and `valueOf`, which the metadata leaves out. */
    private val enumFunctions: List<FunctionSymbol> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        listOf(enumFunction("values", Builtins.array(self), emptyList(), "()[L$jvmName;"), enumFunction("valueOf", self, listOf(Param("value", Builtins.string)), "(Ljava/lang/String;)L$jvmName;"))
    }

    private fun enumFunction(name: String, result: Type, params: List<Param>, desc: String) = FunctionSymbol(name).also {
        it.owner = this
        it.origin = origin
        it.result = result
        it.params = params
        it.isStatic = true
        it.jvmOwner = jvmName
        it.jvmDesc = desc
    }

    override fun staticProperties(name: String): List<PropertySymbol> =
        if (name in entryNames) entries.filter { it.name == name } else if (name == "entries") listOfNotNull(allEntries) else emptyList()

    /** The list of the constants of an enum class. */
    private val allEntries: PropertySymbol? by lazy(LazyThreadSafetyMode.PUBLICATION) {
        if (kind != ClassKind.ENUM) null
        else if (!Flags.HAS_ENUM_ENTRIES.get(proto.flags)) entryList(this, library)
        else if (source.file?.method("getEntries", "()Lkotlin/enums/EnumEntries;") == null) null
        else entryList(this, library).also {
            it.isEntryList = false
            it.getter = Accessor("getEntries", "()Lkotlin/enums/EnumEntries;")
        }
    }
    override val sealedInheritors: List<ClassSymbol>? by lazy(LazyThreadSafetyMode.PUBLICATION) {
        if (modality != Modality.SEALED) null
        else proto.sealedSubclassFqNameList.map { library.classOrNull(source.names.getQualifiedClassName(it)) ?: decline("missing sealed subclass") }
    }
    private val held: Param? by lazy(LazyThreadSafetyMode.PUBLICATION) {
        if (!value) null else constructors.first { it.primary }.params.singleOrNull() ?: decline("value class with several fields")
    }
    override val underlying: Type? get() = held?.type
    override val underlyingName: String? get() = held?.name
}

/** The most parameters of a function type. The arguments of a call have to leave room for the receiver. */
internal const val MOST_INPUTS = 250

/** `FunctionN`, `KFunctionN`, `SuspendFunctionN` and `KSuspendFunctionN`, which have no declaration. */
class FunctionClass(id: String, val arity: Int, private val family: Int, private val library: Library) : ClassSymbol(id, Origin.BUILTIN) {
    val suspends get() = family >= 2

    /** Whether it is the type of a reference to a function. */
    val reflective get() = family == 1 || family == 3

    /** How many parameters the JVM method has. */
    val inputs get() = if (suspends) arity + 1 else arity

    /** The JVM has one interface for all function types with more parameters than this. Its method takes them in an array. */
    val packs get() = inputs > 22
    private val plainName get() = "kotlin/jvm/functions/Function" + if (packs) "N" else "$inputs"
    override val kind get() = ClassKind.INTERFACE
    override val modality get() = Modality.ABSTRACT
    override val visibility get() = Visibility.PUBLIC
    override val outer: ClassSymbol? get() = null
    override val params: List<TypeParam> = List(arity) { TypeParam("P${it + 1}", Variance.IN) } + TypeParam("R", Variance.OUT)
    override val supertypes: List<ClassType> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        val result = Arg(Variance.INV, params.last().type)
        when (family) {
            1, 3 -> listOf(
                ClassType(library.classOrNull("kotlin/reflect/KFunction")!!, listOf(result), false),
                ClassType(library.classOrNull((if (suspends) "kotlin/coroutines/SuspendFunction" else "kotlin/Function") + arity)!!, params.map { Arg(Variance.INV, it.type) }, false),
            )
            else -> listOf(ClassType(library.classOrNull("kotlin/Function")!!, listOf(result), false))
        }
    }
    override val constructors: List<FunctionSymbol> get() = emptyList()
    private val invoke = FunctionSymbol("invoke").also { f ->
        f.owner = this
        f.origin = Origin.BUILTIN
        f.modality = Modality.ABSTRACT
        f.isOperator = true
        f.returnStatus = ProtoBuf.ReturnValueStatus.MUST_USE
        f.stableNames = false
        f.isSuspend = suspends
        f.params = params.dropLast(1).map { Param(it.name.lowercase(), it.type) }
        f.result = params.last().type
    }

    init {
        for (p in params) p.bounds = listOf(Builtins.anyOrNull)
        invoke.jvmOwner = plainName
    }

    /** The same function type without what only a reference has. */
    fun simple(t: ClassType): ClassType = if (!reflective) t else ClassType(library.classOrNull((if (suspends) "kotlin/coroutines/SuspendFunction" else "kotlin/Function") + arity)!!, t.args, t.nullable, t.ext, contexts = t.contexts)

    /** The function type behind a suspend function type: one more parameter for the continuation, and a result that can say that the call has suspended. */
    fun plain(t: ClassType): ClassType {
        val continuation = ClassType(library.classOrNull("kotlin/coroutines/Continuation")!!, listOf(t.args.last()), false)
        return ClassType(library.classOrNull("kotlin/Function$inputs")!!, t.args.dropLast(1) + Arg(Variance.INV, continuation) + Arg(Variance.INV, Builtins.anyOrNull), t.nullable, t.ext, contexts = t.contexts)
    }

    override fun functions(name: String): List<FunctionSymbol> = if (name == "invoke" && !reflective) listOf(invoke) else emptyList()
    override fun properties(name: String): List<PropertySymbol> = emptyList()
    override fun nested(name: String): ClassSymbol? = null
    override val companion: ClassSymbol? get() = null
    override val memberNames: Set<String> get() = setOf("invoke")
    override val jvmName: String get() = if (reflective) "kotlin/reflect/KFunction" else plainName
}

/** The property `entries` of the enum class [c]. */
internal fun entryList(c: ClassSymbol, library: Library): PropertySymbol = PropertySymbol("entries").also {
    it.owner = c
    it.origin = c.origin
    it.type = ClassType(library.classOrNull("kotlin/enums/EnumEntries") ?: decline("missing class kotlin/enums/EnumEntries"), listOf(Arg(Variance.INV, c.self)), false)
    it.isStatic = true
    it.isEntryList = true
    it.jvmOwner = c.jvmName
}
