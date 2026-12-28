import org.jetbrains.kotlin.load.java.JvmAbi
import org.jetbrains.org.objectweb.asm.MethodVisitor
import org.jetbrains.org.objectweb.asm.Opcodes.*

private const val objectDescriptor = "Ljava/lang/Object;"

/** The field layout and the two JVM entry points of a property are distinct.
 * A primitive implementing a generic property uses a wrapper getter and a bridge. */
internal class JvmProperty(val type: Ty, val overrides: Boolean, val erased: Boolean) {
    val field = jvmType(type)
    val result = if (erased) boxed(type) else field

    fun box(m: MethodVisitor) {
        if (result != field) m.visitMethodInsn(INVOKESTATIC,result.substring(1,result.lastIndex),
            "valueOf","($field)$result",false)
    }
}

internal fun boxed(type: Ty): String = when (type) {
    intType -> "Ljava/lang/Integer;"
    bool -> "Ljava/lang/Boolean;"
    Ty("kotlin/Char") -> "Ljava/lang/Character;"
    stringType -> "Ljava/lang/String;"
    else -> decline("Unsupported generic type argument $type")
}

internal fun classSignature(type: Ty): String {
    val raw = jvmType(type)
    if (type.args.isEmpty()) return raw
    return type.args.joinToString("", raw.dropLast(1)+"<",">;",transform=::boxed)
}

internal fun MethodVisitor.readProperty(
    owner: String, property: Def, receiver: Ty, type: Ty, contracts: InterfaceContracts
) {
    val viaInterface = contracts.isInterface(receiver)
    val origin = admitNotNull(property.tree)
    admit(!receiver.nullable && property.kind == "V" && origin.has(property.node,"val"))
    val getter = JvmAbi.getterName(property.name)
    val result = if (viaInterface) {
        admit(origin.kind[property.node] == "PROPERTY")
        val requirement = contracts.requirement(receiver,property)
        admit(type == requirement.type)
        if (requirement.erased) objectDescriptor else jvmType(type)
    } else {
        admit(property.home == receiver.key && origin.kind[property.node] == "VALUE_PARAMETER")
        val field = contracts.field(property.home,property.name)
        admit(type == field.type)
        field.result
    }
    visitMethodInsn(if (viaInterface) INVOKEINTERFACE else INVOKEVIRTUAL,owner,getter,"()$result",viaInterface)
    if (result == jvmType(type)) return
    val wrapper = boxed(type)
    val primitive = jvmType(type)
    val cast = if (type == intType && result == objectDescriptor) "java/lang/Number"
        else wrapper.substring(1,wrapper.lastIndex)
    if (result == objectDescriptor) visitTypeInsn(CHECKCAST,cast)
    if (primitive != wrapper) {
        val name = when (type) {
            intType -> "intValue"
            bool -> "booleanValue"
            else -> "charValue"
        }
        visitMethodInsn(INVOKEVIRTUAL,cast,name,"()$primitive",false)
    }
}


internal val Ty.referenceField: Boolean get() = jvmType(this).startsWith('L')

/** Allow only layouts whose erased descriptor, metadata name and equality
 * policy are known. In particular value classes, arrays, interfaces, generic
 * applications and nested binary names need separate rules. */
internal fun Index.checkFieldType(type: Ty) {
    if (type == intType || type == bool || type == stringType || type == Ty("kotlin/Char")) return
    admit(!type.nullable && !type.invalid && !type.open && type.args.isEmpty() && '.' !in type.key)
    val symbol = admitNotNull(get(type.key))
    admit(symbol.params.isEmpty())
    // A Java throwable cannot declare type parameters. The Java header
    // reader does not yet retain arity for arbitrary Java classes.
    val throwable = symbol.flavor == "JAVA" && type.key.startsWith("java/") &&
        asParent(type,"java/lang/Throwable") != null && !type.key.startsWith("java/lang/")
    admit(symbol.flavor == "ENUM_CLASS" || throwable) { "Unsupported property type $type" }
}
