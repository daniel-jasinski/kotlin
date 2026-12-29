// K2: cannot change access privilege internal for 'k' in 'B'.
abstract class B { protected abstract fun k(): String }
class S : B() { override internal fun k(): String = "" }
