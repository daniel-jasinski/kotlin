package forms.jsonD
interface P<A> { fun f(x: A): Int }
interface Q { fun f(x: Int): Int }
abstract class S : P<Int>, Q
