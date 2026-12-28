import org.jetbrains.kotlin.parsing.DirectParser
import org.jetbrains.kotlin.cli.jvm.compiler.KotlinCoreEnvironment
import org.jetbrains.kotlin.com.intellij.openapi.util.Disposer
import org.jetbrains.kotlin.config.CompilerConfiguration
import java.nio.file.Files
import java.nio.file.Path
import org.jetbrains.kotlin.KtInMemoryTextSourceFile
import org.jetbrains.kotlin.com.intellij.lang.LighterASTNode
import org.jetbrains.kotlin.com.intellij.openapi.util.Ref
import org.jetbrains.kotlin.parsing.KotlinLightParser

@OptIn(org.jetbrains.kotlin.CoreEnvironmentDeprecation::class, CompilerConfiguration.Internals::class)
fun <T> environment(block: () -> T): T {
    val owner = Disposer.newDisposable()
    try {
        org.jetbrains.kotlin.cli.jvm.compiler.setupIdeaStandaloneExecution()
        KotlinCoreEnvironment.getOrCreateApplicationEnvironment(owner, CompilerConfiguration())
        return block()
    } finally { Disposer.dispose(owner) }
}

class Tree(val file: String, val text: String, direct:DirectParser?=null, syntax:Syntax?=null) {
    val inferred: Array<Ty?>
    var size = 0
    private val initial=if(direct==null && syntax==null) 256 else 0
    var kind = Array(initial) { "" }
    var begin = IntArray(initial)
    var end = IntArray(initial)
    var after = IntArray(initial)
    var up = IntArray(initial)
    private fun grow() {
        kind = Array(size * 2) { if (it < size) kind[it] else "" }
        begin = begin.copyOf(size * 2)
        end = end.copyOf(size * 2)
        after = after.copyOf(size * 2)
        up = up.copyOf(size * 2)
    }
    fun raw(i: Int) = if (i < 0) "" else text.substring(begin[i],end[i])
    inline fun each(i: Int, action: (Int) -> Unit) {
        if (i < 0) return
        var j = i + 1
        while (j < after[i]) {
            action(j)
            j = after[j]
        }
    }
    fun child(i: Int, label: String): Int {
        each(i) { if (kind[it] == label) return it }
        return -1
    }
    fun last(i: Int): Int {
        var index = -1
        each(i) { index = it }
        return index
    }
    fun name(i: Int) = raw(child(i,"IDENTIFIER")).trim('`')
    fun reserve(capacity:Int) {
        check(!sealed)
        if (capacity<=kind.size) return
        kind=Array(capacity){""}
        begin=IntArray(capacity)
        end=IntArray(capacity)
        after=IntArray(capacity)
        up=IntArray(capacity)
    }
    fun add(label:String, start:Int, limit:Int, parent:Int):Int {
        check(!sealed)
        if (size==kind.size) grow()
        val i=size++
        kind[i]=label
        begin[i]=start
        end[i]=limit
        up[i]=parent
        after[i]=size
        return i
    }
    private var sealed = false
    internal fun freeze(): Syntax = Syntax(text, size, kind, begin, end, after, up)
    init {
        when {
            syntax != null -> {
                require(direct == null && text === syntax.text)
                size = syntax.size
                kind = syntax.kind
                begin = syntax.begin
                end = syntax.end
                up = syntax.up
                after = syntax.after
            }
            direct != null -> direct.parse(this)
            else -> light()
        }
        sealed = true
        inferred=arrayOfNulls(size)
    }
    private fun light() {
        val src = KtInMemoryTextSourceFile(file.substringAfterLast('/'),file,text)
        val tree = KotlinLightParser.buildLightTree(text,src) { _, e -> error("Invalid source $file $e") }
        val ref = Ref<Array<LighterASTNode>>()
        fun visit(node: LighterASTNode, parent: Int) {
            val label = node.tokenType.toString()
            if (label == "WHITE_SPACE" || label.endsWith("COMMENT") || label == "KDoc") return
            if (size == kind.size) grow()
            val n = size++
            kind[n] = label
            up[n] = parent
            begin[n] = node.startOffset
            end[n] = node.endOffset
            val count = tree.getChildren(node,ref)
            if (count != 0) {
                val a = ref.get()
                ref.set(null)
                for (j in 0 until count) visit(a[j],n)
                tree.disposeChildren(a,count)
            }
            after[n] = size
        }
        visit(tree.root,-1)
    }
}

fun readTree(file: String, parser:DirectParser?=null) = Tree(file,Files.readString(Path.of(file)).replace("\r\n","\n"),parser)
fun main(args: Array<String>) = environment {
    val t = readTree(args.first())
    fun show(i: Int, level: Int) {
        println("  ".repeat(level) + t.kind[i] + " " + t.begin[i] + " " + t.raw(i).take(35).replace('\n',' '))
        t.each(i) { show(it,level+1) }
    }
    show(0,0)
}
