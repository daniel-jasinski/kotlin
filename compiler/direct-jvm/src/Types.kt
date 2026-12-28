const val ROOT = "kotlin/"
const val UNKNOWN = "!"
val primitives = listOf("Int","Long","Float","Double","Short","Byte","Char","Boolean","String","Unit","Any","Nothing","Number","CharSequence","Pair","Triple","Array","Throwable")
val defaults = listOf("kotlin","kotlin/collections","kotlin/ranges","kotlin/sequences","kotlin/text","kotlin/io","kotlin/annotation","kotlin/comparisons","kotlin/jvm","java/lang")

/** A source parameter is scoped to its declaring syntax node. Only the name
 * escapes to signatures. The dependency index has its own declaration-local
 * names, which can never equal a scoped source parameter. */
data class TypeSlot(val file: Tree, val owner: Int, val position: Int)
typealias Substitution = Map<Ty, Ty>

data class Ty(val key: String, val args: List<Ty> = emptyList(), val nullable: Boolean = false, val parameterName:String? = null, val receiverFunction:Boolean=false, val platform:Boolean=false, val enhanced:Boolean=false,
              val slot:TypeSlot?=null) {
    fun parameter(): Ty {
        require(variable)
        if (!nullable && parameterName == null && !key.endsWith(" & Any")) return this
        return Ty(key.removeSuffix(" & Any"),slot=slot)
    }
    fun closedOver(parameters: Set<Ty>): Boolean =
        !open || if (variable) parameter() in parameters else args.all { it.closedOver(parameters) }
    fun optional(value: Boolean = true): Ty = if (nullable == value && !platform) this else copy(nullable=value,platform=false,enhanced=false)
    val invalid: Boolean = key == UNKNOWN || key=="*" || args.any { it.invalid }
    val suspending: Boolean get() = key.startsWith("kotlin/coroutines/SuspendFunction")
    val lambda: Boolean get() = (key.startsWith("kotlin/Function") || suspending) && args.isNotEmpty()
    val intersection: Boolean get() = key == INTERSECTION
    val variable: Boolean = !intersection && !key.contains('/') && key != UNKNOWN && key != "*"
    val open: Boolean = variable || args.any { it.open }
    fun sub(vars: Substitution): Ty {
        if (!open || vars.isEmpty()) return this
        if (variable) {
            if (key.endsWith(" & Any")) {
                val value=vars[parameter()] ?: return this
                return if (value.variable) value.parameter().copy(key=value.key.removeSuffix(" & Any")+" & Any") else value.optional(false)
            }
            return vars[parameter()]?.let { if (nullable) it.optional() else it } ?: this
        }
        var changed: ArrayList<Ty>? = null
        for (i in args.indices) {
            val next=args[i].sub(vars)
            if (next !== args[i]) {
                if (changed==null) changed=ArrayList(args)
                changed[i]=next
            }
        }
        return if (changed==null) this else copy(args=changed)
    }
    override fun toString(): String {
        val raw = when {
            lambda && receiverFunction -> args.first().toString()+"."+args.subList(1,args.lastIndex).joinToString(", ","(",") -> ")+args.last()
            lambda -> args.dropLast(1).joinToString(", ","(",") -> ") + args.last()
            args.isEmpty() -> key
            else -> key + args.joinToString(", ","<",">")
        }
        val name = if (suspending) "suspend $raw" else raw
        val rendered=if (enhanced) "@EnhancedNullability $name" else if (platform) "$name!" else if (nullable && lambda) "($name)?" else if (nullable) "$name?" else name
        return if (parameterName==null) rendered else "@R|kotlin/ParameterName|(name = String($parameterName))  $rendered"
    }
}
private const val INTERSECTION = "<intersection>"
fun upperBound(types: List<Ty>): Ty = when (types.size) {
    0 -> anyType.optional()
    1 -> types.single()
    else -> Ty(INTERSECTION,types,nullable=types.all { it.nullable })
}

val unknown = Ty(UNKNOWN)
val unit = Ty("kotlin/Unit")
val bool = Ty("kotlin/Boolean")
val intType = Ty("kotlin/Int")
val stringType = Ty("kotlin/String")
val bottom = Ty("kotlin/Nothing")
val anyType = Ty("kotlin/Any")
fun function(inputs: List<Ty>, result: Ty, suspending: Boolean = false): Ty {
    val prefix = if (suspending) "kotlin/coroutines/SuspendFunction" else "kotlin/Function"
    return Ty(prefix + inputs.size, inputs + result)
}

data class Parameter(val name: String, val type: Ty, val optional: Boolean=false, val many: Boolean=false, val node: Int = -1)
private val primitiveArrays = (primitives.take(8)).map { ROOT + it }.toSet()
fun Parameter.localType(): Ty = when {
    !many -> type
    !type.nullable && type.key in primitiveArrays -> Ty(type.key+"Array")
    else -> unknown // Array<out T> requires use-site projection
}
private val zeroParameters = OverloadShape(emptyList())
/** The declaration owner can differ from its public facade, including
 * multifile Kotlin libraries. The body owner is used only for inlining. */
data class LibraryMethod(val owner: String, val name: String, val descriptor: String, val inlineOwner: String?, val operator: Boolean = false)
class Def(
    val home: String,
    val name: String,
    val kind: String,
    var type: Ty,
    val params: List<Parameter> = emptyList(),
    val ext: Ty? = null,
    val vars: Substitution = emptyMap(),
    val tree: Tree? = null,
    val node: Int = -1,
    val body: Int = -1,
    val restricted: Boolean = false,
    val id: String = home + (if (home.endsWith('/')) "" else ".") + name,
    val origin: String = if (tree==null) "library" else "source",
    val jvm: LibraryMethod? = null
) {
    val operator: Boolean get() = when {
        tree != null -> node >= 0 && tree.modifier(node,"operator")
        jvm != null -> jvm.operator
        else -> home.startsWith("kotlin/collections/") && name == "contains" && origin == "library"
    }
    val shape = if (params.isEmpty()) zeroParameters else OverloadShape(params)
    val called: Boolean get() = kind=="F" || kind=="C"
    val local: Boolean get() = home=="<local>/"
    var evaluating = false
    val start: Int get() = tree?.begin?.get(node) ?: -1
    val finish: Int get() = tree?.end?.get(node) ?: -1
}
enum class Variance { INVARIANT, OUT, IN }

class ClassInfo(val key:String, val params:List<Ty> = emptyList(), val flavor:String="CLASS") {
    val parents = ArrayList<Ty>()
    val self = Ty(key,params)
    var companionName: String? = null
    var underlying: Ty? = null
    var variance: List<Variance> = emptyList()
    fun direction(i: Int) = variance.getOrNull(i) ?: Variance.INVARIANT
    var enclosingReceiver: Ty? = null
    val instance: Boolean get() = flavor=="OBJECT" || flavor=="COMPANION_OBJECT"
    fun substitutions(actual:Ty):Substitution =
        when {
            params.isEmpty() -> emptyMap()
            params.size==1 && actual.args.size==1 -> java.util.Collections.singletonMap(params[0],actual.args[0])
            else -> params.zip(actual.args).toMap()
        }
}
// A path belongs to one single-threaded traversal. Reject cyclic inheritance
// even when each visit substitutes a different (possibly growing) type.
internal class SupertypePath {
    private val keys = ArrayList<String>()
    inline fun <T> visit(type: Ty, body: () -> T): T {
        require(type.key !in keys) { "Cyclic supertype ${type.key}" }
        keys.add(type.key)
        try { return body() } finally { keys.removeAt(keys.lastIndex) }
    }
}

class Index(val parent: Index? = null) {
    var binaries: LibraryBinaries? = parent?.binaries
    val classes = HashMap<String,ClassInfo>()
    val sources = HashMap<String,ClassDeclaration>()
    val names = HashMap<String,String>()
    val members = HashMap<String,MutableMap<String,MutableList<Def>>>()
    val aliases = HashMap<String,Ty>()
    var total=0
    fun define(c: ClassInfo) {
        classes[c.key]=c
        names[c.key.replace('.','/')]=c.key
    }
    fun get(key:String): ClassInfo? = classes[key] ?: parent?.classes?.get(key)
    fun canonical(path:String):String? = names[path] ?: parent?.names?.get(path)
    private val pendingAliases = HashMap<String, () -> Ty>()

    fun declareAlias(name: String, parameters: List<Ty>, expand: () -> Ty) {
        define(ClassInfo(name, parameters, "ALIAS"))
        pendingAliases[name] = expand
    }

    fun alias(key: String): Ty? {
        aliases[key]?.let { return it }
        val expand = pendingAliases.remove(key) ?: return parent?.aliases?.get(key)
        aliases[key] = unknown
        return expand().also { aliases[key] = it }
    }

    fun resolveAliases() {
        for (key in pendingAliases.keys.toList()) alias(key)
    }
    fun add(d:Def) {
        members.getOrPut(d.home){HashMap()}.getOrPut(d.name){ArrayList()}.add(d)
        total++
    }
    // A worker owns the decoded view. The persisted bytes never change.
    var loadOwner: ((String)->MutableMap<String,MutableList<Def>>?)? = null
    private fun scope(home:String)=members[home] ?: loadOwner?.invoke(home)?.also { members[home]=it }
    private fun local(home:String,name:String)=scope(home)?.get(name)
    fun enumEntries(key:String):MutableSet<Def>? {
        if (get(key)?.flavor!="ENUM_CLASS") return null
        val owner=scope(key) ?: parent?.scope(key) ?: return null
        return owner.values.flatten().filter { it.kind=="E" }.toMutableSet().takeUnless { it.isEmpty() }
    }
    fun group(home:String,name:String): List<Def> {
        val a = local(home,name)
        val b = parent?.local(home,name)
        return if (a==null) b ?: emptyList() else if (b==null) a else a+b
    }
    private val inherited=HashMap<Ty,List<Ty>>()
    fun parents(t: Ty): List<Ty> {
        val c = get(t.key) ?: return emptyList()
        if (c.params.isEmpty() || c.parents.isEmpty()) return c.parents
        return inherited.getOrPut(t) {
            val bindings=c.substitutions(t)
            c.parents.map { it.sub(bindings) }
        }
    }
    fun commonParent(a:Ty,b:Ty):Ty? {
        if (a.invalid || b.invalid || a.open || b.open) return null
        val shared=LinkedHashSet<Ty>()
        val seen=HashSet<Ty>()
        var needsProjection = false
        val path = SupertypePath()
        fun walk(type:Ty) {
            if(!seen.add(type)) return
            val other = asParent(b, type.key)
            if (other == null) {
                path.visit(type) { for (base in parents(type)) walk(base) }
            } else if (other.optional(false) == type.optional(false)) {
                shared.add(type.optional(a.nullable || b.nullable))
            } else {
                // Invariant arguments may require a projected common type.
                // Walking past this classifier silently loses that constraint.
                needsProjection = true
            }
        }
        walk(a)
        if (needsProjection) return null
        return shared.singleOrNull { candidate -> shared.all { ancestor -> asParent(candidate,ancestor.key)!=null } }
    }
    private val projection = SupertypePath()
    fun asParent(t: Ty, target: String): Ty? {
        if (t.key==target) return t
        if (t.invalid) return null
        if (target=="kotlin/Any") return anyType.optional(t.nullable)
        val bases = parents(t)
        if (bases.isNotEmpty()) projection.visit(t) {
            for (sup in bases) asParent(sup,target)?.let { return it }
        }
        return null
    }
}

fun installBuiltins(index:Index) {
    for (element in primitiveArrays) {
        val key = element + "Array"
        index.define(ClassInfo(key))
        index.add(Def(key,"size","V",intType))
        index.add(Def(key,"get","F",Ty(element),listOf(Parameter("index",intType))))
    }
    for (p in primitives) index.define(ClassInfo(ROOT+p))
    for (p in listOf("List","MutableList","Set","MutableSet","Iterable","Collection","MutableCollection","Map","MutableMap","Iterator")) {
        val c=ClassInfo("kotlin/collections/"+p, if (p.endsWith("Map")) listOf(Ty("K"),Ty("V")) else listOf(Ty("E")))
        c.variance = c.params.indices.map { i ->
            when {
                p.startsWith("Mutable") || p == "Map" && i == 0 -> Variance.INVARIANT
                else -> Variance.OUT
            }
        }
        val base = when (p) {
            "Set","List" -> "Collection"
            "Collection" -> "Iterable"
            else -> p.removePrefix("Mutable").takeIf { it!=p }
        }
        if (base!=null) c.parents.add(Ty("kotlin/collections/"+base,c.self.args))
        index.define(c)
        if (p !in listOf("Iterable","Iterator")) {
            index.add(Def(c.key,"size","V",intType))
            index.add(Def(c.key,"isEmpty","F",bool))
            if (!p.endsWith("Map")) index.add(Def(c.key,"contains","F",bool,listOf(Parameter("element",Ty("E")))))
        }
        if (p in listOf("MutableList","MutableSet","MutableCollection")) {
            index.add(Def(c.key,"add","F",bool,listOf(Parameter("element",Ty("E")))))
            index.add(Def(c.key,"clear","F",unit))
        }
        if (p.endsWith("Map")) {
            index.add(Def(c.key,"get","F",Ty("V",nullable=true),listOf(Parameter("key",Ty("K")))))
            index.add(Def(c.key,"containsKey","F",bool,listOf(Parameter("key",Ty("K")))))
            index.add(Def(c.key,"containsValue","F",bool,listOf(Parameter("value",Ty("V")))))
        }
        if (p.endsWith("List")) index.add(Def(c.key,"get","F",Ty("E"),listOf(Parameter("index",intType))))
    }
    index.get(stringType.key)!!.parents.add(Ty(ROOT+"CharSequence"))
    for (p in listOf("String","CharSequence")) index.add(Def(ROOT+p,"length","V",intType))
    for (p in primitives.take(6)) {
        val home = ROOT+p
        index.get(home)!!.parents.add(Ty(ROOT+"Number"))
        for (op in listOf("plus","minus","div","times","rem","compareTo")) for (q in primitives.take(6)) {
            val result = if (op=="compareTo") "Int" else listOf("Double","Float","Long").firstOrNull { it==p || it==q } ?: "Int"
            index.add(Def(home,op,"F",Ty(ROOT+result),listOf(Parameter("other",Ty(ROOT+q)))))
        }
        for (op in listOf("unaryPlus","unaryMinus")) index.add(Def(home,op,"F",if (p=="Byte"||p=="Short") intType else Ty(home)))
        for (q in primitives.take(6)) index.add(Def(home,"to"+q,"F",Ty(ROOT+q)))
    }
    index.add(Def(bool.key,"not","F",bool))
    index.add(Def(stringType.key,"plus","F",stringType,listOf(Parameter("other",anyType.optional()))))
}
