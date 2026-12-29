// K2: accidental override: The following declarations have the same JVM signature (foo(Ljava/lang/String;I)Ljava/lang/String;)
interface A<T> { fun foo(t: T?, u: Int) = "A" }
interface B<T, U> { fun foo(t: T, u: U) = "B" }
class Z : A<String>, B<String, Int> { override fun foo(t: String, u: Int) = "Z" }
