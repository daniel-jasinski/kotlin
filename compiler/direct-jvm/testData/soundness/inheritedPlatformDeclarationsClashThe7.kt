// K2: inherited platform declarations clash: The following declarations have the same JVM signature (getP(Ljava/lang/Object;)I)
interface A<T> { val T.p: Int get() = 1 }
interface B { val Any.p: Int get() = 2 }
class Z : A<String>, B
