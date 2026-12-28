import org.jetbrains.org.objectweb.asm.MethodVisitor
import org.jetbrains.org.objectweb.asm.Opcodes.*

internal fun Index.checkArgument(actual: Ty, formal: Ty, expected: Ty, constructor: Boolean) {
    when {
        actual == bottom.optional() -> admit(expected.nullable && expected.referenceField)
        formal.variable -> admit(!unboxes(actual) && actual.referenceField &&
                (!constructor || actual == expected || actual.optional() == expected))
        else -> admit(actual == expected || actual.optional() == expected)
    }
}

internal fun MemberAbi.coerce(m: MethodVisitor, from: Ty, to: Ty) {
    if (from == to) return
    if (from == stringType && to == Ty("kotlin/CharSequence")) {
        m.visitTypeInsn(CHECKCAST, owner(to))
        return
    }
    admit(value(from) && index.asParent(from, to.key) == to && !value(to)) { "Unsupported conversion $from to $to" }
    box(m, from)
}

internal fun MemberAbi.box(m: MethodVisitor, t: Ty) {
    if (value(t)) m.visitMethodInsn(INVOKESTATIC, owner(t), "box-impl", "($STRING)L${owner(t)};", false)
}
