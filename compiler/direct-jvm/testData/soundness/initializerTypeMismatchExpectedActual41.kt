// K2: initializer type mismatch: expected 'Int', actual 'SoftReference<String?>'.
import java.lang.ref.SoftReference
fun f(s: String?) { val c: Int = SoftReference(s) }
