package forms.nl13
class A { var q: ((String) -> Unit)? = null; fun f() { (q ?: { println(it) }).invoke("a"); q = q ?: { println(it) } } }
