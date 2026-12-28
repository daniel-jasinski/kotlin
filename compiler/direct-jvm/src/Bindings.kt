// Append-only pages avoid a Site allocation for each read. Declarations,
// source trees and types are shared. Argument evidence exists only for calls.
// Materialize rows just for the differential comparison, outside the timer.
class CallTypes(val names: List<String>, val inputs: List<Ty>, val formals: List<Ty>)

class Bindings : Iterable<Site> {
    private class Page {
        val trees = arrayOfNulls<Tree>(SIZE)
        val offsets = IntArray(SIZE)
        val symbols = arrayOfNulls<Def>(SIZE)
        val results = arrayOfNulls<Ty>(SIZE)
        val dispatch = arrayOfNulls<Ty>(SIZE)
        val extensions = arrayOfNulls<Ty>(SIZE)
        val calls = arrayOfNulls<CallTypes>(SIZE)
    }
    private val pages = ArrayList<Page>()
    var size = 0
        private set

    fun add(tree: Tree, at: Int, symbol: Def, result: Ty, dispatch: Ty? = null,
            extension: Ty? = null, call: CallTypes? = null) {
        val i = size % SIZE
        if (i == 0) pages.add(Page())
        val page = pages.last()
        page.trees[i] = tree
        page.offsets[i] = at
        page.symbols[i] = symbol
        page.results[i] = result
        page.dispatch[i] = dispatch
        page.extensions[i] = extension
        page.calls[i] = call
        size++
    }

    fun lastSymbol() = pages.last().symbols[(size - 1) % SIZE]!!

    override fun iterator() = object : Iterator<Site> {
        private var cursor = 0
        override fun hasNext() = cursor < size
        override fun next(): Site {
            if (!hasNext()) throw NoSuchElementException()
            val page = pages[cursor / SIZE]
            val i = cursor++ % SIZE
            val call = page.calls[i]
            return Site(page.trees[i]!!, page.offsets[i], page.symbols[i]!!, page.results[i]!!,
                page.dispatch[i], page.extensions[i], call?.names.orEmpty(), call?.inputs.orEmpty(), call?.formals.orEmpty())
        }
    }

    private companion object { const val SIZE = 512 }
}
