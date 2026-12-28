import org.jetbrains.kotlin.codegen.state.md5base64
import org.jetbrains.kotlin.load.java.JvmAbi
import org.jetbrains.org.objectweb.asm.*
import org.jetbrains.org.objectweb.asm.Opcodes.*

internal const val STRING = "Ljava/lang/String;"
internal const val OBJECT = "Ljava/lang/Object;"
internal const val MARKER = "Lkotlin/jvm/internal/DefaultConstructorMarker;"
internal const val NOT_NULL = "Lorg/jetbrains/annotations/NotNull;"
internal const val PUBLIC_FINAL = ACC_PUBLIC or ACC_FINAL
internal const val STATIC_FINAL = PUBLIC_FINAL or ACC_STATIC

/** One line index and one binding map for all classes from a source file. */
internal class MemberFile(private val tree: Tree, val sites: Map<Int,Site>, val templates: PredicateTemplates) {
    private val starts: IntArray
    val span get() = starts.size

    init {
        var lines = IntArray(64)
        var size = 1
        var offset = tree.text.indexOf('\n')
        while (offset >= 0) {
            if (size == lines.size) lines = lines.copyOf(size*2)
            lines[size++] = offset+1
            offset = tree.text.indexOf('\n',offset+1)
        }
        starts = lines.copyOf(size)
    }

    fun line(node: Int): Int {
        val i = starts.binarySearch(tree.begin[node])
        return if (i < 0) -i-1 else i+1
    }
}

internal fun Ty.isSequenceContainer() = key == "kotlin/collections/List" || key == "kotlin/collections/Set"
internal fun String.binary() = replace('.','$')

/** Descriptor choice is separate from semantic subtyping. At an interface
 * or array boundary a value must be materialized before it can escape. */
internal class MemberAbi(private val index: Index) {
    val nested = sortedSetOf<String>()
    fun owner(t: Ty): String {
        admit(!t.nullable && !t.invalid && !t.open && !t.platform && !t.enhanced)
        return when (t.key) {
            "kotlin/String" -> "java/lang/String"
            "kotlin/CharSequence" -> "java/lang/CharSequence"
            "kotlin/collections/List" -> "java/util/List"
            "kotlin/collections/Set" -> "java/util/Set"
            else -> {
                admit(!t.key.startsWith("kotlin/") && '/' in t.key && index.get(t.key) != null)
                if ('.' in t.key) nested.add(t.key)
                t.key.binary()
            }
        }
    }
    fun value(t: Ty): Boolean {
        val c = index.sources[t.key]
        if (c != null) return c.file.t.modifier(c.node,"value")
        val field = index.get(t.key)?.underlying ?: return false
        admit(field == stringType)
        return true
    }
    fun desc(t: Ty): String = when {
        t == bool -> "Z"
        value(t) -> { admit(t.args.isEmpty() && !t.nullable); STRING }
        else -> "L${owner(t)};"
    }
    fun signature(t: Ty): String? {
        if (t.args.isEmpty()) return null
        val arg = admitNotNull(t.args.singleOrNull())
        admit(arg.args.isEmpty() && t.isSequenceContainer())
        return "L${owner(t)}<L${owner(arg)};>;"
    }
    fun coerce(m: MethodVisitor, from: Ty, to: Ty) {
        if (from == to) return
        if (from == stringType && to == Ty("kotlin/CharSequence")) {
            m.visitTypeInsn(CHECKCAST,owner(to))
            return
        }
        admit(value(from) && index.asParent(from,to.key) == to && !value(to)) { "Unsupported conversion $from to $to" }
        box(m,from)
    }
    fun box(m: MethodVisitor, t: Ty) {
        if (value(t)) m.visitMethodInsn(INVOKESTATIC,owner(t),"box-impl","($STRING)L${owner(t)};",false)
    }
    fun member(d: Def): String {
        val base = if (d.kind == "V") JvmAbi.getterName(d.name) else d.name
        if (value(Ty(d.home))) return "$base-impl"
        if (!value(d.type)) return base
        // New Kotlin mangling uses a placeholder for every non-value argument.
        admit(d.ext == null && d.params.all { it.type == stringType })
        val signature = "_".repeat(d.params.size) + ":L" + d.type.key.replace('/','.') + ";"
        return base + "-" + md5base64(signature)
    }
}

internal fun MethodVisitor.mark(line: Int = 0): Label {
    val label = Label()
    visitLabel(label)
    if (line > 0) visitLineNumber(line,label)
    return label
}
internal fun MethodVisitor.equalObjects() =
    visitMethodInsn(INVOKESTATIC,"kotlin/jvm/internal/Intrinsics","areEqual","($OBJECT$OBJECT)Z",false)

internal class ClassCode(val owner: String) {
    val self = "L$owner;"
    val writer = ClassWriter(ClassWriter.COMPUTE_FRAMES)
    val receiver = "this" to self
    private val signatures = hashSetOf<String>()
    init { writer.visit(69, PUBLIC_FINAL or ACC_SUPER,owner,null,"java/lang/Object",null) }

    fun field(access: Int, name: String, desc: String, signature: String? = null) {
        val f = writer.visitField(access,name,desc,signature,null)
        if (desc.startsWith("L")) f.visitAnnotation(NOT_NULL,false).visitEnd()
        f.visitEnd()
    }

    fun method(access: Int, name: String, desc: String, vararg locals: Pair<String,String>,
               line: Int = 0, signature: String? = null, nonNull: Boolean = false,
               params: IntRange = IntRange.EMPTY, body: MethodVisitor.() -> Unit) {
        admit(signatures.add(name+desc.substringBefore(')'))) { "Conflicting method $name" }
        val m = writer.visitMethod(access,name,desc,signature,null)
        if (nonNull) m.visitAnnotation(NOT_NULL,false).visitEnd()
        for (slot in params) m.visitParameterAnnotation(slot,NOT_NULL,false).visitEnd()
        m.visitCode()
        val start = m.mark(line)
        m.body()
        val end = m.mark()
        locals.forEachIndexed { i,(n,d) -> m.visitLocalVariable(n,d,null,start,end,i) }
        m.visitMaxs(0,0)
        m.visitEnd()
    }

    fun privateConstructor(line: Int) = method(ACC_PRIVATE,"<init>","()V",receiver,line=line) {
        visitVarInsn(ALOAD,0)
        visitMethodInsn(INVOKESPECIAL,"java/lang/Object","<init>","()V",false)
        visitInsn(RETURN)
    }

    fun nested(key: String) {
        writer.visitInnerClass(key.binary(),key.substringBeforeLast('.').binary(),key.substringAfterLast('.'),STATIC_FINAL)
    }
}
