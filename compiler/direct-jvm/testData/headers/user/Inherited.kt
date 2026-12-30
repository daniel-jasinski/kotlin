package headers.inherited

import java.io.IOException
import java.util.concurrent.Callable

// The function for the component of an internal property has the name of the module, also when the property is published.
data class Components(internal val a: List<String>, val b: Int, @PublishedApi internal val c: Int, internal val d: UInt)

interface Extracts<T> {
    @Throws(IOException::class) fun extract(x: String): T? = null
    @get:Throws(IOException::class) val p: Int get() = 1
}

class Copies : Extracts<Int>
abstract class OpenCopies<T : Any> : Extracts<T>
interface Between : Extracts<Int>
class ByValue(e: Extracts<Int>) : Extracts<Int> by e

// A bridge names the exceptions of the function that it calls, not those of Java.
class Called : Callable<String> { override fun call() = "" }
class CalledAndThrows : Callable<String> { @Throws(IOException::class) override fun call() = "" }
interface Generic<T> { @Throws(IOException::class) fun f(x: T): T }
class OfGeneric : Generic<String> { override fun f(x: String) = x }
