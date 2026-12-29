// FILE: a.kt
object KM : FT { override fun getD(): String { return "x" }; override fun getDE(): String = ""; override fun getIcon(): Any? = null; override fun isBinary(): Boolean = true; override fun isReadOnly(): Boolean = true; override fun getCharset(file: String, c: ByteArray): String? = null; override fun getName() = "K" }
// FILE: FT.java
import org.jetbrains.annotations.*;
public interface FT { @NonNls @NotNull String getName(); @NotNull String getD(); @NotNull String getDE(); Object getIcon(); boolean isBinary(); default boolean isReadOnly() { return false; } @Nullable default String getCharset(@NotNull String file, byte @NotNull [] c) { return null; } }
// FILE: box.kt
fun box() = "OK"
