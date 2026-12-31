package forms.fi3
fun interface CP<T> : () -> T? { override fun invoke(): T? }
class V(val value: String)
object B {
    operator fun invoke(p: () -> String?) = 1
    operator fun invoke(p: CP<String>) = "2"
    operator fun invoke(p: String) = 3L
}
fun a(r: () -> V?) = B(CP { r()?.value })
fun b(r: () -> V?) = B { r()?.value }
