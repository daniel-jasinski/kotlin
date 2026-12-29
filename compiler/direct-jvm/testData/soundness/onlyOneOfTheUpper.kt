// K2: only one of the upper bounds can be a class.
interface I
open class F<P>(val data: List<P>) where P : Enum<P>, P : Any?
