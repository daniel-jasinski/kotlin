// K2: object 'J' is not abstract and does not implement abstract member
open class F { final override fun toString() = "OK" }
interface I { override fun toString(): String }
object J : I
class K : F(), I by J
