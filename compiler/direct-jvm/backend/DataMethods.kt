import org.jetbrains.org.objectweb.asm.ClassWriter
import org.jetbrains.org.objectweb.asm.Handle
import org.jetbrains.org.objectweb.asm.Label
import org.jetbrains.org.objectweb.asm.MethodVisitor
import org.jetbrains.org.objectweb.asm.Opcodes.*

/** Only immutable, non-null, single-slot fields. An empty field list denotes a data object. */
internal class DataMethods(
    private val target: ClassWriter,
    private val owner: String,
    private val fields: List<Parameter>,
    private val index: Index
) {
    private val self = "L$owner;"
    private val simpleName = owner.substringAfterLast('/').substringAfterLast('$')
    private val args = fields.joinToString("") { jvmType(it.type) }

    fun write() {
        if (fields.isNotEmpty()) {
            admit(fields.size <= 32) { "Multiple default masks are unsupported" }
            components()
            copyMethods()
        }
        render()
        hash()
        equality()
    }

    private fun MethodVisitor.read(p: Parameter, slot: Int = 0) {
        visitVarInsn(ALOAD,slot)
        visitFieldInsn(GETFIELD,owner,p.name,jvmType(p.type))
    }

    private fun method(name: String, desc: String, flags: Int = ACC_PUBLIC, code: MethodVisitor.() -> Unit) {
        with(target.visitMethod(flags,name,desc,null,null)) {
            if (desc.substringAfter(')').startsWith('L') && flags and ACC_STATIC == 0) {
                visitAnnotation("Lorg/jetbrains/annotations/NotNull;",false).visitEnd()
            }
            if (name == "copy") fields.forEachIndexed { i,p ->
                if (p.type.referenceField) visitParameterAnnotation(i,"Lorg/jetbrains/annotations/NotNull;",false).visitEnd()
            }
            if (name == "equals") visitParameterAnnotation(0,"Lorg/jetbrains/annotations/Nullable;",false).visitEnd()
            visitCode()
            val start = Label()
            val end = Label()
            visitLabel(start)
            code()
            visitLabel(end)
            if (flags and ACC_STATIC == 0) visitLocalVariable("this",self,null,start,end,0)
            if (name == "copy") fields.forEachIndexed { i,p -> visitLocalVariable(p.name,jvmType(p.type),null,start,end,i+1) }
            if (name == "equals") visitLocalVariable("other","Ljava/lang/Object;",null,start,end,1)
            visitMaxs(0,0)
            visitEnd()
        }
    }

    private fun components() {
        fields.forEachIndexed { i,p ->
            method("component${i+1}","()"+jvmType(p.type),ACC_PUBLIC or ACC_FINAL) {
                read(p)
                visitInsn(if (p.type.referenceField) ARETURN else IRETURN)
            }
        }
    }

    private fun MethodVisitor.loadArguments() {
        fields.forEachIndexed { i,p -> visitVarInsn(if (p.type.referenceField) ALOAD else ILOAD,i+1) }
    }

    private fun copyMethods() {
        val signature = "($args)$self"
        method("copy",signature,ACC_PUBLIC or ACC_FINAL) {
            visitTypeInsn(NEW,owner)
            visitInsn(DUP)
            loadArguments()
            visitMethodInsn(INVOKESPECIAL,owner,"<init>","($args)V",false)
            visitInsn(ARETURN)
        }
        method("copy\$default","($self${args}ILjava/lang/Object;)$self",ACC_PUBLIC or ACC_STATIC or ACC_SYNTHETIC) {
            fields.forEachIndexed { i,p ->
                val explicit = Label()
                visitVarInsn(ILOAD,fields.size + 1)
                val bit = 1 shl i
                when (bit) {
                    in 1..5 -> visitInsn(ICONST_0+bit)
                    in 6..127 -> visitIntInsn(BIPUSH,bit)
                    in 128..32767 -> visitIntInsn(SIPUSH,bit)
                    else -> visitLdcInsn(bit)
                }
                visitInsn(IAND)
                visitJumpInsn(IFEQ,explicit)
                read(p)
                visitVarInsn(if (p.type.referenceField) ASTORE else ISTORE,i+1)
                visitLabel(explicit)
            }
            visitVarInsn(ALOAD,0)
            loadArguments()
            visitMethodInsn(INVOKEVIRTUAL,owner,"copy",signature,false)
            visitInsn(ARETURN)
        }
    }

    private fun render() = method("toString","()Ljava/lang/String;") {
        if (fields.isEmpty()) visitLdcInsn(simpleName)
        else {
            for (p in fields) read(p)
            val recipe = fields.joinToString(", ","$simpleName(",")") { "${it.name}=\u0001" }
            val bootstrap = Handle(H_INVOKESTATIC,"java/lang/invoke/StringConcatFactory","makeConcatWithConstants",
                "(Ljava/lang/invoke/MethodHandles\$Lookup;Ljava/lang/String;Ljava/lang/invoke/MethodType;" +
                    "Ljava/lang/String;[Ljava/lang/Object;)Ljava/lang/invoke/CallSite;",false)
            visitInvokeDynamicInsn("makeConcatWithConstants","($args)Ljava/lang/String;",bootstrap,recipe)
        }
        visitInsn(ARETURN)
    }

    private fun hash() = method("hashCode","()I") {
        val result = Label()
        if (fields.isEmpty()) visitLdcInsn(owner.replace('/','.').replace('$','.').hashCode())
        fields.forEachIndexed { i,p ->
            if (i > 0) {
                visitVarInsn(ILOAD,1)
                visitIntInsn(BIPUSH,31)
                visitInsn(IMUL)
            }
            read(p)
            if (p.type.referenceField) {
                val receiver = jvmType(p.type).removePrefix("L").removeSuffix(";")
                visitMethodInsn(INVOKEVIRTUAL,receiver,"hashCode","()I",false)
            }
            else {
                val boxed = when (p.type) {
                    intType -> "Integer"
                    bool -> "Boolean"
                    else -> "Character"
                }
                visitMethodInsn(INVOKESTATIC,"java/lang/$boxed","hashCode","("+jvmType(p.type)+")I",false)
            }
            if (i > 0) visitInsn(IADD)
            if (fields.size > 1) {
                visitVarInsn(ISTORE,1)
                if (i == 0) visitLabel(result)
            }
        }
        if (fields.size > 1) visitVarInsn(ILOAD,1)
        visitInsn(IRETURN)
        if (fields.size > 1) {
            val end = Label()
            visitLabel(end)
            visitLocalVariable("result","I",null,result,end,1)
        }
    }

    private fun equality() = method("equals","(Ljava/lang/Object;)Z") {
        val other = Label()
        visitVarInsn(ALOAD,0)
        visitVarInsn(ALOAD,1)
        visitJumpInsn(IF_ACMPNE,other)
        visitInsn(ICONST_1)
        visitInsn(IRETURN)
        visitLabel(other)
        visitVarInsn(ALOAD,1)
        visitTypeInsn(INSTANCEOF,owner)
        checkOrReturnFalse(IFNE)
        visitVarInsn(ALOAD,1)
        visitTypeInsn(CHECKCAST,owner)
        if (fields.isEmpty()) visitInsn(POP) else visitVarInsn(ASTORE,2)
        for (p in fields) {
            read(p)
            read(p,2)
            if (p.type.referenceField && index.get(p.type.key)?.flavor == "ENUM_CLASS") {
                checkOrReturnFalse(IF_ACMPEQ)
            } else if (p.type.referenceField) {
                visitMethodInsn(INVOKESTATIC,"kotlin/jvm/internal/Intrinsics","areEqual","(Ljava/lang/Object;Ljava/lang/Object;)Z",false)
                checkOrReturnFalse(IFNE)
            } else checkOrReturnFalse(IF_ICMPEQ)
        }
        visitInsn(ICONST_1)
        visitInsn(IRETURN)
    }

    private fun MethodVisitor.checkOrReturnFalse(condition: Int) {
        val ok = Label()
        visitJumpInsn(condition,ok)
        visitInsn(ICONST_0)
        visitInsn(IRETURN)
        visitLabel(ok)
    }
}
