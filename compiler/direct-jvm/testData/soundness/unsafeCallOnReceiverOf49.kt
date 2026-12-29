// K2: unsafe call on receiver of nullable type 'CharSequence?'. Consider using a safe call '?.' or non-null asserted call '!!.'.
// FILE: KD.java
import org.jetbrains.annotations.*;
public interface KD { @Nullable CharSequence getRt(); }
// FILE: FI.java
public abstract class FI { public CharSequence getRt() { return null; } }
// FILE: CI.java
public class CI extends FI implements KD {}
// FILE: a.kt
fun f(c: CI): Int = c.rt.length
fun box() = "OK"
