// K2: 'C' inherits conflicting members: 'suspend fun invoke(): Unit' defined in 'C', 'fun invoke(): Unit' defined in 'C'.
interface C : suspend () -> Unit, () -> Unit
