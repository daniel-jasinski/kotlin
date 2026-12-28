import java.io.File
import org.jetbrains.kotlin.metadata.ProtoBuf
import org.jetbrains.kotlin.metadata.deserialization.Flags
import org.jetbrains.kotlin.metadata.jvm.JvmProtoBuf
import org.jetbrains.kotlin.metadata.jvm.deserialization.JvmProtoBufUtil
import org.jetbrains.kotlin.metadata.jvm.serialization.JvmStringTable
import org.jetbrains.org.objectweb.asm.ClassWriter
import org.jetbrains.org.objectweb.asm.Label
import org.jetbrains.org.objectweb.asm.MethodVisitor
import org.jetbrains.org.objectweb.asm.Opcodes.*
import org.jetbrains.org.objectweb.asm.Type

private const val ctor = "(Ljava/lang/String;I)V"
private const val enumEntries = "Lkotlin/enums/EnumEntries;"
private const val valuesField = "\$VALUES"
private const val entriesField = "\$ENTRIES"
private const val syntheticStatic = ACC_PRIVATE or ACC_FINAL or ACC_STATIC or ACC_SYNTHETIC

/** Parameterless top-level enum classes. Only the checked serialization provider can contribute a companion. */
internal class EnumClass(file: FileInfo, private val node: Int) {
    private val t = file.t
    val owner = file.classAt.getValue(node).key
    private val descriptor = "L$owner;"
    private val array = "[$descriptor"
    private val writer = ClassWriter(ClassWriter.COMPUTE_MAXS)
    private val source = file.index.sources.getValue(owner)
    private val serialization = if (source.serializer == null) null else EnumSerialization(source,writer)
    private val body = t.child(node,"CLASS_BODY")
    private val entries = t.nodes(body,"ENUM_ENTRY")
    private val names = entries.map(t::name)

    init {
        admit(source.info.flavor == "ENUM_CLASS")
        val modifiers = t.child(node,"MODIFIER_LIST")
        admit(t.nodes(modifiers,"enum").size == 1)
        t.each(modifiers) { admit(t.kind[it] == "enum" || it == source.serialization) }
        if (serialization != null) admit("Companion" !in names)
        t.each(node) { admit(t.kind[it] in setOf("MODIFIER_LIST","class","IDENTIFIER","CLASS_BODY")) }
        t.each(body) { admit(t.kind[it] in setOf("LBRACE","RBRACE","ENUM_ENTRY","SEMICOLON")) }
        for (entry in entries) t.each(entry) { admit(t.kind[it] in setOf("IDENTIFIER","COMMA","SEMICOLON")) }
        admit(entries.isNotEmpty() && names.toSet().size == entries.size)
        admit(identifiers.matches(t.name(node)))
        admit(names.all { identifiers.matches(it) || it.isNotEmpty() && it.all { c -> c == '_' } })
        admit(entries.size <= 1024)
    }
    private fun method(flags:Int, name:String, desc:String, signature:String? = null, block: MethodVisitor.() -> Unit) {
        val m=writer.visitMethod(flags,name,desc,signature,null)
        if (name == "getEntries") m.visitAnnotation("Lorg/jetbrains/annotations/NotNull;",false).visitEnd()
        m.visitCode()
        m.block()
        m.visitMaxs(0,0)
        m.visitEnd()
    }
    private fun MethodVisitor.mark(at: Int): Label {
        val label = Label()
        visitLabel(label)
        visitLineNumber(1 + t.text.take(t.begin[at+1]).count { it == '\n' },label)
        return label
    }
    private fun MethodVisitor.integer(value: Int) = when {
        value <= 5 -> visitInsn(ICONST_0+value)
        value <= 127 -> visitIntInsn(BIPUSH,value)
        else -> visitIntInsn(SIPUSH,value)
    }

    private fun api() {
        method(ACC_PRIVATE,"<init>",ctor,"()V") {
            val start = mark(node)
            visitVarInsn(ALOAD,0)
            visitVarInsn(ALOAD,1)
            visitVarInsn(ILOAD,2)
            visitMethodInsn(INVOKESPECIAL,"java/lang/Enum","<init>",ctor,false)
            visitInsn(RETURN)
            val end = Label()
            visitLabel(end)
            visitLocalVariable("this",descriptor,null,start,end,0)
            visitLocalVariable("\$enum\$name","Ljava/lang/String;",null,start,end,1)
            visitLocalVariable("\$enum\$ordinal","I",null,start,end,2)
        }
        method(ACC_PUBLIC or ACC_STATIC,"values","()$array") {
            visitFieldInsn(GETSTATIC,owner,valuesField,array)
            visitMethodInsn(INVOKEVIRTUAL,"java/lang/Object","clone","()Ljava/lang/Object;",false)
            visitTypeInsn(CHECKCAST,array)
            visitInsn(ARETURN)
        }
        method(ACC_PUBLIC or ACC_STATIC,"valueOf","(Ljava/lang/String;)$descriptor") {
            val start = Label()
            visitLabel(start)
            visitLdcInsn(Type.getObjectType(owner))
            visitVarInsn(ALOAD,0)
            visitMethodInsn(INVOKESTATIC,"java/lang/Enum","valueOf","(Ljava/lang/Class;Ljava/lang/String;)Ljava/lang/Enum;",false)
            visitTypeInsn(CHECKCAST,owner)
            visitInsn(ARETURN)
            val end = Label()
            visitLabel(end)
            visitLocalVariable("value","Ljava/lang/String;",null,start,end,0)
        }
        method(ACC_PUBLIC or ACC_STATIC,"getEntries","()$enumEntries","()Lkotlin/enums/EnumEntries<$descriptor>;") {
            visitFieldInsn(GETSTATIC,owner,entriesField,enumEntries)
            visitInsn(ARETURN)
        }
    }

    private fun initializer() {
        method(syntheticStatic,"\$values","()$array") {
            integer(names.size)
            visitTypeInsn(ANEWARRAY,owner)
            visitVarInsn(ASTORE,0)
            for ((i,name) in names.withIndex()) {
                visitVarInsn(ALOAD,0)
                integer(i)
                visitFieldInsn(GETSTATIC,owner,name,descriptor)
                visitInsn(AASTORE)
            }
            visitVarInsn(ALOAD,0)
            visitInsn(ARETURN)
        }
        serialization?.helpers()
        method(ACC_STATIC,"<clinit>","()V") {
            for ((i,name) in names.withIndex()) {
                // Adjacent entries on a single line share a debugger position.
                if (i == 0 || (t.begin[entries[i-1]+1] until t.begin[entries[i]+1]).any { t.text[it] == '\n' }) {
                    mark(entries[i])
                }
                visitTypeInsn(NEW,owner)
                visitInsn(DUP)
                visitLdcInsn(name)
                integer(i)
                visitMethodInsn(INVOKESPECIAL,owner,"<init>",ctor,false)
                visitFieldInsn(PUTSTATIC,owner,name,descriptor)
            }
            visitMethodInsn(INVOKESTATIC,owner,"\$values","()$array",false)
            visitFieldInsn(PUTSTATIC,owner,valuesField,array)
            visitFieldInsn(GETSTATIC,owner,valuesField,array)
            visitTypeInsn(CHECKCAST,"[Ljava/lang/Enum;")
            visitMethodInsn(INVOKESTATIC,"kotlin/enums/EnumEntriesKt","enumEntries","([Ljava/lang/Enum;)$enumEntries",false)
            visitFieldInsn(PUTSTATIC,owner,entriesField,enumEntries)
            serialization?.initialize(this)
            visitInsn(RETURN)
        }
    }

    private fun metadata(module: String) {
        val strings = JvmStringTable()
        val klass = ProtoBuf.Class.newBuilder()
        klass.flags = Flags.getClassFlags(serialization != null,ProtoBuf.Visibility.PUBLIC,ProtoBuf.Modality.FINAL,
            ProtoBuf.Class.Kind.ENUM_CLASS,false,false,false,false,false,false,true)
        klass.fqName = strings.getQualifiedClassNameIndex(owner,false)
        val base = ProtoBuf.Type.newBuilder().setClassName(strings.getQualifiedClassNameIndex("kotlin/Enum",false))
        base.addArgument(ProtoBuf.Type.Argument.newBuilder().setType(ProtoBuf.Type.newBuilder().setClassName(klass.fqName)))
        klass.addSupertype(base)
        val constructor = ProtoBuf.Constructor.newBuilder()
        constructor.flags = Flags.getConstructorFlags(false,ProtoBuf.Visibility.PRIVATE,false,true,ProtoBuf.ReturnValueStatus.UNSPECIFIED)
        val signature = JvmProtoBuf.JvmMethodSignature.newBuilder().setName(strings.getStringIndex("<init>")).setDesc(strings.getStringIndex(ctor))
        constructor.setExtension(JvmProtoBuf.constructorSignature,signature.build())
        klass.addConstructor(constructor)
        for (name in names) klass.addEnumEntry(ProtoBuf.EnumEntry.newBuilder().setName(strings.getStringIndex(name)))
        serialization?.metadata(klass,strings)
        if (module != "main") klass.setExtension(JvmProtoBuf.classModuleName,strings.getStringIndex(module))
        serialization?.annotation(klass,strings)
        metadataAnnotation(writer,1,JvmProtoBufUtil.writeData(klass.build(),strings),strings)
    }
    fun write(module:String,output:MutableMap<String,ByteArray>): ByteArray {
        writer.visit(69,ACC_PUBLIC or ACC_FINAL or ACC_ENUM or ACC_SUPER,owner,"Ljava/lang/Enum<$descriptor>;","java/lang/Enum",null)
        api()
        initializer()
        serialization?.fields()
        for (name in names) writer.visitField(ACC_ENUM or ACC_PUBLIC or ACC_STATIC or ACC_FINAL,name,descriptor,null,null).visitEnd()
        writer.visitField(syntheticStatic,valuesField,array,null,null).visitEnd()
        writer.visitField(syntheticStatic,entriesField,enumEntries,null,null).visitEnd()
        metadata(module)
        serialization?.writeCompanion(module,output)
        writer.visitSource(File(t.file).name,null)
        writer.visitEnd()
        return writer.toByteArray()
    }
}
