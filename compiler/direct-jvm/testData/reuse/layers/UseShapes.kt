package layers.use

import layers.*

fun size(shape: Shape): Int = when (shape) { is Cube -> shape.side; is Box -> shape.a + shape.b; Point -> 0 }
fun volume(solid: Solid) = solid.volume()

class Names : Visitor<String>() {
    override val start get() = 1
    override fun visit(shape: Shape) = shape.name + start
}

class Tree(override val value: String, private val below: List<Tree>) : Node<String>(value) {
    override fun children() = below
}

fun leaves(tree: Tree): Int = if (tree.children().isEmpty()) 1 else tree.children().sumOf { leaves(it) } + tree.size() - tree.size()
