// K2: inherited platform declarations clash: The following declarations have the same JVM signature (foo(Ljava/lang/Object;I)Ljava/lang/String;)
interface A<T> { fun foo(t: T, u: Int) = "A" }
interface B<U> { fun foo(t: Any, u: U) = "B" }
class Z : A<String>, B<Int> { override fun foo(t: String, u: Int) = "Z" }
