annotation class A
class C { @[A] @receiver:[A] fun Int.x() = 1; fun @receiver:[A] Int.y() = 1; fun @[A] Int.z() = 1 }
