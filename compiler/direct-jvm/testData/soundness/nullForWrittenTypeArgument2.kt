// K2: argument type mismatch: actual type is 'Box<String?>', but 'Box<String>' was expected.
// FILE: Box.java
public class Box<T> {
    public T value;
    public Box(T value) { this.value = value; }
}
// FILE: main.kt
class Holder<T>(val box: Box<T>)
fun test(text: String?) = Holder<String>(Box(text))
