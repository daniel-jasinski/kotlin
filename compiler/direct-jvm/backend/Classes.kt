import java.io.File
import org.jetbrains.kotlin.load.java.JvmAbi
import org.jetbrains.kotlin.metadata.ProtoBuf
import org.jetbrains.kotlin.metadata.deserialization.Flags
import org.jetbrains.kotlin.metadata.jvm.JvmProtoBuf
import org.jetbrains.kotlin.metadata.jvm.deserialization.JvmProtoBufUtil
import org.jetbrains.kotlin.metadata.jvm.serialization.JvmStringTable
import org.jetbrains.org.objectweb.asm.ClassWriter
import org.jetbrains.org.objectweb.asm.Label
import org.jetbrains.org.objectweb.asm.MethodVisitor
import org.jetbrains.org.objectweb.asm.Opcodes.*

/** A final class with immutable constructor properties, or a stateless data object. */
internal class ValueFields(file: FileInfo, private val node: Int, private val contracts: InterfaceContracts, private val parent: String? = null) {
    private val t = file.t
    private val key = file.classAt.getValue(node).key
    val owner = key.replace('.', '$')
    private val singleton = t.kind[node] == "OBJECT_DECLARATION"
    private val declaration = file.index.sources.getValue(key)
    private val data = declaration.isData
    private val parents = declaration.info.parents.map { it.key }
    private val ctor = t.child(node,"PRIMARY_CONSTRUCTOR")
    private val parameters = if (singleton) emptyList() else admitNotNull(declaration.primary).params
    private val target = ClassWriter(ClassWriter.COMPUTE_FRAMES)
    private val signature = constructorDescriptor(parameters)

    init {
        if (singleton) admit(data && ctor < 0 && parent != null)
        else admit(ctor >= 0 && parameters.isNotEmpty() && parameters.size <= 254)
        admit((t.mod(node) == "data" || t.mod(node).isEmpty()) && identifiers.matches(t.name(node)) && t.mod(ctor).isEmpty())
        t.each(node) {
            when (t.kind[it]) {
                "MODIFIER_LIST","class","object","IDENTIFIER","PRIMARY_CONSTRUCTOR" -> Unit
                "COLON","SUPER_TYPE_LIST" -> admit(parents.isNotEmpty())
                else -> decline("Unsupported class syntax")
            }
        }
        val accessors = HashSet<String>()
        for (p in parameters) {
            admit(t.has(p.node,"val") && t.mod(p.node) in setOf("", "override") && !p.optional && !p.many)
            file.index.checkFieldType(p.type)
            val getter = JvmAbi.getterName(p.name)
            admit(identifiers.matches(p.name) && getter != "getClass" && accessors.add(getter))
        }
    }

    private fun MethodVisitor.start(at: Int): Label {
        visitCode()
        val label = Label()
        visitLabel(label)
        visitLineNumber(1+t.text.take(t.begin[at+1]).count { it == '\n' },label)
        return label
    }

    private fun MethodVisitor.finish(start: Label, args: List<Parameter> = emptyList()) {
        val end = Label()
        visitLabel(end)
        visitLocalVariable("this","L$owner;",null,start,end,0)
        args.forEachIndexed { i,p -> visitLocalVariable(p.name,jvmType(p.type),null,start,end,i+1) }
        visitMaxs(0,0)
        visitEnd()
    }

    private fun constructor() {
        with(target.visitMethod(if (singleton) ACC_PRIVATE else ACC_PUBLIC,"<init>",signature,null,null)) {
            parameters.forEachIndexed { i,p ->
                if (p.type.referenceField) visitParameterAnnotation(i,"Lorg/jetbrains/annotations/NotNull;",false).visitEnd()
            }
            val start = start(node)
            visitVarInsn(ALOAD,0)
            visitMethodInsn(INVOKESPECIAL,"java/lang/Object","<init>","()V",false)
            parameters.forEachIndexed { i,p ->
                visitVarInsn(ALOAD,0)
                visitVarInsn(if (p.type.referenceField) ALOAD else ILOAD,i+1)
                visitFieldInsn(PUTFIELD,owner,p.name,jvmType(p.type))
            }
            visitInsn(RETURN)
            finish(start,parameters)
        }
    }

    private fun property(p: Parameter) {
        val desc = jvmType(p.type)
        val field = target.visitField(ACC_PRIVATE or ACC_FINAL,p.name,desc,null,null)
        val reference = p.type.referenceField
        if (reference) field.visitAnnotation("Lorg/jetbrains/annotations/NotNull;",false).visitEnd()
        field.visitEnd()
        val abi = contracts.field(key,p.name)
        val access = if (abi.overrides) ACC_PUBLIC else ACC_PUBLIC or ACC_FINAL
        with(target.visitMethod(access,JvmAbi.getterName(p.name),"()"+abi.result,null,null)) {
            if (abi.result.startsWith('L')) visitAnnotation("Lorg/jetbrains/annotations/NotNull;",false).visitEnd()
            val start = start(p.node)
            visitVarInsn(ALOAD,0)
            visitFieldInsn(GETFIELD,owner,p.name,desc)
            abi.box(this)
            visitInsn(if (abi.result.startsWith('L')) ARETURN else IRETURN)
            finish(start)
        }
    }

    private fun bridge(p: Parameter) {
        val abi = contracts.field(key,p.name)
        if (!abi.erased) return
        val name = JvmAbi.getterName(p.name)
        with(target.visitMethod(ACC_PUBLIC or ACC_BRIDGE or ACC_SYNTHETIC,name,"()Ljava/lang/Object;",null,null)) {
            val start = start(node)
            visitVarInsn(ALOAD,0)
            visitMethodInsn(INVOKEVIRTUAL,owner,name,"()"+abi.result,false)
            visitInsn(ARETURN)
            finish(start)
        }
    }

    private fun metadata(module: String) {
        val strings = JvmStringTable()
        val klass = ProtoBuf.Class.newBuilder()
        fun type(key: String) = ProtoBuf.Type.newBuilder().setClassName(strings.getQualifiedClassNameIndex(key,false))
        fun method(name: String, desc: String) = JvmProtoBuf.JvmMethodSignature.newBuilder()
            .setName(strings.getStringIndex(name)).setDesc(strings.getStringIndex(desc)).build()
        klass.fqName = strings.getQualifiedClassNameIndex(key,false)
        for (base in declaration.info.parents.ifEmpty { listOf(anyType) }) {
            val parent = type(base.key)
            for (argument in base.args) parent.addArgument(ProtoBuf.Type.Argument.newBuilder().setType(type(argument.key)))
            klass.addSupertype(parent)
        }
        if (data) {
            klass.flags = Flags.VISIBILITY.toFlags(ProtoBuf.Visibility.PUBLIC) or Flags.IS_DATA.toFlags(true) or
                Flags.CLASS_KIND.toFlags(if (singleton) ProtoBuf.Class.Kind.OBJECT else ProtoBuf.Class.Kind.CLASS)
        }
        val ctor = ProtoBuf.Constructor.newBuilder()
        if (singleton) ctor.flags = Flags.VISIBILITY.toFlags(ProtoBuf.Visibility.PRIVATE)
        for (p in parameters) {
            ctor.addValueParameter(ProtoBuf.ValueParameter.newBuilder()
                .setName(strings.getStringIndex(p.name)).setType(type(p.type.key)))
        }
        ctor.setExtension(JvmProtoBuf.constructorSignature,method("<init>",signature))
        klass.addConstructor(ctor)
        for (p in parameters) {
            val entry = ProtoBuf.Property.newBuilder().setName(strings.getStringIndex(p.name)).setReturnType(type(p.type.key))
            if (contracts.field(key,p.name).overrides) {
                entry.flags = Flags.VISIBILITY.toFlags(ProtoBuf.Visibility.PUBLIC) or
                    Flags.MODALITY.toFlags(ProtoBuf.Modality.OPEN) or Flags.HAS_GETTER.toFlags(true)
            }
            val signature = JvmProtoBuf.JvmPropertySignature.newBuilder()
                .setField(JvmProtoBuf.JvmFieldSignature.getDefaultInstance())
                .setGetter(method(JvmAbi.getterName(p.name),"()"+contracts.field(key,p.name).result))
            entry.setExtension(JvmProtoBuf.propertySignature,signature.build())
            klass.addProperty(entry)
        }
        if (data) generatedMembers(klass,strings)
        if (module != "main") klass.setExtension(JvmProtoBuf.classModuleName,strings.getStringIndex(module))
        metadataAnnotation(target,1,JvmProtoBufUtil.writeData(klass.build(),strings),strings)
    }

    private fun generatedMembers(klass: ProtoBuf.Class.Builder, strings: JvmStringTable) {
        fun type(key: String) = ProtoBuf.Type.newBuilder().setClassName(strings.getQualifiedClassNameIndex(key,false))
        val synthesized = Flags.VISIBILITY.toFlags(ProtoBuf.Visibility.PUBLIC) or
            Flags.MEMBER_KIND.toFlags(ProtoBuf.MemberKind.SYNTHESIZED)
        val overrideFlags = synthesized or Flags.MODALITY.toFlags(ProtoBuf.Modality.OPEN) or
            Flags.RETURN_VALUE_STATUS_FUNCTION.toFlags(ProtoBuf.ReturnValueStatus.MUST_USE)
        val operator = Flags.IS_OPERATOR.toFlags(true)
        fun function(name: String, result: String, flags: Int) = ProtoBuf.Function.newBuilder()
            .setFlags(flags).setName(strings.getStringIndex(name)).setReturnType(type(result))
        if (!singleton) {
            parameters.forEachIndexed { i,p ->
                klass.addFunction(function("component${i+1}",p.type.key,synthesized or operator))
            }
            val copy = function("copy",key,synthesized)
            for (p in parameters) copy.addValueParameter(ProtoBuf.ValueParameter.newBuilder()
                .setFlags(Flags.DECLARES_DEFAULT_VALUE.toFlags(true))
                .setName(strings.getStringIndex(p.name)).setType(type(p.type.key)))
            klass.addFunction(copy)
        }
        klass.addFunction(function("equals",bool.key,overrideFlags or operator)
            .addValueParameter(ProtoBuf.ValueParameter.newBuilder().setName(strings.getStringIndex("other"))
                .setType(type(anyType.key).setNullable(true))))
        klass.addFunction(function("hashCode",intType.key,overrideFlags))
        klass.addFunction(function("toString",stringType.key,overrideFlags))
    }

    private fun instance() {
        val desc = "L$owner;"
        with(target.visitMethod(ACC_STATIC,"<clinit>","()V",null,null)) {
            visitCode()
            visitTypeInsn(NEW,owner)
            visitInsn(DUP)
            visitMethodInsn(INVOKESPECIAL,owner,"<init>","()V",false)
            visitFieldInsn(PUTSTATIC,owner,"INSTANCE",desc)
            visitInsn(RETURN)
            visitMaxs(0,0)
            visitEnd()
        }
        target.visitField(ACC_PUBLIC or ACC_STATIC or ACC_FINAL,"INSTANCE",desc,null,null).apply {
            visitAnnotation("Lorg/jetbrains/annotations/NotNull;",false).visitEnd()
            visitEnd()
        }
    }

    fun write(module: String): ByteArray {
        val bases = declaration.info.parents
        val signature = if (bases.all { it.args.isEmpty() }) null
            else bases.joinToString("", "Ljava/lang/Object;",transform=::classSignature)
        target.visit(69,ACC_PUBLIC or ACC_FINAL or ACC_SUPER,owner,signature,"java/lang/Object",parents.toTypedArray())
        constructor()
        parameters.forEach(::property)
        if (data) DataMethods(target,owner,parameters,declaration.file.index).write()
        parameters.forEach(::bridge)
        if (singleton) instance()
        metadata(module)
        if (parent != null) target.visitInnerClass(owner,parent,t.name(node),ACC_PUBLIC or ACC_STATIC or ACC_FINAL)
        target.visitSource(File(t.file).name,null)
        target.visitEnd()
        return target.toByteArray()
    }
}

internal fun constructorDescriptor(params: List<Parameter>) = params.joinToString("","(",")V") { jvmType(it.type) }
