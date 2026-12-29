// K2: this type does not have a constructor.
class A : (suspend () -> Unit)() { override suspend fun invoke() {} }
