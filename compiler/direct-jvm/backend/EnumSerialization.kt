import java.io.File
import org.jetbrains.kotlin.metadata.ProtoBuf
import org.jetbrains.kotlin.metadata.deserialization.Flags
import org.jetbrains.kotlin.metadata.jvm.JvmProtoBuf
import org.jetbrains.kotlin.metadata.jvm.deserialization.JvmProtoBufUtil
import org.jetbrains.kotlin.metadata.jvm.serialization.JvmStringTable
import org.jetbrains.org.objectweb.asm.ClassWriter
import org.jetbrains.org.objectweb.asm.Handle
import org.jetbrains.org.objectweb.asm.Label
import org.jetbrains.org.objectweb.asm.MethodVisitor
import org.jetbrains.org.objectweb.asm.Opcodes.*
import org.jetbrains.org.objectweb.asm.Type

private const val serializer = ClassDeclaration.SERIALIZER
private const val lazyDesc = "Lkotlin/Lazy;"
private const val notNull = "Lorg/jetbrains/annotations/NotNull;"
private const val marker = "Lkotlin/jvm/internal/DefaultConstructorMarker;"
private const val factory = "_init_\$_anonymous_"
private const val delegateName = "\$cachedSerializer\$delegate"
private const val access = "access\$get\$cachedSerializer\$delegate\$cp"
private const val getter = "get\$cachedSerializer"
private const val serializerMethod = "()L$serializer;"

/** The pinned serialization ABI for a simple enum. Argument-bearing annotations,
 * custom serializers, entry annotations and user companions require other rules. */
internal class EnumSerialization(private val source: ClassDeclaration, private val writer: ClassWriter) {
    private val owner = source.key
    private val companion = "$owner\$Companion"
    private val method = admitNotNull(source.serializer)
    private val tree = source.file.t
    private val line = 1 + tree.text.take(tree.begin[source.serialization]).count { it == '\n' }

    init {
        admit(method.home == "$owner.Companion" && method.type == Ty(serializer,listOf(source.info.self)))
        admit(source.file.index.get(serializer) != null)
    }

    private fun MethodVisitor.position(number: Int): Label {
        val label = Label()
        visitLabel(label)
        visitLineNumber(number,label)
        return label
    }

    fun helpers() {
        with(writer.visitMethod(ACC_PRIVATE or ACC_STATIC or ACC_FINAL or ACC_SYNTHETIC,factory,serializerMethod,null,null)) {
            visitCode()
            position(line)
            visitLdcInsn(owner.replace('/','.'))
            visitMethodInsn(INVOKESTATIC,owner,"values","()[L$owner;",false)
            visitTypeInsn(CHECKCAST,"[Ljava/lang/Enum;")
            visitMethodInsn(INVOKESTATIC,"kotlinx/serialization/internal/EnumsKt","createSimpleEnumSerializer",
                "(Ljava/lang/String;[Ljava/lang/Enum;)L$serializer;",false)
            visitInsn(ARETURN)
            visitMaxs(0,0)
            visitEnd()
        }
        with(writer.visitMethod(ACC_PUBLIC or ACC_STATIC or ACC_FINAL or ACC_SYNTHETIC,access,"()$lazyDesc",null,null)) {
            visitCode()
            position(line)
            visitFieldInsn(GETSTATIC,owner,delegateName,lazyDesc)
            visitInsn(ARETURN)
            visitMaxs(0,0)
            visitEnd()
        }
    }

    fun initialize(m: MethodVisitor) = with(m) {
        visitTypeInsn(NEW,companion)
        visitInsn(DUP)
        visitInsn(ACONST_NULL)
        visitMethodInsn(INVOKESPECIAL,companion,"<init>","($marker)V",false)
        visitFieldInsn(PUTSTATIC,owner,"Companion","L$companion;")
        position(line)
        val mode = "kotlin/LazyThreadSafetyMode"
        visitFieldInsn(GETSTATIC,mode,"PUBLICATION","L$mode;")
        val bootstrap = Handle(H_INVOKESTATIC,"java/lang/invoke/LambdaMetafactory","metafactory",
            "(Ljava/lang/invoke/MethodHandles\$Lookup;Ljava/lang/String;Ljava/lang/invoke/MethodType;" +
                "Ljava/lang/invoke/MethodType;Ljava/lang/invoke/MethodHandle;Ljava/lang/invoke/MethodType;)Ljava/lang/invoke/CallSite;",false)
        val function = "Lkotlin/jvm/functions/Function0;"
        visitInvokeDynamicInsn("invoke","()$function",bootstrap,Type.getMethodType("()Ljava/lang/Object;"),
            Handle(H_INVOKESTATIC,owner,factory,serializerMethod,false),Type.getMethodType(serializerMethod))
        visitMethodInsn(INVOKESTATIC,"kotlin/LazyKt","lazy","(L$mode;$function)$lazyDesc",false)
        visitFieldInsn(PUTSTATIC,owner,delegateName,lazyDesc)
        val end = 1 + tree.text.take(tree.end[source.node]).count { it == '\n' }
        if (end != line) position(end)
    }

    fun fields() {
        fun field(name: String, desc: String, visibility: Int, signature: String? = null) {
            val f = writer.visitField(visibility or ACC_STATIC or ACC_FINAL,name,desc,signature,null)
            f.visitAnnotation(notNull,false).visitEnd()
            f.visitEnd()
        }
        field("Companion","L$companion;",ACC_PUBLIC)
        field(delegateName,lazyDesc,ACC_PRIVATE,"Lkotlin/Lazy<L$serializer<Ljava/lang/Object;>;>;")
    }

    fun metadata(klass: ProtoBuf.Class.Builder, strings: JvmStringTable) {
        writer.visitAnnotation("L${ClassDeclaration.SERIALIZABLE};",true).visitEnd()
        val index = strings.getStringIndex("Companion")
        klass.companionObjectName = index
        klass.addNestedClassName(index)
    }

    fun annotation(klass: ProtoBuf.Class.Builder, strings: JvmStringTable) {
        klass.addAnnotation(ProtoBuf.Annotation.newBuilder()
            .setId(strings.getQualifiedClassNameIndex(ClassDeclaration.SERIALIZABLE,false)))
    }

    private fun companionMetadata(out: ClassWriter, module: String) {
        val strings = JvmStringTable()
        val klass = ProtoBuf.Class.newBuilder()
        fun type(name: String) = ProtoBuf.Type.newBuilder().setClassName(strings.getQualifiedClassNameIndex(name,false))
        klass.flags = Flags.VISIBILITY.toFlags(ProtoBuf.Visibility.PUBLIC) or
            Flags.CLASS_KIND.toFlags(ProtoBuf.Class.Kind.COMPANION_OBJECT)
        klass.fqName = strings.getQualifiedClassNameIndex(method.home,false)
        klass.addSupertype(type(anyType.key))
        val ctor = ProtoBuf.Constructor.newBuilder().setFlags(Flags.VISIBILITY.toFlags(ProtoBuf.Visibility.PRIVATE))
        ctor.setExtension(JvmProtoBuf.constructorSignature,JvmProtoBuf.JvmMethodSignature.newBuilder()
            .setName(strings.getStringIndex("<init>")).setDesc(strings.getStringIndex("()V")).build())
        klass.addConstructor(ctor)
        val func = ProtoBuf.Function.newBuilder().setName(strings.getStringIndex(method.name))
        val result = type(method.type.key)
        result.addArgument(ProtoBuf.Type.Argument.newBuilder().setType(type(owner)))
        klass.addFunction(func.setReturnType(result))
        if (module != "main") klass.setExtension(JvmProtoBuf.classModuleName,strings.getStringIndex(module))
        metadataAnnotation(out,1,JvmProtoBufUtil.writeData(klass.build(),strings),strings)
    }

    fun writeCompanion(module: String, output: MutableMap<String,ByteArray>) {
        val out = ClassWriter(ClassWriter.COMPUTE_MAXS)
        out.visit(69,ACC_PUBLIC or ACC_FINAL or ACC_SUPER,companion,null,"java/lang/Object",null)
        fun member(flags: Int, name: String, desc: String, signature: String? = null, code: MethodVisitor.() -> Unit) {
            with(out.visitMethod(flags,name,desc,signature,null)) {
                if (signature != null) visitAnnotation(notNull,false).visitEnd()
                visitCode()
                val bridge = desc == "($marker)V"
                val start = if (bridge) Label().also(::visitLabel) else position(line)
                code()
                val end = Label().also(::visitLabel)
                visitLocalVariable("this","L$companion;",null,start,end,0)
                if (bridge) visitLocalVariable("\$constructor_marker",marker,null,start,end,1)
                visitMaxs(0,0)
                visitEnd()
            }
        }
        member(ACC_PRIVATE,"<init>","()V") {
            visitVarInsn(ALOAD,0)
            visitMethodInsn(INVOKESPECIAL,"java/lang/Object","<init>","()V",false)
            visitInsn(RETURN)
        }
        member(ACC_PUBLIC or ACC_FINAL,method.name,serializerMethod,"()L$serializer<L$owner;>;") {
            visitVarInsn(ALOAD,0)
            visitMethodInsn(INVOKESPECIAL,companion,getter,serializerMethod,false)
            visitInsn(ARETURN)
        }
        member(ACC_PRIVATE or ACC_FINAL or ACC_SYNTHETIC,getter,serializerMethod) {
            visitMethodInsn(INVOKESTATIC,owner,access,"()$lazyDesc",false)
            visitMethodInsn(INVOKEINTERFACE,"kotlin/Lazy","getValue","()Ljava/lang/Object;",true)
            visitTypeInsn(CHECKCAST,serializer)
            visitInsn(ARETURN)
        }
        member(ACC_PUBLIC or ACC_SYNTHETIC,"<init>","($marker)V") {
            visitVarInsn(ALOAD,0)
            visitMethodInsn(INVOKESPECIAL,companion,"<init>","()V",false)
            visitInsn(RETURN)
        }
        companionMetadata(out,module)
        for (target in listOf(writer,out)) target.visitInnerClass(companion,owner,"Companion",ACC_PUBLIC or ACC_STATIC or ACC_FINAL)
        out.visitSource(File(tree.file).name,null)
        out.visitEnd()
        admit(output.put("$companion.class",out.toByteArray()) == null)
    }
}
