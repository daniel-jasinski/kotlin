package forms.slackB
fun interface CP<out T> : () -> T
object BA { operator fun invoke(p: () -> String?) = 1; operator fun invoke(p: CP<String>) = ""; operator fun invoke(t: String) = 3L }
fun f() = BA { "" }
fun g(x: () -> String) = BA(x)
fun h(x: CP<String>) = BA(x)
