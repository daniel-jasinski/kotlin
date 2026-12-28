import java.io.File
import org.jetbrains.kotlin.load.java.JvmAbi
import org.jetbrains.kotlin.metadata.ProtoBuf
import org.jetbrains.kotlin.metadata.deserialization.Flags
import org.jetbrains.kotlin.metadata.jvm.JvmProtoBuf
import org.jetbrains.kotlin.metadata.jvm.deserialization.JvmFlags
import org.jetbrains.kotlin.metadata.jvm.deserialization.JvmProtoBufUtil
import org.jetbrains.kotlin.metadata.jvm.serialization.JvmStringTable
import org.jetbrains.org.objectweb.asm.ClassWriter
import org.jetbrains.org.objectweb.asm.Opcodes.*

/** A read-only property interface or a sealed interface whose entire family is nested in it. */
internal class InterfaceFile(private val file: FileInfo, private val node: Int, private val contracts: InterfaceContracts) {
    private val t = file.t
    private val owner = file.classAt.getValue(node).key
    private val parameters = file.classAt.getValue(node).params
    private val parents = file.index.sources.getValue(owner).info.parents.map { it.key }
    private val body = t.child(node,"CLASS_BODY")
    private val sealed = t.mod(node) == "sealed"
    private val target = ClassWriter(0)
    private val strings = JvmStringTable()
    private val klass = ProtoBuf.Class.newBuilder()
    private val children = linkedMapOf<String,Int>()
    private val getters = hashSetOf<String>()

    private fun type(key: String) = ProtoBuf.Type.newBuilder().setClassName(strings.getQualifiedClassNameIndex(key,false))

    private fun property(node: Int) {
        val d = file.declarations.single { it.node == node }
        admit(d.home == owner && d.ext == null && d.kind == "V" && t.has(node,"val"))
        t.each(node) { admit(t.kind[it] in setOf("val","IDENTIFIER","COLON","TYPE_REFERENCE")) }
        val ty = d.type
        admit(ty.variable && ty in parameters && !ty.nullable || ty == intType || ty == bool || ty == Ty("kotlin/Char") || ty == stringType || ty == stringType.optional())
        val getter = JvmAbi.getterName(d.name)
        admit(identifiers.matches(d.name) && getter != "getClass" && getters.add(getter))
        val desc = "()"+jvmType(ty)
        val signatureType = if (ty.variable) "()T${ty.key};" else null
        val method = target.visitMethod(ACC_PUBLIC or ACC_ABSTRACT,getter,desc,signatureType,null)
        if (ty.key == stringType.key) {
            val annotation = if (ty.nullable) "Nullable" else "NotNull"
            method.visitAnnotation("Lorg/jetbrains/annotations/$annotation;",false).visitEnd()
        }
        method.visitEnd()
        val entry = ProtoBuf.Property.newBuilder().setName(strings.getStringIndex(d.name))
            .setReturnType(if (ty.variable) ProtoBuf.Type.newBuilder().setTypeParameter(parameters.indexOf(ty))
                else type(ty.key).apply { if (ty.nullable) nullable = true })
        entry.flags = Flags.VISIBILITY.toFlags(ProtoBuf.Visibility.PUBLIC) or Flags.MODALITY.toFlags(ProtoBuf.Modality.ABSTRACT) or
            Flags.HAS_GETTER.toFlags(true)
        val signature = JvmProtoBuf.JvmPropertySignature.newBuilder().setGetter(
            JvmProtoBuf.JvmMethodSignature.newBuilder().setName(strings.getStringIndex(getter)).setDesc(strings.getStringIndex(desc)))
        entry.setExtension(JvmProtoBuf.propertySignature,signature.build())
        klass.addProperty(entry)
    }

    private fun child(n: Int) {
        val info = file.classAt.getValue(n)
        val name = t.name(n)
        admit(identifiers.matches(name) && children.put(name,n) == null)
        admit(info.parents == listOf(Ty(owner)) && t.mod(n) == "data")
        val supers = t.child(n,"SUPER_TYPE_LIST")
        admit(t.raw(supers) == t.name(node) && t.has(supers,"SUPER_TYPE_ENTRY"))
        klass.addNestedClassName(strings.getStringIndex(name))
    }

    fun write(module: String, output: MutableMap<String,ByteArray>) {
        admit(identifiers.matches(t.name(node)) && (sealed || t.mod(node).isEmpty()))
        t.each(node) { admit(t.kind[it] in setOf("MODIFIER_LIST","interface","IDENTIFIER","CLASS_BODY","COLON","SUPER_TYPE_LIST","TYPE_PARAMETER_LIST")) }
        val vars = t.vars(node)
        admit(vars.size == parameters.distinctBy { it.key }.size)
        for (v in vars) admit(identifiers.matches(t.name(v)) && t.mod(v).isEmpty() && !t.has(v,"COLON"))
        admit(file.classAt.getValue(node).parents.all { it.args.isEmpty() })
        val signature = if (parameters.isEmpty()) null else
            parameters.joinToString("", "<", ">Ljava/lang/Object;") { "$it:Ljava/lang/Object;" } +
                parents.joinToString("") { "L$it;" }
        target.visit(69,ACC_PUBLIC or ACC_INTERFACE or ACC_ABSTRACT,owner,signature,"java/lang/Object",parents.toTypedArray())
        val modality = if (sealed) ProtoBuf.Modality.SEALED else ProtoBuf.Modality.ABSTRACT
        klass.flags = Flags.VISIBILITY.toFlags(ProtoBuf.Visibility.PUBLIC) or Flags.CLASS_KIND.toFlags(ProtoBuf.Class.Kind.INTERFACE) or
            Flags.MODALITY.toFlags(modality)
        klass.fqName = strings.getQualifiedClassNameIndex(owner,false)
        for ((i,key) in parameters.withIndex()) {
            klass.addTypeParameter(ProtoBuf.TypeParameter.newBuilder().setId(i).setName(strings.getStringIndex(key.key)))
        }
        for (base in parents.ifEmpty { listOf(anyType.key) }) klass.addSupertype(type(base))
        // The JVM class header records sealed cases before emitting methods.
        if (sealed) {
            val cases = t.nodes(body,"CLASS") + t.nodes(body,"OBJECT_DECLARATION")
            for (name in cases.map(t::name).sorted()) target.visitPermittedSubclass("$owner\$$name")
        }
        t.each(body) { n ->
            when (t.kind[n]) {
                "LBRACE","RBRACE" -> Unit
                "PROPERTY" -> property(n)
                "OBJECT_DECLARATION","CLASS" -> { admit(sealed); child(n) }
                else -> decline("Unsupported interface member")
            }
        }
        if (sealed) admit(children.isNotEmpty())
        val sorted = children.keys.sorted()
        for (name in sorted) {
            val impl = ValueFields(file,children.getValue(name),contracts,owner)
            admit(output.put(impl.owner+".class",impl.write(module)) == null)
            klass.addSealedSubclassFqName(strings.getQualifiedClassNameIndex("$owner.$name",false))
        }
        val version = ProtoBuf.VersionRequirement.newBuilder().setVersion(1 or (4 shl 3))
            .setVersionKind(ProtoBuf.VersionRequirement.VersionKind.COMPILER_VERSION)
        klass.addVersionRequirement(0)
        klass.setVersionRequirementTable(ProtoBuf.VersionRequirementTable.newBuilder().addRequirement(version))
        klass.setExtension(JvmProtoBuf.jvmClassFlags,JvmFlags.getClassFlags(true,false))
        if (module != "main") klass.setExtension(JvmProtoBuf.classModuleName,strings.getStringIndex(module))
        metadataAnnotation(target,1,JvmProtoBufUtil.writeData(klass.build(),strings),strings)
        for (name in sorted) target.visitInnerClass("$owner\$$name",owner,name,ACC_PUBLIC or ACC_STATIC or ACC_FINAL)
        target.visitSource(File(t.file).name,null)
        target.visitEnd()
        admit(output.put("$owner.class",target.toByteArray()) == null)
    }
}
