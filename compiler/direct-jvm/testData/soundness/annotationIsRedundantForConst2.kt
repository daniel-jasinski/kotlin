// K2: '@JvmStatic' annotation is redundant for const or '@JvmField' properties.
class C { companion object { @JvmStatic @JvmField val x = 1 } }
