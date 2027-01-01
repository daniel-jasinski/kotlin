// WITH_STDLIB
enum class Label { A, B }
class Part(val label: Label)
val field = "top"
class Encoded(val name: String, val field: Part) {
    val second get() = name == "x" && field.label == Label.B
    val third get() = field.label
    var fourth = 4
        get() = field + 1
        set(value) { field = value * 2 }
    val fifth: Int get() = this.field.label.ordinal
}
val top get() = field + "!"
fun box(): String {
    val e = Encoded("x", Part(Label.B)); e.fourth = 5
    return if ("${e.second} ${e.third} ${e.fourth} ${e.fifth} $top" == "true B 11 1 top!") "OK" else "${e.second} ${e.third} ${e.fourth} ${e.fifth} $top"
}
