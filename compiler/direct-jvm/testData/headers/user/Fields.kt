package user

class Private {
    private companion object { const val A = "a"; internal const val B = 1; private const val C = 2; val d = 3; @JvmField val e = "e"; lateinit var l: String }
    fun f() = A + B + C + d + e + l
}
class OnlyConstant { private companion object { const val A = "a" } }
interface PrivateInInterface { private companion object { const val A = "a"; internal const val B = 1 } }
interface InInterface { companion object { const val A = 1; private const val B = 2 } }

// The fields for a companion object stand where the source has it, and enum entries behind the others.
class First { companion object { const val A = 1 }; @JvmField val x = 1; @JvmField val y = 2; lateinit var z: String }
class Last(m: Byte = 1) { constructor(a: Byte, b: String) : this(a); @JvmField val q = 1; companion object { const val Z: Byte = 0 } }
enum class Entries(@JvmField val a: Int) { A(1), B(2); @JvmField val z = 1; companion object { const val C = 1; @JvmField val d = "" } }
object Single { @JvmField val a = 1; const val B = 1; lateinit var c: String }
sealed class Named(@JvmField val q: Int) { object P : Named(1); companion object Other { @JvmField var u = 1 } }
