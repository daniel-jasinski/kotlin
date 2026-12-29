// FILE: a.kt
class I : SF { override fun nm(o: String?, ex: Array<out String?>?): String = "" }
// FILE: SF.java
import org.jetbrains.annotations.*;
public interface SF { @NotNull String nm(@Nullable String o, @Nullable String[] ex); }
// FILE: box.kt
fun box() = "OK"
