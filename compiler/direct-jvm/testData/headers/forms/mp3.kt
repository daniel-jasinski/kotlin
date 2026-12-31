package forms.mp3
interface F { companion object { val NoOp: F = object : F {} } }
class M<T>(val a: Int, private val mf: F = F.NoOp, private val e: (Throwable) -> Unit = { it.printStackTrace(System.err) }) {
  constructor(a: Int, mf: F = F.NoOp, vararg c: String) : this(a, mf = mf)
  private val ct = java.util.concurrent.ConcurrentHashMap<String, Int>()
  private val h = mf.let { ct.size }
}
