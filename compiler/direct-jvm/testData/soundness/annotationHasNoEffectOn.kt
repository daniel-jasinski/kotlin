// K2: '@Synchronized' annotation has no effect on value classes.
@JvmInline value class V(val x: Int) { @Synchronized fun f() {} }
