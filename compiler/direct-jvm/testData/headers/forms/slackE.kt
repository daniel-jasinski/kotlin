package forms.slackE
fun interface CP<out T> { operator fun invoke(): T }
object BA { operator fun invoke(p: () -> String?) = 1; operator fun invoke(p: CP<String>) = "" }
fun g() = BA { "a" }
fun h(x: () -> String) = BA(x)
fun i(x: () -> String?) = BA(x)
