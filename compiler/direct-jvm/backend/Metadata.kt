import org.jetbrains.kotlin.metadata.ProtoBuf
import org.jetbrains.kotlin.metadata.deserialization.MetadataVersion
import org.jetbrains.kotlin.metadata.deserialization.Flags
import org.jetbrains.kotlin.metadata.jvm.JvmModuleProtoBuf
import org.jetbrains.kotlin.metadata.jvm.JvmProtoBuf
import org.jetbrains.kotlin.metadata.jvm.deserialization.JvmProtoBufUtil
import org.jetbrains.kotlin.metadata.jvm.deserialization.PackageParts
import org.jetbrains.kotlin.metadata.jvm.deserialization.serializeToByteArray
import org.jetbrains.kotlin.metadata.jvm.serialization.JvmStringTable
import org.jetbrains.org.objectweb.asm.ClassWriter

/** Kotlin declarations and descriptors are both derived from the checked definitions. */
internal class FileMetadata {
    private val strings = JvmStringTable()
    private val pack = ProtoBuf.Package.newBuilder()

    private fun type(t: Ty, variables: List<Ty>): ProtoBuf.Type {
        admit(!t.invalid)
        val result = ProtoBuf.Type.newBuilder()
        if (t.variable) {
            admit(t.parameter() in variables)
            result.typeParameterName = strings.getStringIndex(t.key)
        }
        else result.className = strings.getQualifiedClassNameIndex(t.key, false)
        for (arg in t.args) result.addArgument(ProtoBuf.Type.Argument.newBuilder().setType(type(arg,variables)))
        if (t.nullable) result.nullable = true
        return result.build()
    }

    fun add(d: Def, descriptor: String, binary: String) {
        val variables = d.vars.keys.toList()
        val function = ProtoBuf.Function.newBuilder()
        function.name = strings.getStringIndex(d.name)
        function.returnType = type(d.type, variables)
        d.ext?.let { function.receiverType = type(it,variables) }
        for ((i, key) in variables.withIndex()) {
            val p = ProtoBuf.TypeParameter.newBuilder()
            p.id = i
            p.name = strings.getStringIndex(key.key)
            val limit = d.vars.getValue(key)
            if (limit != anyType.optional()) p.addUpperBound(type(limit, variables))
            function.addTypeParameter(p)
        }
        for (p in d.params) {
            val v = ProtoBuf.ValueParameter.newBuilder()
            v.name = strings.getStringIndex(p.name)
            v.type = type(p.type, variables)
            function.addValueParameter(v)
        }
        if (binary != d.name) {
            val signature = JvmProtoBuf.JvmMethodSignature.newBuilder().setName(strings.getStringIndex(binary))
                .setDesc(strings.getStringIndex(descriptor)).build()
            function.setExtension(JvmProtoBuf.methodSignature,signature)
        } else if (d.type.variable || d.params.any { it.type.variable }) {
            val signature = JvmProtoBuf.JvmMethodSignature.newBuilder().setDesc(strings.getStringIndex(descriptor))
            function.setExtension(JvmProtoBuf.methodSignature, signature.build())
        }
        pack.addFunction(function)
    }

    fun constant(name: String) {
        val signature = JvmProtoBuf.JvmPropertySignature.newBuilder().setField(JvmProtoBuf.JvmFieldSignature.getDefaultInstance())
        val field = ProtoBuf.Property.newBuilder().setName(strings.getStringIndex(name)).setReturnType(type(stringType,emptyList()))
        field.flags = Flags.VISIBILITY.toFlags(ProtoBuf.Visibility.PUBLIC) or Flags.HAS_GETTER.toFlags(true) or
            Flags.IS_CONST.toFlags(true) or Flags.HAS_CONSTANT.toFlags(true)
        field.setExtension(JvmProtoBuf.propertySignature,signature.build())
        pack.addProperty(field)
    }

    fun write(writer: ClassWriter, module: String) {
        if (module != "main") pack.setExtension(JvmProtoBuf.packageModuleName, strings.getStringIndex(module))
        val data = JvmProtoBufUtil.writeData(pack.build(), strings)
        metadataAnnotation(writer,2,data,strings)
    }
}

internal fun moduleInfo(owners: Collection<String>): ByteArray {
    val builder = JvmModuleProtoBuf.Module.newBuilder()
    builder.setStringTable(ProtoBuf.StringTable.getDefaultInstance())
    builder.setQualifiedNameTable(ProtoBuf.QualifiedNameTable.getDefaultInstance())
    for ((pack, names) in owners.groupBy { it.substringBeforeLast('/', "").replace('/','.') }.toSortedMap()) {
        val parts = PackageParts(pack)
        names.sorted().forEach { parts.addPart(it, null) }
        parts.addTo(builder)
    }
    return builder.build().serializeToByteArray(MetadataVersion.INSTANCE, 0)
}

internal fun metadataAnnotation(writer: ClassWriter, kind: Int, data: Array<String>, strings: JvmStringTable) {
    val annotation = writer.visitAnnotation("Lkotlin/Metadata;", true)
    annotation.visit("mv", intArrayOf(2, 5, 0))
    annotation.visit("k", kind)
    annotation.visit("xi", 50)
    fun array(name: String, values: Iterable<String>) {
        val out = annotation.visitArray(name)
        for (s in values) out.visit(null, s)
        out.visitEnd()
    }
    array("d1", data.asIterable())
    array("d2", strings.strings)
    annotation.visitEnd()
}
