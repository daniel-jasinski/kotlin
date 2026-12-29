// FILE: KD.java
import org.jetbrains.annotations.*;
public interface KD { @NotNull CharSequence getRt(); }
// FILE: FI.java
import org.jetbrains.annotations.*;
public abstract class FI { @Nullable public CharSequence getRt() { return null; } }
// FILE: CI.java
public class CI extends FI implements KD {}
// FILE: a.kt
class KI : CI()
fun f(c: KI): Int = c.rt.length
fun box() = "OK"
