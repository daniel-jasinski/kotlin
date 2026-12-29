// K2: accidental override: The following declarations have the same JVM signature (foo(Ljava/lang/String;I)Ljava/lang/String;)
interface A<T> { fun foo(t: T?, u: Int) = "A" }
class Z : A<String> { fun foo(t: String, u: Int) = "Z" }
