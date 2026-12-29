// K2: class 'I' is not abstract and does not implement abstract member
interface El; interface St<T : El>
class I : SF<String> { override fun createStub(p: String, ps: St<*>?): String = p; override fun nm(o: String?, ex: Array<out String>?): String = "" }
class I2 : SF<String> { override fun createStub(p: String, ps: St<out El>?): String = p; override fun nm(o: String?, ex: Array<String>?): String = "" }
fun box() = "OK"
// FILE: SF.java
import org.jetbrains.annotations.*;
public interface SF<T> { @NotNull T createStub(@NotNull T p, @Nullable St<? extends El> ps); @NotNull String nm(@Nullable String o, @Nullable String[] ex); }
