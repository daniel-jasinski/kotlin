annotation class A
class C { @get:[A JvmName("a")] val x = 1; @[JvmName("a")] fun y() = 1 }
