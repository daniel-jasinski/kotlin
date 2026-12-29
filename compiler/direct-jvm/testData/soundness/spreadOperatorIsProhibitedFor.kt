// K2: spread operator is prohibited for arguments to signature-polymorphic calls.
fun interface F { fun f(); fun getFunctionDelegate(): Function<*> = {} }
