// WITH_STDLIB
private val a = listOf(B, "x")
val length = B.length
val chosen = when (1) { ONE -> "one"; else -> "no" }

object Holder {
    val byName = VALUE + 1
    val byThis = this.VALUE
    val byObject = Holder.VALUE
    val assigned: Int
    init { assigned = VALUE }
    val inLambda = run { TEXT }
    const val VALUE = 1
    private const val TEXT = "t"
}

class WithCompanion(val x: Int = LATER) {
    val own = LATER
    companion object {
        val sum = WithCompanion().x + LATER
        const val LATER = 5
    }
}

private const val B = "b"
const val ONE = 1

fun box(): String {
    if (a != listOf("b", "x") || length != 1 || chosen != "one") return "top level: $a $length $chosen"
    val values = listOf(Holder.byName, Holder.byThis, Holder.byObject, Holder.assigned, Holder.inLambda)
    if (values != listOf(2, 1, 1, 1, "t")) return "object: $values"
    if (WithCompanion.sum != 10 || WithCompanion().own != 5) return "companion: ${WithCompanion.sum}"
    return "OK"
}
