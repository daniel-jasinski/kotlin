// K2: conflicting declarations:
class Koin { class N { companion object { fun q() = 1 } } }
class S { val N = 2 }
val Koin = S()
fun f(): Int = Koin.N.q()
