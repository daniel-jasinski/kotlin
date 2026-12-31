// K2: '@Volatile' annotation cannot be used on immutable properties.
class A { companion object { @field:Volatile val x = 1 } }
