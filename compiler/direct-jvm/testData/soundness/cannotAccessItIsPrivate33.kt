// K2: cannot access 'class E : Any': it is private in 'p.A'.
package p
import p.A.E
class A { private class E; fun g() { println(E()) } }
fun f() { E() }
