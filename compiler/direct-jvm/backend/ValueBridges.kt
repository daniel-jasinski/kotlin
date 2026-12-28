import org.jetbrains.org.objectweb.asm.*
import org.jetbrains.org.objectweb.asm.Opcodes.*

private val unboxed = "arg0" to STRING
private val other = "other" to OBJECT

/** Kotlin/JVM's String-backed value class protocol. Bridges delegate to the
 * same static functions that are called directly on an unboxed receiver. */
internal class ValueBridges(
    private val code: ClassCode,
    private val field: Parameter,
    private val metadata: MemberMetadata,
) {
    private val owner = code.owner
    private fun MethodVisitor.read() {
        visitVarInsn(ALOAD,0)
        visitFieldInsn(GETFIELD,owner,field.name,STRING)
    }

    fun toStringBridge(line: Int) = code.method(ACC_PUBLIC,"toString","()$STRING",code.receiver,line=line,nonNull=true) {
        read()
        visitMethodInsn(INVOKESTATIC,owner,"toString-impl","($STRING)$STRING",false)
        visitInsn(ARETURN)
    }

    fun equality() {
        code.method(ACC_PUBLIC or ACC_STATIC,"hashCode-impl","($STRING)I",unboxed) {
            visitVarInsn(ALOAD,0)
            visitMethodInsn(INVOKEVIRTUAL,"java/lang/String","hashCode","()I",false)
            visitInsn(IRETURN)
        }
        code.method(ACC_PUBLIC,"hashCode","()I",code.receiver) {
            read()
            visitMethodInsn(INVOKESTATIC,owner,"hashCode-impl","($STRING)I",false)
            visitInsn(IRETURN)
        }
        code.method(ACC_PUBLIC or ACC_STATIC,"equals-impl","($STRING$OBJECT)Z",unboxed,other) {
            fun requireTrue() {
                val ok = Label()
                visitJumpInsn(IFNE,ok)
                visitInsn(ICONST_0)
                visitInsn(IRETURN)
                visitLabel(ok)
            }
            visitVarInsn(ALOAD,1)
            visitTypeInsn(INSTANCEOF,owner)
            requireTrue()
            visitVarInsn(ALOAD,1)
            visitTypeInsn(CHECKCAST,owner)
            visitMethodInsn(INVOKEVIRTUAL,owner,"unbox-impl","()$STRING",false)
            visitVarInsn(ALOAD,0)
            visitInsn(SWAP)
            equalObjects()
            requireTrue()
            visitInsn(ICONST_1)
            visitInsn(IRETURN)
        }
        code.method(ACC_PUBLIC,"equals","($OBJECT)Z",code.receiver,other) {
            read()
            visitVarInsn(ALOAD,1)
            visitMethodInsn(INVOKESTATIC,owner,"equals-impl","($STRING$OBJECT)Z",false)
            visitInsn(IRETURN)
        }
        metadata.function("equals",bool,listOf(Parameter("other",anyType.optional())),"equals-impl","($STRING$OBJECT)Z",
            override=true,operator=true,synthetic=true)
        metadata.function("hashCode",intType,emptyList(),"hashCode-impl","($STRING)I",override=true,synthetic=true)
    }

    fun conversions(line: Int, declarationLine: Int) {
        val parameter = field.name to STRING
        code.method(ACC_PRIVATE or ACC_SYNTHETIC,"<init>","($STRING)V",code.receiver,parameter,line=line) {
            visitVarInsn(ALOAD,0)
            visitMethodInsn(INVOKESPECIAL,"java/lang/Object","<init>","()V",false)
            visitVarInsn(ALOAD,0)
            visitVarInsn(ALOAD,1)
            visitFieldInsn(PUTFIELD,owner,field.name,STRING)
            visitInsn(RETURN)
        }
        code.method(ACC_PRIVATE or ACC_STATIC,"constructor-impl","($STRING)$STRING",parameter) {
            visitVarInsn(ALOAD,0)
            visitInsn(ARETURN)
        }
        code.method(STATIC_FINAL or ACC_SYNTHETIC,"box-impl","($STRING)${code.self}","v" to STRING) {
            visitTypeInsn(NEW,owner)
            visitInsn(DUP)
            visitVarInsn(ALOAD,0)
            visitMethodInsn(INVOKESPECIAL,owner,"<init>","($STRING)V",false)
            visitInsn(ARETURN)
        }
        code.method(PUBLIC_FINAL or ACC_SYNTHETIC,"unbox-impl","()$STRING",code.receiver) {
            read()
            visitInsn(ARETURN)
        }
        code.method(STATIC_FINAL,"equals-impl0","($STRING$STRING)Z","p1" to STRING,"p2" to STRING) {
            visitVarInsn(ALOAD,0)
            visitVarInsn(ALOAD,1)
            equalObjects()
            visitInsn(IRETURN)
        }
        code.method(STATIC_FINAL or ACC_SYNTHETIC,"access\$constructor-impl","($STRING)$STRING",parameter) {
            visitVarInsn(ALOAD,0)
            mark(declarationLine)
            visitMethodInsn(INVOKESTATIC,owner,"constructor-impl","($STRING)$STRING",false)
            visitInsn(ARETURN)
        }
    }
}
