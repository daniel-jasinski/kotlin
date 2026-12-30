// K2: initializer type mismatch: expected 'Holder<String>', actual 'Holder<Nothing?>'.
// FILE: Box.java
public class Box<T> {
    public T value;
    public Box(T value) { this.value = value; }
}
// FILE: main.kt
class Holder<T>(val box: Box<T>)
val holder: Holder<String> = Holder(Box(null))
