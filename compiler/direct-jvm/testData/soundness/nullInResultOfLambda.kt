// K2: return type mismatch: expected 'Box<String>', actual 'Box<Nothing?>'.
// FILE: Box.java
public class Box<T> {
    public T value;
    public Box(T value) { this.value = value; }
}
// FILE: main.kt
fun <T> make(box: () -> Box<T>) {}
fun test() { make<String> { Box(null) } }
