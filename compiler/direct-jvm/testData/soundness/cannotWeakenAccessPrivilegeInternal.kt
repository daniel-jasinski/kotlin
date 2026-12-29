// K2: cannot weaken access privilege internal for 'accessor' in 'I'.
class C(protected open val a: Int, final val b: Int, override internal val c: Int) : I
interface I { val c: Int }
