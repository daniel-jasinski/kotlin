package tree

import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.Snapshot
import kotlinx.coroutines.*

/** What a composition makes. */
class Node(var text: String) {
    val children = ArrayList<Node>()
    override fun toString(): String = text + if (children.isEmpty()) "" else children.toString()
}

private class Tree(root: Node) : AbstractApplier<Node>(root) {
    override fun insertTopDown(index: Int, instance: Node) { }
    override fun insertBottomUp(index: Int, instance: Node) { current.children.add(index, instance) }
    override fun remove(index: Int, count: Int) { repeat(count) { current.children.removeAt(index) } }
    override fun move(from: Int, to: Int, count: Int) {
        val moved = List(count) { current.children.removeAt(from) }
        current.children.addAll(if (to > from) to - count else to, moved)
    }
    override fun onClear() { root.children.clear() }
}

/** All that ran since the last step. */
val log = ArrayList<String>()

@Composable fun Line(text: String) {
    log.add("run $text")
    ComposeNode<Node, AbstractApplier<Node>>(factory = { log.add("new $text"); Node(text) }, update = { set(text) { log.add("set $it"); this.text = it } })
}

@Composable fun Box(name: String, content: @Composable () -> Unit) {
    log.add("box $name")
    ComposeNode<Node, AbstractApplier<Node>>(factory = { Node(name) }, update = { set(name) { this.text = it } }, content = content)
}

private val actions = HashMap<String, () -> Unit>()

@Composable fun Press(text: String, action: () -> Unit) {
    log.add("press $text")
    actions[text] = action
    Line(text)
}

class Model {
    private val names = mutableStateOf("a")
    private val counts = mutableIntStateOf(1)
    val flag = mutableStateOf(false)
    fun name(): String = names.value
    fun count(): Int = counts.intValue
    fun set(name: String, count: Int) { names.value = name; counts.intValue = count }
}

private object Clock : MonotonicFrameClock {
    override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R { yield(); return onFrame(0) }
}

/** Composes [content], changes the model in some steps, and tells for each what ran and what the tree is then. */
fun recompose(content: @Composable (Model) -> Unit): String = runBlocking {
    withContext(Clock) {
        val out = StringBuilder()
        val recomposer = Recomposer(coroutineContext)
        val job = launch { recomposer.runRecomposeAndApplyChanges() }
        val root = Node("root")
        val model = Model()
        val composition = Composition(Tree(root), recomposer)
        fun show(step: String) { out.append("; $step: $root $log"); log.clear() }
        suspend fun settle(step: String) { Snapshot.sendApplyNotifications(); yield(); recomposer.awaitIdle(); show(step) }
        composition.setContent { content(model) }
        show("first")
        for ((name, count) in listOf("a" to 1, "b" to 1, "b" to 3, "c" to 0, "c" to 2)) { model.set(name, count); settle("$name $count") }
        model.flag.value = true
        settle("flag")
        for (k in actions.keys.sorted()) { actions.getValue(k)(); settle("press $k") }
        model.flag.value = false
        settle("no flag")
        composition.dispose()
        show("gone")
        recomposer.close()
        job.join()
        out.toString()
    }
}
