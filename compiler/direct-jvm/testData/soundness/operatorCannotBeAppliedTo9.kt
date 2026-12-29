// K2: operator '==' cannot be applied to 'A.Nested' and 'Int'.
import A.Nested
class A { private class Nested { companion object { operator fun invoke(i: Int) = i } } }
fun box() = Nested(42) == 42
