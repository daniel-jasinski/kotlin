// K2: '@Volatile' annotation cannot be used on delegated properties.
class A { @Volatile var x by lazy { 1 } }
