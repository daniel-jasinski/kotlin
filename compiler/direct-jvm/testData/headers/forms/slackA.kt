package forms.slackA
interface CP<out T> : () -> T
object BA { operator fun invoke(p: () -> String?) = 1; operator fun invoke(p: CP<String>) = 2; operator fun invoke(t: String) = 3 }
fun f() = BA { "" }
