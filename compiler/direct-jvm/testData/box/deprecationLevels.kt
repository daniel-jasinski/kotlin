// WITH_STDLIB
@Deprecated("Use the other one", ReplaceWith("size(x)"), DeprecationLevel.HIDDEN) fun size(x: Any) = 1
fun size(x: CharSequence) = 2
@Deprecated("Never", level = DeprecationLevel.ERROR) fun never() = 0

class Box {
    @Deprecated("Gone", level = DeprecationLevel.HIDDEN) fun name(): String = "member"
    @Deprecated("Gone", level = DeprecationLevel.HIDDEN) val label: String get() = "member"
}
fun Box.name() = "extension"
val Box.label get() = "extension"

interface Old { @Deprecated("Bad", level = DeprecationLevel.ERROR) fun old(): Int }
class New : Old { override fun old() = 3 }

fun box(): String {
    check(size("a") == 2 && Box().name() == "extension" && Box().label == "extension" && New().old() == 3)
    val hidden = Box::class.java.getMethod("name")
    check(hidden.isSynthetic && hidden.invoke(Box()) == "member")
    return "OK"
}
