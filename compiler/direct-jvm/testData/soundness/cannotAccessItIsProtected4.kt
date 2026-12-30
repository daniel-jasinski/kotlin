// K2: cannot access 'constructor(): Tok': it is protected in 'Tok'.
open class Tok { protected fun k() = 1; protected constructor() }
inline fun f() = Tok()
