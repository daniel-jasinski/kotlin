package org.jetbrains.kotlin.direct

import org.jetbrains.org.objectweb.asm.ClassReader
import org.jetbrains.org.objectweb.asm.Label
import org.jetbrains.org.objectweb.asm.Opcodes
import org.jetbrains.org.objectweb.asm.Type
import org.jetbrains.org.objectweb.asm.tree.AnnotationNode
import org.jetbrains.org.objectweb.asm.tree.ClassNode
import org.jetbrains.org.objectweb.asm.tree.MethodNode

/**
 * The class [name] that several files share with `JvmMultifileClass`. The code
 * of each file is in a class of its own, and this one only calls the methods
 * there that are not private.
 */
internal fun multifileClass(name: String, version: Int, parts: List<ClassGen>, written: (ClassGen) -> ByteArray): ByteArray {
    // Its methods have no branches where classes could meet.
    val out = ClassOut { _, _ -> "java/lang/Object" }
    out.visit(version, Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL or Opcodes.ACC_SUPER, name, null, "java/lang/Object", null)
    parts.singleOrNull()?.let { out.visitSource(java.io.File(it.file.ast.file).name, null) }
    val taken = HashSet<String>()
    for (gen in parts) {
        val part = gen.file
        for (f in gen.shared!!.fields) {
            if (!taken.add(f.name)) decline("conflicting JVM signatures")
            f.accept(out)
        }
        val from = ClassNode().also { ClassReader(written(gen)).accept(it, ClassReader.SKIP_FRAMES) }
        val hidden = part.functions.filter { it.visibility == Visibility.PRIVATE }.mapTo(HashSet()) { it.binaryName() + "\$default" + raw(defaultDesc(it, it.desc())) }
        val shown = part.properties.filter { it.isConst && it.visibility != Visibility.PRIVATE }.mapTo(HashSet()) { annotationsName(it) }
        for (m in from.methods) {
            if (m.access and Opcodes.ACC_PRIVATE != 0 || m.name + m.desc in hidden || m.name == "<clinit>" || m.name.startsWith("access$") || m.name.endsWith(FOR_INLINE) || m.name.endsWith("\$annotations") && m.name !in shown) continue
            if (!taken.add(m.name + m.desc)) decline("conflicting JVM signatures")
            delegate(m, gen.name).accept(out)
        }
    }
    writeMetadata(out, MULTIFILE_KIND, STABLE, parts.map { it.name })
    out.visitEnd()
    return out.toByteArray()
}

/** A method with the header of [m] that calls it in the class [owner]. */
private fun delegate(m: MethodNode, owner: String): MethodNode {
    val to = MethodNode(Opcodes.API_VERSION, m.access, m.name, m.desc, m.signature, m.exceptions?.toTypedArray())
    to.visibleAnnotations = m.visibleAnnotations
    to.invisibleAnnotations = m.invisibleAnnotations
    to.visibleTypeAnnotations = m.visibleTypeAnnotations
    to.invisibleTypeAnnotations = m.invisibleTypeAnnotations
    to.visibleAnnotableParameterCount = m.visibleAnnotableParameterCount
    to.invisibleAnnotableParameterCount = m.invisibleAnnotableParameterCount
    to.visibleParameterAnnotations = m.visibleParameterAnnotations as Array<List<AnnotationNode>?>?
    to.invisibleParameterAnnotations = m.invisibleParameterAnnotations as Array<List<AnnotationNode>?>?
    val start = Label()
    to.visitCode()
    to.visitLabel(start)
    to.visitLineNumber(1, start)
    var slot = 0
    val slots = Type.getArgumentTypes(m.desc).map { t -> slot.also { to.visitVarInsn(t.getOpcode(Opcodes.ILOAD), it); slot += t.size } to t }
    to.visitMethodInsn(Opcodes.INVOKESTATIC, owner, m.name, m.desc, false)
    to.visitInsn(Type.getReturnType(m.desc).getOpcode(Opcodes.IRETURN))
    val end = Label()
    to.visitLabel(end)
    // The parameters are the first variables of the method.
    for ((i, t) in slots) m.localVariables.orEmpty().firstOrNull { it.index == i && it.desc == t.descriptor }?.let { to.visitLocalVariable(it.name, it.desc, it.signature, start, end, i) }
    to.visitMaxs(0, 0)
    to.visitEnd()
    return to
}
