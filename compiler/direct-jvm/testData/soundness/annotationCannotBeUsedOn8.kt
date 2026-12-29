// K2: '@Volatile' annotation cannot be used on immutable properties.
annotation class A(@Volatile val x: Int, @Transient val y: Int)
