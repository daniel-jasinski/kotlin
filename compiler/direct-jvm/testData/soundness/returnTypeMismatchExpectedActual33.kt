// K2: return type mismatch: expected 'String?', actual 'CharSequence'.
// FILE: KD.java
import org.jetbrains.annotations.*;
public interface KD { @NotNull CharSequence getRt(); }
// FILE: FI.java
public abstract class FI { public CharSequence getRt() { return null; } }
// FILE: a.kt
class CI : FI(), KD
fun f(c: CI): String? = c.rt
fun box() = "OK"
