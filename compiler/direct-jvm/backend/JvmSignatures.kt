import org.jetbrains.kotlin.codegen.state.md5base64
import org.jetbrains.kotlin.load.java.JvmAbi

// A JVM descriptor describes storage and invocation. Generic signatures and
// Kotlin value-class mangling still need the type before erasure.
internal fun internalName(t: Ty): String {
    admit(!t.invalid && !t.variable && !t.platform && !t.enhanced)
    admit(!t.key.startsWith("kotlin/") && '/' in t.key)
    return t.key.replace('.', '$')
}
internal fun jvmType(t: Ty): String = when {
    t.variable || t.key == anyType.key -> OBJECT
    t == longType -> "J"
    t.key == "kotlin/String" -> "Ljava/lang/String;"
    t == intType -> "I"
    t == bool -> "Z"
    t.key == "kotlin/Char" && !t.nullable -> "C"
    else -> "L${internalName(t)};"
}
internal val longType = Ty("kotlin/Long")
internal fun Index.unboxes(t: Ty): Boolean {
    val field = get(t.key)?.underlying ?: return false
    admit(field == stringType && t.args.isEmpty())
    return true
}

internal fun Index.storage(t: Ty) = if (unboxes(t)) STRING else jvmType(t)

internal fun Def.descriptor(index: Index? = null): String {
    fun desc(t: Ty) = index?.storage(t) ?: jvmType(t)
    return params.joinToString("", "("+ext?.let(::desc).orEmpty(), ")") { desc(it.type) } + desc(type)
}

internal class MethodEntry(val name: String, val descriptor: String)

internal fun Def.entry(index: Index): MethodEntry {
    val desc = descriptor(index)
    return MethodEntry(binaryName(index),desc)
}

private fun Def.binaryName(index: Index): String {
    if (params.none { index.unboxes(it.type) }) return name
    admit(ext == null && vars.isEmpty() && params.none { index.unboxes(it.type) && it.type.nullable })
    val input = params.joinToString("") {
        if (index.unboxes(it.type)) "L"+it.type.key.replace('/','.')+";" else "_"
    }
    return name+"-"+md5base64(input)
}
internal fun Def.signature(): String? {
    if (vars.isEmpty() && type.args.isEmpty() && params.all { it.type.args.isEmpty() }) return null
    admit(ext == null)
    admit(vars.all { it.value == anyType.optional() && identifiers.matches(it.key.key) })
    fun signature(t: Ty) = if (t.variable) "T${t.key};" else classSignature(t)
    val prefix = if (vars.isEmpty()) "" else vars.keys.joinToString("", "<", ">") { "$it:Ljava/lang/Object;" }
    return prefix +
        params.joinToString("", "(", ")") { signature(it.type) } + signature(type)
}

internal fun genericSignature(type: Ty): String {
    if (type.variable) return "T${type.key};"
    if (type.args.isEmpty()) return jvmType(type)
    return type.args.joinToString("", "L${type.key.binary()}<",">;",transform=::genericSignature)
}

internal fun List<Ty>.signaturePrefix(): String =
    if (isEmpty()) "" else joinToString("", "<", ">") { "${it.key}:$OBJECT" }

internal fun MemberAbi.member(d: Def): String {
    val base = if (d.kind == "V") JvmAbi.getterName(d.name) else d.name
    if (value(Ty(d.home))) return "$base-impl"
    if (!value(d.type)) return base
    admit(d.ext == null && d.params.all { it.type == stringType })
    val signature = "_".repeat(d.params.size) + ":L" + d.type.key.replace('/', '.') + ";"
    return base + "-" + md5base64(signature)
}
