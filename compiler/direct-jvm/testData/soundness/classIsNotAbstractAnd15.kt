// K2: class 'K' is not abstract and does not implement abstract member
// FILE: KD.java
import org.jetbrains.annotations.*;
public interface KD { @NotNull CharSequence getRt(); }
// FILE: FI.java
public abstract class FI { public abstract CharSequence getRt(); }
// FILE: CI.java
public abstract class CI extends FI implements KD { abstract void f(); }
// FILE: a.kt
class K : CI() { override fun f() {} }
fun box() = K().rt.toString()
