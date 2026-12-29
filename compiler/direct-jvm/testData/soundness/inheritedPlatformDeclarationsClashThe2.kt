// K2: inherited platform declarations clash: The following declarations have the same JVM signature (foo(Ljava/lang/Object;)Ljava/lang/String;)
interface A { fun foo(t: Any?) = "A" }
interface B<T> { fun foo(t: T) = "B" }
class Z : A, B<String> { override fun foo(t: String) = "Z" }
