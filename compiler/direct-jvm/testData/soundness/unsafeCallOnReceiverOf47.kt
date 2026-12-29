// K2: unsafe call on receiver of nullable type 'CharSequence?'. Consider using a safe call '?.' or non-null asserted call '!!.'.
// FILE: CD.java
import org.jetbrains.annotations.*;
public interface CD { @Nullable CharSequence getRt(); }
// FILE: KD.java
import org.jetbrains.annotations.*;
public interface KD extends CD { @NotNull @Override CharSequence getRt(); }
// FILE: FI.java
import org.jetbrains.annotations.*;
public abstract class FI implements CD { private CharSequence r; @Override public CharSequence getRt() { return r; } public void setRt(@NotNull CharSequence x) { r = x; } }
// FILE: CI.java
public class CI extends FI implements KD { }
// FILE: a.kt
fun f(c: FI): Int = c.getRt().length
fun box() = "OK"
