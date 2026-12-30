// K2: argument type mismatch: actual type is 'List<Box<out String?>>', but 'List<Box<String>>' was expected.
// FILE: Box.java
public class Box<T> {
    public T value;
    public Box(T value) { this.value = value; }
}
// FILE: main.kt
fun <T> all(boxes: List<Box<T>>) {}
fun test() { all<String>(listOf(Box("a"), Box(null))) }
