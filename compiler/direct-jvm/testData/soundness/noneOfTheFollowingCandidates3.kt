// K2: none of the following candidates is applicable
import java.lang.Object
fun g(vararg f: Object?) { ArrayList<Object>(f.map { it }) }
