// K2: non-suspend function 'g' cannot override suspend function 'suspend fun g(): Unit' defined in 'A'.
interface A { suspend fun g() }
class B : A { override fun g() {} }
