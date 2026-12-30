// K2: argument type mismatch: actual type is 'Box<Nothing?>', but 'Box<String>' was expected.
// FILE: Box.java
public class Box<T> {
    public T value;
    public Box(T value) { this.value = value; }
}
// FILE: main.kt
fun <T> use(box: Box<T>) {}
fun test() { use<String>(Box(null)) }
