import org.jetbrains.kotlin.metadata.ProtoBuf
import org.jetbrains.kotlin.metadata.deserialization.Flags
import org.jetbrains.kotlin.metadata.jvm.JvmProtoBuf
import org.jetbrains.kotlin.metadata.jvm.deserialization.JvmProtoBufUtil
import org.jetbrains.kotlin.metadata.jvm.serialization.JvmStringTable
import org.jetbrains.org.objectweb.asm.ClassWriter

/** Append declarations in source order. The Kotlin type in the protobuf
 * survives erasure even if the JVM stores only its underlying representation. */
internal class MemberMetadata(key: String, kind: ProtoBuf.Class.Kind, private val value: Boolean) {
    private val strings = JvmStringTable()
    private val klass = ProtoBuf.Class.newBuilder()
    private fun id(name: String) = strings.getStringIndex(name)
    private fun classifier(key: String) = strings.getQualifiedClassNameIndex(key,false)
    private fun type(t: Ty): ProtoBuf.Type {
        val b = ProtoBuf.Type.newBuilder().setClassName(classifier(t.key))
        for (arg in t.args) b.addArgument(ProtoBuf.Type.Argument.newBuilder().setType(type(arg)))
        if (t.nullable) b.nullable = true
        return b.build()
    }
    private fun method(name: String, desc: String) = JvmProtoBuf.JvmMethodSignature.newBuilder()
        .setName(id(name)).setDesc(id(desc)).build()
    private fun param(p: Parameter) = ProtoBuf.ValueParameter.newBuilder().setName(id(p.name)).setType(type(p.type))

    init {
        klass.flags = Flags.VISIBILITY.toFlags(ProtoBuf.Visibility.PUBLIC) or Flags.CLASS_KIND.toFlags(kind) or
            Flags.IS_VALUE_CLASS.toFlags(value) or Flags.HAS_ANNOTATIONS.toFlags(value)
        klass.fqName = classifier(key)
        klass.addSupertype(type(anyType))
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
                 override: Boolean = false, operator: Boolean = false, synthetic: Boolean = false) {
        val f = ProtoBuf.Function.newBuilder().setName(id(name)).setReturnType(type(result))
        args.forEach { f.addValueParameter(param(it)) }
        if (override || operator) {
            var flags = Flags.VISIBILITY.toFlags(ProtoBuf.Visibility.PUBLIC) or Flags.IS_OPERATOR.toFlags(operator)
            if (override) flags = flags or Flags.MODALITY.toFlags(ProtoBuf.Modality.OPEN) or Flags.RETURN_VALUE_STATUS_FUNCTION.toFlags(ProtoBuf.ReturnValueStatus.MUST_USE)
            if (synthetic) flags = flags or Flags.MEMBER_KIND.toFlags(ProtoBuf.MemberKind.SYNTHESIZED)
            f.flags = flags
        }
        if (name != binary) f.setExtension(JvmProtoBuf.methodSignature,method(binary,desc))
        klass.addFunction(f)
    }

    fun write(writer: ClassWriter, module: String) {
        if (value) {
            klass.companionObjectName = id("Companion")
            klass.addNestedClassName(id("Companion"))
        }
        if (module != "main") klass.setExtension(JvmProtoBuf.classModuleName,id(module))
        if (value) {
            writer.visitAnnotation("Lkotlin/jvm/JvmInline;",true).visitEnd()
            klass.addAnnotation(ProtoBuf.Annotation.newBuilder().setId(classifier("kotlin/jvm/JvmInline")))
        }
        metadataAnnotation(writer,1,JvmProtoBufUtil.writeData(klass.build(),strings),strings)
    }
}
