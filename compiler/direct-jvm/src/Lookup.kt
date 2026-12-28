class Scope(val file: FileInfo, val home:String, val parent:Scope?=null, val receiver:Ty?=null) {
    private var definitions: MutableMap<String, Def>? = null
    private var refinements: MutableMap<Def, Ty>? = null

    fun define(d: Def) {
        val map = definitions ?: HashMap<String, Def>(4).also { definitions = it }
        map[d.name] = d
    }

    fun refine(d: Def, type: Ty) {
        val map = refinements ?: HashMap<Def, Ty>(4).also { refinements = it }
        map[d] = type
    }

    fun inheritFlow(from: Scope) {
        from.refinements?.forEach { (d, type) -> refine(d, type) }
    }

    fun here(name: String) = definitions?.get(name)
    var hidesReceiver=false
    var blocked:String?=null
    fun shadowed(name:String):Boolean = name==blocked || parent?.shadowed(name)==true
    fun nest(obj:Ty?=null)=Scope(file,home,this,obj)
    fun local(name:String):Def? = here(name) ?: parent?.local(name)
    fun refined(d:Def):Ty = refinements?.get(d) ?: parent?.refined(d) ?: d.type
    fun originalReceiver():Ty = if(receiver!=null && !hidesReceiver) receiver else parent?.originalReceiver() ?: unknown
    fun self():Ty = receiver ?: parent?.self() ?: unknown
    fun introduce(n:Int, name:String, ty:Ty) {
        define(Def("<local>/",name,"V",ty,tree=file.t,node=n))
    }
}
data class Candidate(val d:Def, val dispatch:Ty?=null, val extension:Ty?=null, val viewed:Ty?=null,
    val inheritedDefaults: Long = 0, val specializedOwner: String? = null)
private val enumMembers=setOf("name","ordinal","compareTo")
private val defaultPacks=defaults.map { it+"/" }
class Lookup(private val index:Index) {
    private val path = SupertypePath()
    private fun direct(type: Ty, name: String, fn: Boolean): List<Candidate> =
        walk(type, name, fn, type, 0)

    // Members reached through the same declaration along a diamond count once.
    // Preserve inherited overloads. Only identical signatures are overridden.
    private fun walk(type:Ty,name:String,fn:Boolean,original:Ty,depth:Int):List<Candidate> {
        if (type.invalid) return emptyList()
        val info=index.get(type.key)
        var found:ArrayList<Candidate>?=null
        for (d in index.group(type.key,name)) {
            if (d.called!=fn || d.ext!=null || d.kind=="C" || d.origin=="static") continue
            if (depth>0 && (d.restricted || d.kind=="E")) continue
            val owner=if (d.kind=="E") enumDispatch(d.home) else original
            if (found==null) found=ArrayList(1)
            val symbol = if (d.id == "java/lang/Object.hashCode" && d.params.isEmpty())
                Def(anyType.key,d.name,d.kind,d.type,origin=d.origin) else d
            found.add(Candidate(symbol,owner,viewed=type))
        }
        if (info?.flavor=="ENUM_CLASS" && name in enumMembers) {
            if (found != null) return found
            val member = info.enumMember(name,fn,false) ?: return emptyList()
            return listOf(Candidate(member,original,viewed=type))
        }
        if (info==null || info.parents.isEmpty() || !fn && found!=null) return found ?: emptyList()
        val ownCount=found?.size ?: 0
        for (sup in index.parents(type)) {
            // The Kotlin collection declarations already expose the mapped
            // interface. Walking its raw JDK implementation again introduces
            // erased duplicates (notably SequencedCollection on JDK 21+).
            if (type.key.startsWith("kotlin/collections/") && sup.key.startsWith("java/util/") &&
                info.parents.any { it.key.startsWith("kotlin/collections/") }) continue
            if (sup.key=="kotlin/Any" || sup.key=="java/lang/Object" && name!="hashCode") continue
            val delegated = index.sources[type.key]?.forwards(sup) == true
            val inheritedMembers = path.visit(type) { walk(sup,name,fn,original,depth+1) }
            for (base in inheritedMembers) {
                if (found==null) found=ArrayList(1)
                // A non-generic intermediate classifier fixes the substituted symbol.
                // A still-parametric owner needs another substitution in its child.
                val previous = base.specializedOwner
                val inherited = if (delegated || (!base.viewed?.args.isNullOrEmpty() &&
                    (previous == null || !index.get(previous)?.params.isNullOrEmpty()))) {
                    base.copy(specializedOwner=type.key)
                } else base
                val duplicate = found.indexOfFirst { it.d===base.d && it.viewed==base.viewed }
                if (duplicate >= 0) {
                    // K2 takes the last equivalent substitution along a diamond.
                    found[duplicate] = inherited
                    continue
                }
                var overridden=false
                for (i in 0 until ownCount) if (sameSignature(found[i],base)) {
                    val own = found[i]
                    var defaults = base.inheritedDefaults
                    for ((j,param) in base.d.params.withIndex()) if (param.optional && j < 63) defaults = defaults or (1L shl j)
                    if (defaults != 0L) found[i] = own.copy(inheritedDefaults=own.inheritedDefaults or defaults)
                    overridden=true
                    break
                }
                if (!overridden) found.add(inherited)
            }
        }
        return found ?: emptyList()
    }
    private fun sameSignature(a:Candidate,b:Candidate):Boolean {
        if (a.d.vars.size != b.d.vars.size || a.d.params.size!=b.d.params.size) return false
        if (a.d.params.isEmpty()) return true
        fun bindings(c:Candidate)=c.viewed?.let { index.get(it.key)?.substitutions(it) }.orEmpty()
        val x=bindings(a)
        val y=bindings(b)
        return a.d.params.indices.all {
            val left = a.d.params[it].type.sub(x)
            val right = b.d.params[it].type.sub(y)
            !left.invalid && left == right && a.d.params[it].many == b.d.params[it].many
        }
    }
    private fun enumDispatch(id:String):Ty {
        val key=index.get(id)?.companionName ?: return unit
        return Ty("$id.$key")
    }
    private val defaultGroups = HashMap<String, List<Def>>()

    private fun defaultsFor(name: String): List<Def> = defaultGroups.getOrPut(name) {
        var result: List<Def> = emptyList()
        for (pack in defaultPacks) {
            val home = index.canonical(pack.dropLast(1)) ?: pack
            val group = index.group(home, name)
            if (group.isNotEmpty()) result = if (result.isEmpty()) group else result + group
        }
        result
    }

    fun imported(scope:Scope,name:String,fn:Boolean,recv:Ty?): List<Candidate> {
        val file=scope.file
        fun select(declarations: List<Def>): List<Candidate> {
            if (declarations.isEmpty()) return emptyList()
            var matches: ArrayList<Candidate>? = null
            for (d in declarations) {
                if (d.called != fn || d.kind == "C" || d.restricted && d.tree !== file.t) continue
                val candidate = if (d.ext == null) {
                    if (recv != null) continue
                    val owner = if (d.kind == "E" || d.home.endsWith('/')) null else Ty(d.home)
                    Candidate(d, owner)
                } else {
                    if (recv == null || recv.invalid) continue
                    if (!d.ext.variable && index.asParent(recv,d.ext.key) == null) continue
                    val dispatch = if (d.home.endsWith('/')) null else Ty(d.home)
                    Candidate(d, dispatch, extension = recv)
                }
                if (matches == null) matches = ArrayList(1)
                matches.add(candidate)
            }
            return matches ?: emptyList()
        }
        fun group(pack: String, key: String) = select(index.group(file.importHome(pack),key))
        file.explicit[name]?.let { path ->
            val options=group(path.substringBeforeLast('/')+"/",path.substringAfterLast('/'))
            if (options.isNotEmpty()) return options
        }
        val own=group(file.pack,name)
        if (own.isNotEmpty()) return own
        var options:List<Candidate> = emptyList()
        for (pack in file.stars) {
            val at=group(pack,name)
            if (at.isNotEmpty()) options=if (options.isEmpty()) at else options+at
        }
        if (options.isNotEmpty()) return options
        return select(defaultsFor(name))
    }
    fun qualifier(scope:Scope,name:String,obj:Ty?):ClassInfo? {
        if (obj==null) return index.get(scope.file.typeName(name,scope.home))
        if (!obj.key.startsWith('@')) return null
        return index.get(obj.key.drop(1)+"."+name)
    }
    private fun members(scope: Scope, type: Ty, name: String, fn: Boolean): List<Candidate> {
        if (fn && (name == "inc" || name == "dec") && (type == intType || type == Ty("kotlin/Long"))) {
            return listOf(Candidate(Def(type.key, name, "F", type), type, viewed = type))
        }
        val group = direct(type, name, fn)
        if (group.none { it.d.restricted }) return group
        return group.filter { c ->
            val owner = c.d.home
            val boundary = if (index.get(owner)?.flavor == "COMPANION_OBJECT") owner.substringBeforeLast('.') else owner
            !c.d.restricted || scope.home == boundary || scope.home.startsWith(boundary + ".")
        }
    }

    /** Member extensions have two receivers. The explicit operand satisfies the
     * extension type. The nearest enclosing instance supplies the dispatch
     * receiver and its class type arguments. Never pool competing levels. */
    private fun memberExtensions(scope: Scope, receiver: Ty, name: String, fn: Boolean): List<Candidate> {
        var current: Scope? = scope
        while (current != null) {
            val owner = current.receiver
            if (owner != null && !owner.invalid && !owner.nullable) {
                var candidates: ArrayList<Candidate>? = null
                for (d in index.group(owner.key, name)) {
                    val ext = d.ext ?: continue
                    if (d.called != fn || d.restricted && scope.home != d.home) continue
                    if (receiver.nullable && !ext.nullable && !ext.variable) continue
                    if (!ext.variable && index.asParent(receiver, ext.key) == null) continue
                    if (candidates == null) candidates = ArrayList(1)
                    candidates.add(Candidate(d, dispatch = owner, extension = receiver, viewed = owner))
                }
                if (candidates != null) return candidates
            }
            if (current.hidesReceiver) break
            current = current.parent
        }
        return emptyList()
    }

    /** Classifier syntax can also name a local function or a member.
     * Each nearer scope must supply an applicable overload to hide it. */
    fun nearerCall(scope: Scope, name: String, applicable: (List<Candidate>) -> Boolean): List<Candidate>? {
        var current: Scope? = scope
        while (current != null) {
            val local = current.here(name)
            if (local != null && local.called) {
                val group = listOf(Candidate(local))
                if (applicable(group)) return group
            }
            val self = current.receiver
            if (self != null && !self.invalid) {
                val group = members(scope,self,name,true)
                if (group.isNotEmpty() && applicable(group)) return group
            }
            if (current.hidesReceiver) break
            current = current.parent
        }
        return null
    }

    fun candidates(scope:Scope,name:String,fn:Boolean,obj:Ty?):List<Candidate> {
        if (obj!=null && obj.invalid) return emptyList()
        val cls=if (name.firstOrNull()?.isUpperCase()==true) qualifier(scope,name,obj) else null
        if (fn && cls!=null) {
            val ctors=index.group(cls.key,name).filter { it.kind=="C" &&
                (!it.restricted || scope.home==cls.key || scope.home.startsWith(cls.key+".")) }
            if (ctors.isNotEmpty()) {
                val outer = cls.enclosingReceiver
                if (outer != null && (outer.open || obj != null || scope.self() != outer)) return emptyList()
                return ctors.map { Candidate(it, dispatch = outer) }
            }
            val singleton=if(cls.instance) cls.key else cls.companionName?.let { cls.key+"."+it }
            if(singleton!=null) {
                val invokes=direct(Ty(singleton),"invoke",true).filter { it.d.operator }
                if(invokes.isNotEmpty()) return invokes
            }
        }
        // A Java SAM constructor can outrank an imported factory of the same name.
        if (fn && obj == null && name.firstOrNull()?.isUpperCase() == true) {
            val alias = index.alias(scope.file.typeName(name, scope.home))
            if (alias != null && index.get(alias.key)?.flavor == "JAVA" && alias.key.substringAfterLast('/') == name) {
                return emptyList()
            }
        }
        if (obj!=null) {
            var receiver=obj
            if (obj.key.startsWith('@')) {
                val key=obj.key.drop(1)
                val entries=index.group(key,name).filter { it.kind=="E" && !fn }
                if (entries.isNotEmpty()) return entries.map { Candidate(it,enumDispatch(key)) }
                val c=index.get(key) ?: return emptyList()
                c.enumMember(name,fn,true)?.let { return listOf(Candidate(it,enumDispatch(key))) }
                if (c.flavor=="JAVA") return index.group(key,name).filter { it.origin=="static" && it.called==fn }.map { Candidate(it,unit) }
                receiver=when {
                    c.instance -> c.self
                    c.companionName!=null -> Ty(key+"."+c.companionName)
                    else -> return emptyList()
                }
            }
            if (!receiver.nullable) {
                val group=members(scope, receiver, name, fn)
                if (group.isNotEmpty()) return group
            }
            val extensions = memberExtensions(scope, receiver, name, fn)
            if (extensions.isNotEmpty()) return extensions
            return imported(scope,name,fn,receiver)
        }
        var cursor:Scope?=scope
        while (cursor!=null) {
            val local=cursor.here(name)
            if (local!=null) return if (fn==local.called) listOf(Candidate(local)) else emptyList()
            val self=cursor.receiver
            if (self!=null) {
                if (self.invalid && cursor.hidesReceiver && scope.file.typeName(name,scope.home)==UNKNOWN) return emptyList()
                val group=members(scope, self, name, fn)
                if (group.isNotEmpty() && (self.key==scope.home || group.first().d.kind!="E")) return group
                if(self.key==scope.home && self.args.isEmpty()) {
                    val companion=index.get(self.key)?.companionName
                    if(companion!=null) {
                        val inner=members(scope, Ty(self.key+"."+companion), name, fn)
                        if(inner.isNotEmpty()) return inner
                    }
                }
                val extensions=imported(scope,name,fn,self)
                if (extensions.isNotEmpty()) return extensions
            }
            if (cursor.hidesReceiver) break
            cursor=cursor.parent
        }
        return imported(scope,name,fn,null)
    }
}
