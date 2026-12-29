// K2: class 'I' is not abstract and does not implement abstract member
class I : SF { override fun nm(o: String?, ex: Array<out String>?): String = "" }
// FILE: SF.java
import org.jetbrains.annotations.*;
public interface SF { @NotNull String nm(@Nullable String o, @Nullable String[] ex); }
