// K2: argument type mismatch: actual type is 'Box<String?>', but 'Box<String!>!' was expected.
// FILE: Box.java
public class Box<T> {
    public T value;
    public Box(T value) { this.value = value; }
}
// FILE: Uses.java
import org.jetbrains.annotations.*;

public class Uses {
    public static <T extends @Nullable Object> void use(Box<T> box) {}
}
// FILE: main.kt
fun test() { Uses.use<String>(Box<String?>(null)) }
