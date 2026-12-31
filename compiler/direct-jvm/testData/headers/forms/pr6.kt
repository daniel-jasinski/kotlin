package forms.pr6
import java.util.function.Function
class L<E>(val e: E) {
    fun <V> map(f: Function<in E, V>): V = f.apply(e)
    fun <V> mbp(f: Function<in E, V>): Pair<String, V> = Pair("one", f.apply(e))
    fun <V> mcp(f: Function<in E, V>): Pair<String, V> = "one" to f.apply(e)
}
