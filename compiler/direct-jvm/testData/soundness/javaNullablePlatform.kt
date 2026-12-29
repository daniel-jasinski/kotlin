// K2: only safe (?.) or non-null asserted (!!.) calls are allowed on a nullable receiver.
// FILE: J.java
import org.jetbrains.annotations.Nullable;
public class J { @Nullable public String open() { return null; } }
// FILE: a.kt
fun f(j: J) = j.open().length
