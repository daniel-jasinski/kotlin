// FILE: a.kt
class O(delegate: CB) : DB() { private val delegate = delegate; override fun getDelegate() = delegate }
// FILE: CB.java
public interface CB { }
// FILE: DB.java
public abstract class DB { protected abstract CB getDelegate(); }
// FILE: box.kt
fun box() = "OK"
