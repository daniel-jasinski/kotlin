package org.jetbrains.kotlin.direct

import org.jetbrains.org.objectweb.asm.AnnotationVisitor
import org.jetbrains.org.objectweb.asm.ClassReader
import org.jetbrains.org.objectweb.asm.ClassVisitor
import org.jetbrains.org.objectweb.asm.Handle
import org.jetbrains.org.objectweb.asm.Label
import org.jetbrains.org.objectweb.asm.MethodVisitor
import org.jetbrains.org.objectweb.asm.Opcodes
import org.jetbrains.org.objectweb.asm.Type as AsmType
import org.jetbrains.org.objectweb.asm.commons.ClassRemapper
import org.jetbrains.org.objectweb.asm.commons.Remapper
import org.jetbrains.org.objectweb.asm.commons.SignatureRemapper
import org.jetbrains.org.objectweb.asm.signature.SignatureReader
import org.jetbrains.org.objectweb.asm.signature.SignatureVisitor

private const val API = Opcodes.API_VERSION

/** The end of the name of a suspend method that is only there for the inliner. */
internal const val FOR_INLINE = "$\$forInline"

/** Whether K2 gave the class of an expression this name. Such a name ends in a number. */
internal fun isNameless(name: String): Boolean = name.substringAfterLast('$', "").let { it.isNotEmpty() && it.all(Char::isDigit) }

/** Classes that K2 makes for the code of a function and that only this code may use. */
internal fun isHelper(name: String): Boolean = isNameless(name) || name.endsWith("\$WhenMappings") || "\$sam$" in name

/**
 * A class that an inline function of the library makes. Its caller needs a
 * copy, because the next version of the library can have another class of this
 * name or none.
 */
internal class Copied(val name: String, private val bytes: ByteArray) {
    lateinit var superName: String
        private set
    lateinit var interfaces: List<String>
        private set

    /** The classes this one makes in turn. */
    val inner = LinkedHashSet<String>()

    init {
        ClassReader(bytes).accept(object : ClassVisitor(API) {
            override fun visit(version: Int, access: Int, name: String, signature: String?, superName: String, interfaces: Array<out String>?) {
                this@Copied.superName = superName
                this@Copied.interfaces = interfaces.orEmpty().toList()
            }

            override fun visitMethod(access: Int, n: String, d: String, signature: String?, exceptions: Array<out String>?): MethodVisitor? = if (n.endsWith(FOR_INLINE)) null else object : MethodVisitor(API) {
                override fun visitMethodInsn(opcode: Int, owner: String, n: String, d: String, itf: Boolean) {
                    if (owner == "kotlin/jvm/internal/InlineMarker") decline("class reification")
                    use(owner)
                }

                override fun visitFieldInsn(opcode: Int, owner: String, n: String, d: String) {
                    // They depend on the class of the caller and not on the one of the library.
                    if (n == ASSERTIONS_DISABLED) decline("assertions in a class of an inline function")
                    use(owner)
                }
            }
        }, ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES)
    }

    private fun use(owner: String) {
        if (owner == name || !isHelper(owner)) return
        if (!isNameless(owner)) decline("helper class in an inline function")
        inner.add(owner)
    }

    /**
     * Writes the class to [to] with every class in [names] under its new name.
     * [types] has the signatures for the type parameters around it, and [operation] writes what depends on a reified one of them.
     * A lambda that is not [checked] takes what it is given.
     */
    fun write(to: ClassVisitor, target: Int, access: Int, checked: Boolean, names: Map<String, String>, types: Map<String, String>, operation: (MethodVisitor, Int, String, Int) -> Unit) {
        val own = object : ClassVisitor(API, to) {
            override fun visit(version: Int, a: Int, name: String, signature: String?, superName: String?, interfaces: Array<out String>?) = super.visit(target, access, name, signature, superName, interfaces)
            override fun visitOuterClass(owner: String, name: String?, descriptor: String?) {}
            override fun visitInnerClass(name: String, outerName: String?, innerName: String?, access: Int) { if (!isHelper(name) && name !in names.values) super.visitInnerClass(name, outerName, innerName, access) }
            override fun visitAnnotation(descriptor: String, visible: Boolean): AnnotationVisitor = Renamed(super.visitAnnotation(descriptor, visible), names)
            override fun visitMethod(access: Int, name: String, descriptor: String, signature: String?, exceptions: Array<out String>?): MethodVisitor? =
                if (name.endsWith(FOR_INLINE)) null else super.visitMethod(access, name, descriptor, signature, exceptions)?.let { Reified(if (checked) it else Unchecked(it), operation) }
        }
        ClassReader(bytes).accept(ClassRemapper(own, Names(names, types)), ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES)
    }

    private class Unchecked(to: MethodVisitor) : MethodVisitor(API, to) {
        override fun visitMethodInsn(opcode: Int, owner: String, name: String, descriptor: String, isInterface: Boolean) =
            if (owner == "kotlin/jvm/internal/Intrinsics" && name == "checkNotNullParameter") super.visitInsn(Opcodes.POP2) else super.visitMethodInsn(opcode, owner, name, descriptor, isInterface)
    }

    /** Replaces the marked operations on a type parameter by those on the type that the caller gives. */
    private class Reified(private val to: MethodVisitor, private val operation: (MethodVisitor, Int, String, Int) -> Unit) : MethodVisitor(API, to) {
        private var kind = -1
        private var param: String? = null
        private var next: String? = null
        private var pending = -1

        /** The two constants before a marker are only known as such at the marker. */
        private fun flush() {
            if (kind >= 0) super.visitInsn(Opcodes.ICONST_0 + kind)
            param?.let { super.visitLdcInsn(it) }
            kind = -1
            param = null
            if (next != null) decline("class reification")
        }

        override fun visitInsn(opcode: Int) { flush(); if (opcode in Opcodes.ICONST_0..Opcodes.ICONST_5) kind = opcode - Opcodes.ICONST_0 else super.visitInsn(opcode) }
        override fun visitLdcInsn(value: Any?) {
            val t = next
            if (t != null && pending == 4 && value is AsmType) { next = null; operation(to, 4, t, Opcodes.LDC) }
            else if (value is String && kind >= 0 && param == null && next == null) param = value
            else { flush(); super.visitLdcInsn(value) }
        }
        override fun visitMethodInsn(opcode: Int, owner: String, name: String, descriptor: String, isInterface: Boolean) {
            // Every class gets a copy, also one without such operations.
            if (name == "needClassReification") return flush()
            if (name != "reifiedOperationMarker") { flush(); return super.visitMethodInsn(opcode, owner, name, descriptor, isInterface) }
            if (kind !in 0..4) decline("class reification")
            next = param!!
            pending = kind
            kind = -1
            param = null
        }
        override fun visitTypeInsn(opcode: Int, type: String) {
            val t = next
            if (t == null) { flush(); return super.visitTypeInsn(opcode, type) }
            if (opcode == Opcodes.NEW || pending == 4) decline("class reification")
            next = null
            operation(to, pending, t, opcode)
        }
        override fun visitVarInsn(opcode: Int, varIndex: Int) { flush(); super.visitVarInsn(opcode, varIndex) }
        override fun visitIntInsn(opcode: Int, operand: Int) { flush(); super.visitIntInsn(opcode, operand) }
        override fun visitFieldInsn(opcode: Int, owner: String, name: String, descriptor: String) { flush(); super.visitFieldInsn(opcode, owner, name, descriptor) }
        override fun visitInvokeDynamicInsn(name: String, descriptor: String, handle: Handle, vararg arguments: Any?) { flush(); super.visitInvokeDynamicInsn(name, descriptor, handle, *arguments) }
        override fun visitJumpInsn(opcode: Int, label: Label) { flush(); super.visitJumpInsn(opcode, label) }
        override fun visitLabel(label: Label) { flush(); super.visitLabel(label) }
        override fun visitIincInsn(varIndex: Int, increment: Int) { flush(); super.visitIincInsn(varIndex, increment) }
        override fun visitTableSwitchInsn(min: Int, max: Int, dflt: Label, vararg labels: Label) { flush(); super.visitTableSwitchInsn(min, max, dflt, *labels) }
        override fun visitLookupSwitchInsn(dflt: Label, keys: IntArray, labels: Array<out Label>) { flush(); super.visitLookupSwitchInsn(dflt, keys, labels) }
        override fun visitMultiANewArrayInsn(descriptor: String, dimensions: Int) { flush(); super.visitMultiANewArrayInsn(descriptor, dimensions) }
    }

    /** Gives the classes in [names] their new name, also where a descriptor has them. */
    class Names(private val names: Map<String, String>, private val types: Map<String, String> = emptyMap()) : Remapper() {
        /** The type parameters of the class itself, whose signature comes first. */
        private var own: Set<String>? = null

        override fun map(internalName: String): String = names[internalName] ?: internalName

        override fun mapSignature(signature: String?, typeSignature: Boolean): String? = super.mapSignature(signature, typeSignature).also { if (own == null) own = emptySet() }

        override fun createSignatureRemapper(to: SignatureVisitor): SignatureVisitor {
            val hidden = HashSet(own.orEmpty())
            if (own == null) own = hidden
            return object : SignatureRemapper(API, to, this) {
                override fun visitFormalTypeParameter(name: String) {
                    hidden.add(name)
                    super.visitFormalTypeParameter(name)
                }

                override fun visitTypeVariable(name: String) {
                    val t = if (name in hidden) null else types[name]
                    if (t == null) super.visitTypeVariable(name) else SignatureReader(t).acceptType(to)
                }
            }
        }
    }

    /** The annotations of K2 give class names as text. */
    private class Renamed(to: AnnotationVisitor, private val names: Map<String, String>) : AnnotationVisitor(API, to) {
        private fun text(s: String): String {
            var all = s
            for ((old, new) in names) all = all.replace(old, new).replace(old.replace('/', '.'), new.replace('/', '.'))
            return all
        }

        override fun visit(name: String?, value: Any?) = super.visit(name, if (value is String) text(value) else value)
        override fun visitArray(name: String?): AnnotationVisitor = Renamed(super.visitArray(name), names)
    }

}
