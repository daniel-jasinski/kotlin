// K2: cannot change access privilege internal for 'accessor' in 'B'.
abstract class B { protected abstract val k: String }
class S : B() { override internal val k: String = "" }
