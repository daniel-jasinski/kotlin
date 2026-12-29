// FILE: a.kt
class I : SF { override fun nm(o: String?, ex: Array<out String?>): String = "" }
// FILE: SF.java
import org.jetbrains.annotations.*;
public interface SF { String nm(String o, @Nullable String @NotNull [] ex); }
// FILE: box.kt
fun box() = "OK"
