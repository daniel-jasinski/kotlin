// K2: 'public' function exposes its 'private-in-class' return type 'E'.
package p
import p.A.E.X
class A { private enum class E { X, Y }; fun g() { println(E.X) } }
fun f() = X
