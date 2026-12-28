import java.net.URI
import java.nio.file.FileSystems
import java.nio.file.Files
import org.jetbrains.org.objectweb.asm.ClassReader
import org.jetbrains.org.objectweb.asm.Opcodes
import org.jetbrains.org.objectweb.asm.Type
import org.jetbrains.org.objectweb.asm.tree.ClassNode

// Record unsupported overloads too. They must block an accidental selection
// of a Kotlin extension or a different overload. Platform reference types,
// generic signatures and synthetic Java properties need type enhancement.
private fun primitive(type: Type): Ty = when (type.sort) {
    Type.VOID -> unit
    Type.BOOLEAN -> bool
    Type.BYTE -> Ty("kotlin/Byte")
    Type.CHAR -> Ty("kotlin/Char")
    Type.SHORT -> Ty("kotlin/Short")
    Type.INT -> intType
    Type.LONG -> Ty("kotlin/Long")
    Type.FLOAT -> Ty("kotlin/Float")
    Type.DOUBLE -> Ty("kotlin/Double")
    else -> unknown
}

// Unannotated Java reference types have a flexible nullability range.
// Deliberately leave generic, enhanced and collection signatures unresolved.
private fun javaType(type: Type, plain: Boolean): Ty {
    if (type.sort != Type.OBJECT || !plain) return primitive(type)
    val key = when (type.internalName) {
        "java/lang/String" -> "String"
        "java/lang/Integer" -> "Int"
        "java/lang/Character" -> "Char"
        "java/lang/Object" -> "Any"
        "java/lang/Boolean", "java/lang/Byte", "java/lang/Short", "java/lang/Long",
        "java/lang/Float", "java/lang/Double", "java/lang/CharSequence" -> type.className.substringAfterLast('.')
        else -> return unknown
    }
    return Ty("kotlin/$key",platform=true)
}

private fun String.javaId() = replace('$','.')

fun addJava(index: Index, node: ClassNode) {
    if (node.access and Opcodes.ACC_PUBLIC == 0) return
    val owner = node.name.javaId()
    if (index.get(owner) != null) return
    val c = ClassInfo(owner, flavor = "JAVA")
    index.define(c)
    node.superName?.let { c.parents.add(Ty(it.javaId())) }
    for (name in node.interfaces) c.parents.add(Ty(name.javaId()))
    for (m in node.methods) {
        if (m.access and Opcodes.ACC_PUBLIC == 0 || m.access and Opcodes.ACC_SYNTHETIC != 0 || m.name.startsWith('<')) continue
        val origin = if (m.access and Opcodes.ACC_STATIC != 0) "static" else "java"
        val plain = m.signature == null && m.access and Opcodes.ACC_VARARGS == 0 &&
            m.visibleAnnotations.isNullOrEmpty() && m.invisibleAnnotations.isNullOrEmpty() &&
            m.visibleTypeAnnotations.isNullOrEmpty() && m.invisibleTypeAnnotations.isNullOrEmpty() &&
            m.visibleParameterAnnotations == null && m.invisibleParameterAnnotations == null
        // Object methods on interfaces map to Any. A concrete Java
        // override inherits the non-null contract of Any.toString.
        if (origin == "java" && m.name == "toString" && m.desc == "()Ljava/lang/String;") {
            val mapped = node.access and Opcodes.ACC_INTERFACE != 0
            val result = if (mapped) stringType else stringType.copy(enhanced=true)
            val id = if (mapped) "kotlin/Any.toString" else "$owner.toString"
            index.add(Def(owner,m.name,"F",result,id=id,origin=origin))
            continue
        }
        val result = if (m.signature == null) javaType(Type.getReturnType(m.desc),plain) else unknown
        val parameters = Type.getArgumentTypes(m.desc).mapIndexed { i, t -> Parameter("p$i", javaType(t,plain)) }
        index.add(Def(owner, m.name, "F", result, parameters, origin = origin))
    }
    for (field in node.fields) {
        if (field.access and Opcodes.ACC_PUBLIC == 0) continue
        val origin = if (field.access and Opcodes.ACC_STATIC != 0) "static" else "java"
        index.add(Def(owner, field.name, "V", primitive(Type.getType(field.desc)), origin = origin))
    }
}

fun readPlatform(index: Index) {
    val root = FileSystems.getFileSystem(URI.create("jrt:/")).getPath("/modules/java.base")
    val exports = Any::class.java.module.descriptor.exports().filter { !it.isQualified }
    for (pkg in exports.sortedBy { it.source() }) {
        Files.list(root.resolve(pkg.source().replace('.','/'))).use { paths ->
            paths.filter { it.toString().endsWith(".class") }.sorted().forEach { path ->
                val cls = ClassNode()
                ClassReader(Files.readAllBytes(path)).accept(cls, ClassReader.SKIP_DEBUG or ClassReader.SKIP_CODE or ClassReader.SKIP_FRAMES)
                addJava(index, cls)
            }
        }
    }
}
