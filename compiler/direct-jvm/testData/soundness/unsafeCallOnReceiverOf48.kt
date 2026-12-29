// K2: unsafe call on receiver of nullable type 'CharSequence?'. Consider using a safe call '?.' or non-null asserted call '!!.'.
// FILE: KD.java
import org.jetbrains.annotations.*;
public interface KD { @Nullable CharSequence getRt(); }
// FILE: FI.java
public abstract class FI { public CharSequence getRt() { return null; } }
// FILE: a.kt
class CI : FI(), KD
fun f(c: CI): Int = c.rt.length
fun box() = "OK"
