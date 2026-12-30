// K2: accidental override: The following declarations have the same JVM signature (foo(Ljava/lang/Object;)Ljava/lang/String;)
open class B<U> { fun foo(u: U) = "B" }
class Z : B<Int>() { fun foo(u: Any) = "Z" }
