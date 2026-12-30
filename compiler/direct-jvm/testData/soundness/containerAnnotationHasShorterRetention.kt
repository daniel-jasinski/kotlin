// K2: container annotation '/Jc' has shorter retention ('SOURCE') than the repeatable annotation '/Jr' ('RUNTIME').
@Retention(AnnotationRetention.SOURCE) annotation class Jc(val value: Array<Jr>)
@JvmRepeatable(Jc::class) annotation class Jr(val i: Int)
