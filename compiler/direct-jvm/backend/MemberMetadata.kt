import org.jetbrains.kotlin.metadata.ProtoBuf
import org.jetbrains.kotlin.metadata.deserialization.Flags
import org.jetbrains.kotlin.metadata.jvm.JvmProtoBuf
import org.jetbrains.kotlin.metadata.jvm.deserialization.JvmProtoBufUtil
import org.jetbrains.kotlin.metadata.jvm.serialization.JvmStringTable
import org.jetbrains.org.objectweb.asm.ClassWriter

/** Append declarations in source order. The Kotlin type in the protobuf
 * survives erasure even if the JVM stores only its underlying representation. */
internal class MemberMetadata(key: String, kind: ProtoBuf.Class.Kind, private val value: Boolean,
                              private val variables: List<Ty> = emptyList(),
                              private val captured: Int = 0) {
    private val strings = JvmStringTable()
    private val klass = ProtoBuf.Class.newBuilder()
    private fun id(name: String) = strings.getStringIndex(name)
    private fun classifier(key: String) = strings.getQualifiedClassNameIndex(key,false)
    private fun type(t: Ty): ProtoBuf.Type {
        val b = ProtoBuf.Type.newBuilder()
        if (t.variable) {
            val position = variables.indexOf(t.parameter())
            if (position >= 0) b.typeParameter = position else b.typeParameterName = id(t.key)
        } else b.className = classifier(t.key)
        for (arg in t.args) b.addArgument(ProtoBuf.Type.Argument.newBuilder().setType(type(arg)))
        if (t.nullable) b.nullable = true
        return b.build()
    }
    private fun method(name: String, desc: String) = JvmProtoBuf.JvmMethodSignature.newBuilder()
        .setName(id(name)).setDesc(id(desc)).build()
    private fun param(p: Parameter) = ProtoBuf.ValueParameter.newBuilder().setName(id(p.name)).setType(type(p.type))

    init {
        if (kind != ProtoBuf.Class.Kind.CLASS || value)
            klass.flags = Flags.VISIBILITY.toFlags(ProtoBuf.Visibility.PUBLIC) or Flags.CLASS_KIND.toFlags(kind) or
            Flags.IS_VALUE_CLASS.toFlags(value) or Flags.HAS_ANNOTATIONS.toFlags(value)
        klass.fqName = classifier(key)
        for ((i,v) in variables.withIndex()) klass.addTypeParameter(parameter(v,i))
        klass.addSupertype(type(anyType))
    }

    private fun parameter(t: Ty, i: Int) = ProtoBuf.TypeParameter.newBuilder()
        .setId(i).setName(id(t.key)).addUpperBound(type(anyType))

    fun constructor(d: Def, secondary: Boolean) {
        val c = ProtoBuf.Constructor.newBuilder()
        if (secondary || d.restricted) {
            val visibility = if (d.restricted) ProtoBuf.Visibility.PRIVATE else ProtoBuf.Visibility.PUBLIC
            c.flags = Flags.VISIBILITY.toFlags(visibility) or Flags.IS_SECONDARY.toFlags(secondary)
        }
        for (p in d.params) c.addValueParameter(param(p))
        c.setExtension(JvmProtoBuf.constructorSignature,method("<init>",constructorDescriptor(d.params)))
        klass.addConstructor(c)
    }

    fun privateField(p: Parameter) {
        val signature = JvmProtoBuf.JvmPropertySignature.newBuilder().setField(JvmProtoBuf.JvmFieldSignature.getDefaultInstance())
        val field = ProtoBuf.Property.newBuilder().setName(id(p.name)).setReturnType(type(p.type))
        field.flags = Flags.VISIBILITY.toFlags(ProtoBuf.Visibility.PRIVATE) or Flags.HAS_GETTER.toFlags(true)
        field.setExtension(JvmProtoBuf.propertySignature,signature.build())
        klass.addProperty(field)
    }

    fun companion() {
        klass.companionObjectName = id("Companion")
        klass.addNestedClassName(id("Companion"))
    }

    fun constructor(field: Parameter?) {
        val c = ProtoBuf.Constructor.newBuilder().setFlags(Flags.VISIBILITY.toFlags(ProtoBuf.Visibility.PRIVATE))
        if (field != null) {
            c.addValueParameter(param(field))
            klass.inlineClassUnderlyingPropertyName = id(field.name)
            c.setExtension(JvmProtoBuf.constructorSignature,method("constructor-impl","($STRING)$STRING"))
        } else c.setExtension(JvmProtoBuf.constructorSignature,method("<init>","()V"))
        klass.addConstructor(c)
    }

    fun property(name: String, t: Ty, getter: String, desc: String, backing: Boolean, unboxed: Boolean, constant: Boolean = false) {
        val p = ProtoBuf.Property.newBuilder().setName(id(name)).setReturnType(type(t))
        if (constant) p.flags = p.flags or Flags.HAS_CONSTANT.toFlags(true)
        val sig = JvmProtoBuf.JvmPropertySignature.newBuilder().setGetter(method(getter,desc))
        if (backing) {
            val f = JvmProtoBuf.JvmFieldSignature.newBuilder()
            if (unboxed) f.desc = id(desc.substringAfter(')'))
            sig.field = f.build()
        } else p.getterFlags = Flags.VISIBILITY.toFlags(ProtoBuf.Visibility.PUBLIC) or Flags.IS_NOT_DEFAULT.toFlags(true)
        p.setExtension(JvmProtoBuf.propertySignature,sig.build())
        klass.addProperty(p)
    }

    fun function(name: String, result: Ty, args: List<Parameter>, binary: String, desc: String,
                 override: Boolean = false, operator: Boolean = false, synthetic: Boolean = false,
                 parameters: Set<Ty> = emptySet()) {
        val f = ProtoBuf.Function.newBuilder().setName(id(name)).setReturnType(type(result))
        for ((i,v) in parameters.withIndex()) f.addTypeParameter(parameter(v,captured+variables.size+i))
        args.forEach { f.addValueParameter(param(it)) }
        if (override || operator) {
            var flags = Flags.VISIBILITY.toFlags(ProtoBuf.Visibility.PUBLIC) or Flags.IS_OPERATOR.toFlags(operator)
            if (override) flags = flags or Flags.MODALITY.toFlags(ProtoBuf.Modality.OPEN) or Flags.RETURN_VALUE_STATUS_FUNCTION.toFlags(ProtoBuf.ReturnValueStatus.MUST_USE)
            if (synthetic) flags = flags or Flags.MEMBER_KIND.toFlags(ProtoBuf.MemberKind.SYNTHESIZED)
            f.flags = flags
        }
        if (name != binary) f.setExtension(JvmProtoBuf.methodSignature,method(binary,desc))
        else if (result.variable || args.any { it.type.variable })
            f.setExtension(JvmProtoBuf.methodSignature,JvmProtoBuf.JvmMethodSignature.newBuilder().setDesc(id(desc)).build())
        klass.addFunction(f)
    }

    fun write(writer: ClassWriter, module: String) {
        if (value) companion()
        if (module != "main") klass.setExtension(JvmProtoBuf.classModuleName,id(module))
        if (value) {
            writer.visitAnnotation("Lkotlin/jvm/JvmInline;",true).visitEnd()
            klass.addAnnotation(ProtoBuf.Annotation.newBuilder().setId(classifier("kotlin/jvm/JvmInline")))
        }
        metadataAnnotation(writer,1,JvmProtoBufUtil.writeData(klass.build(),strings),strings)
    }
}
