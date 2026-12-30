// K2: accidental override: The following declarations have the same JVM signature (toArray([Ljava/lang/Object;)[Ljava/lang/Object;)
abstract class A : Collection<String> { fun <E> toArray(a: Array<E>): Array<in E> = TODO() }
