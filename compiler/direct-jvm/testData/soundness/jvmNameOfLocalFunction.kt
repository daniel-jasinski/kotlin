// K2: '@JvmName' annotation is not applicable to this declaration.
fun test() { @JvmName("other") fun local() {}; local() }
