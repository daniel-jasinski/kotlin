// K2: receiver type 'Array<out G?>' contains out projection which prohibits the use of 'fun set(index: Int, value:
class G
fun g(i: Int): G? = G()
fun f(c: Array<out G?>) { for (i in c.indices) c[i] = g(i) }
