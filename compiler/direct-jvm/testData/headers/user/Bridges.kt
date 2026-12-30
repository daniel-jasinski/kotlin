@file:JvmName("BridgeUser")

package user

import java.io.IOException
import library.*

class OfDefault : FromDefault<String>() { override fun a(x: String) = "U"; override fun b(x: String) = "U" }
class OfOpen : Open<String>() { override fun a(x: String) = "U"; override fun b(x: String) = "U"; override fun c(x: String?) = "U" }
class OfBounded : Bounded<String>() { override fun a(x: String) = "U" }
class OfUnits : Units() { override fun a(x: String, p: Unit) {} }
class OfBridged : HasFinalBridge() { override fun a(x: String) = "U" }

// A bridge throws what the supertype declares, or else what its target does.
class OnlySuper : Throwing<String, Int> { override fun go(a: String): Int = 1 }
class Both : Throwing<String, Int> { @Throws(IOException::class) override fun go(a: String): Int = 1 }
class Other : Between() { @Throws(RuntimeException::class) override fun go(a: String): Int = 1 }
class OfClass : AbstractThrowing<String>() { @Throws(IOException::class) override fun go(a: String?) {} }
class OnlyOwn : Comparable<OnlyOwn> { @Throws(IOException::class) @Mark override fun compareTo(other: OnlyOwn) = 0 }
interface Source<T> { @Throws(IOException::class) fun v(e: T): String }
class OfSource : Source<String> { override fun v(e: String): String = e }
interface Accessors<T> { @get:Throws(IOException::class) @set:Throws(IOException::class) var p: T }
class OfAccessors : Accessors<String> { override var p: String = "" }
abstract class OfCollection : Collection<String> {
    @Throws(IOException::class) @Mark override fun contains(element: String): Boolean = false
    @get:Throws(IOException::class) override val size: Int get() = 1
}
abstract class OfMap : Map<String, Int> { @Throws(IOException::class) override fun get(key: String): Int? = null }

// The refusals of a read-only collection take and return boxes.
abstract class Ints : List<Int>
abstract class IntSet : Set<Int>
abstract class Longs : Map<Int, Long>
abstract class Unsigned<T> : Map<T, UInt>
class ByMap(val m: Map<String, Double>) : Map<String, Double> by m
