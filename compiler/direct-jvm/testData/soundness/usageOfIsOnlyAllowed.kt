// K2: usage of '@JvmDefaultWithCompatibility' is only allowed with '-jvm-default=no-compatibility' option.
@JvmDefaultWithCompatibility interface I { fun f() = 1 }
class C : I
