// K2: cannot change access privilege protected for 'accessor' in 'B'.
abstract class B { internal abstract val k: String }
class S : B() { override protected val k: String = "" }
