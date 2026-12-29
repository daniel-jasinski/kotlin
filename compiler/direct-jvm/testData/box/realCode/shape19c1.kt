// FILE: a.kt
class O(private val delegate: CB) : DB() { public override fun getDelegate(): CB = delegate }
// FILE: CB.java
public interface CB { }
// FILE: DB.java
import org.jetbrains.annotations.*;
public abstract class DB { @NotNull protected abstract CB getDelegate(); }
// FILE: box.kt
fun box() = "OK"
