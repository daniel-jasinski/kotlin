package org.jetbrains.kotlin.direct

import org.jetbrains.org.objectweb.asm.AnnotationVisitor
import org.jetbrains.org.objectweb.asm.ClassReader
import org.jetbrains.org.objectweb.asm.ClassVisitor
import org.jetbrains.org.objectweb.asm.MethodVisitor
import org.jetbrains.org.objectweb.asm.Opcodes
import org.jetbrains.org.objectweb.asm.commons.ClassRemapper
import org.jetbrains.org.objectweb.asm.commons.Remapper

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
                    if (owner == "kotlin/jvm/internal/InlineMarker" || owner == "kotlin/jvm/internal/Intrinsics" && (n == "reifiedOperationMarker" || n == "needClassReification")) decline("class reification")
                    use(owner)
                }

                override fun visitFieldInsn(opcode: Int, owner: String, n: String, d: String) = use(owner)
            }
        }, ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES)
    }

    private fun use(owner: String) {
        if (owner == name || !isHelper(owner)) return
        if (!isNameless(owner)) decline("helper class in an inline function")
        inner.add(owner)
    }

    /** Writes the class to [to] with every class in [names] under its new name. */
    fun write(to: ClassVisitor, names: Map<String, String>) {
        val own = object : ClassVisitor(API, to) {
            override fun visit(version: Int, access: Int, name: String, signature: String?, superName: String?, interfaces: Array<out String>?) {}
            override fun visitOuterClass(owner: String, name: String?, descriptor: String?) {}
            override fun visitInnerClass(name: String, outerName: String?, innerName: String?, access: Int) { if (!isHelper(name) && name !in names.values) super.visitInnerClass(name, outerName, innerName, access) }
            override fun visitAnnotation(descriptor: String, visible: Boolean): AnnotationVisitor = Renamed(super.visitAnnotation(descriptor, visible), names)
            override fun visitMethod(access: Int, name: String, descriptor: String, signature: String?, exceptions: Array<out String>?): MethodVisitor? =
                if (name.endsWith(FOR_INLINE)) null else super.visitMethod(access, name, descriptor, signature, exceptions)
        }
        ClassReader(bytes).accept(ClassRemapper(own, Names(names)), ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES)
    }

    private class Names(private val names: Map<String, String>) : Remapper() {
        override fun map(internalName: String): String = names[internalName] ?: internalName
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
