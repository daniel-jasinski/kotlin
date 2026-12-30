// OPTIONS: -Xjsr305=strict
// ACCEPTED: nothing of JSR 305 is used
fun f(n: lib.Nick) = n.plain(null)
// REFUSED: nickname of a nullable type
fun f(n: lib.Nick) = n.get().length
// REFUSED: default of a class
fun f(n: lib.Def) = n.take(null)
// REFUSED: override of a member with a default
class C : lib.Def() { override fun get(): String? = null }
