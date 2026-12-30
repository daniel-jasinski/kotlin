// OPTIONS: -Xjdk-release=17 -jvm-target=17
// ACCEPTED: API of the version
fun f(l: List<String>, r: java.util.random.RandomGenerator, s: java.util.stream.Stream<String>) = l.map { it.length } + r.nextInt() + s.toList().size
fun g(l: MutableList<String>) = l.removeFirst()
class C : AbstractList<Int>(), java.io.Serializable { override val size get() = 1; override fun get(index: Int) = 2 }
val client = java.net.http.HttpClient.newHttpClient()
val button = javax.swing.JButton("x")
// REFUSED: later class
fun f(l: java.util.SequencedCollection<String>) = l
// REFUSED: later method
fun t(x: Thread) = x.threadId()
// REFUSED: later method of a supertype
fun f(l: java.util.ArrayList<String>): String = l.getFirst()
