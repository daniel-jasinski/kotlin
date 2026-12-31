// K2: conflicting declarations:
class Koin { companion object { val length = "" } }
val Koin = "s"
fun f(): String = Koin.length
