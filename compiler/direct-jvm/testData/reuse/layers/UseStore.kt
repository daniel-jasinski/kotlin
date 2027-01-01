package layers.use

import layers.Amount
import layers.Registry
import layers.Store

class Sizes : Store<String, Int>(mapOf("a" to 1)) {
    override fun set(key: String, value: Int) { if (accept(value)) super.set(key, value + initial.size) }
    override fun accept(value: Int) = value > 0
}

fun fill(): Int { val sizes = Sizes(); sizes["b"] = 2; sizes["c"] = -2; return sizes.keys().size + sizes.changes }
fun remember(name: String) { Registry.last = name; Registry.prices[name] = Amount(2) }
