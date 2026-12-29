// K2: 'A' inherits conflicting members: 'fun invoke(): Unit' defined in 'A', 'suspend fun invoke(): Unit' defined in 'A'.
suspend fun s() {}
interface A : () -> Unit, suspend () -> Unit
