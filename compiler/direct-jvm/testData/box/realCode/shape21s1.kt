// FILE: a.kt
interface El; interface St<T : El>
class I : SF<String> { override fun createStub(p: String, ps: St<*>?): String = p }
class I2 : SF<String> { override fun createStub(p: String, ps: St<out El>?): String = p  }
fun box() = "OK"
// FILE: SF.java
import org.jetbrains.annotations.*;
public interface SF<T> { @NotNull T createStub(@NotNull T p, @Nullable St<? extends El> ps);  }
