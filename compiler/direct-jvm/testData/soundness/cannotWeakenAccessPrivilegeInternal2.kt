// K2: cannot weaken access privilege internal for 'f' in 'I'.
open class P { internal open fun f() {} }
interface I { fun f() }
abstract class Q : P(), I
