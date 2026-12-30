// K2: inherited platform declarations clash: The following declarations have the same JVM signature (foo(Ljava/lang/Object;)Ljava/lang/String;)
interface A<T> { fun foo(t: T) = "A" }
interface B { fun foo(t: Any) = "B" }
class Z : A<String>, B
