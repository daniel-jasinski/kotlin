package forms.ga23
class K { fun x() = 1 }
fun K.koin(c: Int) = let { if (c > 0) it.x() else null } ?: 0
fun K.koin() = let { koin(1) }
