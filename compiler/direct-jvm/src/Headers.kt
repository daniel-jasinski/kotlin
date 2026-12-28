fun Tree.has(n:Int, name:String) = child(n,name)>=0
fun Tree.modifier(n:Int,keyword:String) = has(child(n,"MODIFIER_LIST"),keyword)
fun Tree.mod(n:Int) = raw(child(n,"MODIFIER_LIST"))
fun Tree.nodes(n:Int,label:String): List<Int> {
    if (n < 0) return emptyList()
    val result=ArrayList<Int>(2)
    each(n) { if (kind[it]==label) result.add(it) }
    return result
}
fun Tree.parameters(n:Int) = nodes(child(n,"VALUE_PARAMETER_LIST"),"VALUE_PARAMETER")
fun Tree.vars(n:Int) = nodes(child(n,"TYPE_PARAMETER_LIST"),"TYPE_PARAMETER")
fun Tree.right(n:Int):Int {
    val eq=child(n,"EQ")
    return if (eq>=0 && eq+1<after[n]) eq+1 else -1
}

private val primitiveArrays = setOf("IntArray", "LongArray", "FloatArray", "DoubleArray", "ShortArray", "ByteArray", "CharArray", "BooleanArray")
private val platformMappings=setOf("java/util/List","java/util/Map","java/util/Set","java/util/Collection","java/util/Iterator","java/lang/String","java/lang/Iterable","java/lang/CharSequence","java/lang/Number")
class FileInfo(val t:Tree,val index:Index) {
    val pack=t.raw(t.child(0,"PACKAGE_DIRECTIVE")).removePrefix("package").trim().replace('.','/')+"/"
    val explicit=HashMap<String,String>()
    val stars=ArrayList<String>()
    val classAt=HashMap<Int,ClassInfo>()
    val initializerParameters=HashMap<String,List<Parameter>>()
    val declarations=ArrayList<Def>()
    private val owners=HashMap<String,String>()
    fun importHome(pack:String)=owners.getOrPut(pack) { index.canonical(pack.dropLast(1)) ?: pack }
    private val byName=HashMap<String,String>()
    init {
        t.each(t.child(0,"IMPORT_LIST")) {
            if (t.kind[it]=="IMPORT_DIRECTIVE") {
                val value=t.raw(it).removePrefix("import").trim().removeSuffix(";").replace("`","")
                val path=value.substringBefore(" as ").replace('.','/')
                if (path.endsWith("/*")) stars.add(path.dropLast(1))
                else explicit[value.substringAfter(" as ",path.substringAfterLast('/'))]=path
            }
        }
        collect(0,pack)
    }
    private fun parametersOf(node: Int): List<Ty> =
        t.vars(node).mapIndexed { i, p -> Ty(t.name(p), slot=TypeSlot(t,node,i)) }

    private fun bounds(node: Int, home: String, parameters: List<Ty>, visible: Set<Ty>): Substitution {
        if (parameters.isEmpty()) return emptyMap()
        val declarations = t.vars(node)
        val constraints = t.nodes(t.child(node,"TYPE_CONSTRAINT_LIST"),"TYPE_CONSTRAINT")
        return parameters.associateWith { parameter ->
            val ref = t.child(declarations[requireNotNull(parameter.slot).position],"TYPE_REFERENCE")
            val explicit = if (ref >= 0) type(ref,home,visible) else null
            if (constraints.isEmpty()) return@associateWith explicit ?: anyType.optional()
            upperBound(buildList {
                if (explicit != null) add(explicit)
                for (constraint in constraints) {
                    if (t.raw(t.child(constraint,"REFERENCE_EXPRESSION")) == parameter.key)
                        add(type(t.child(constraint,"TYPE_REFERENCE"),home,visible))
                }
            })
        }
    }

    private fun collect(scope:Int,owner:String) {
        t.each(scope) { n ->
            when (t.kind[n]) {
                "CLASS","OBJECT_DECLARATION" -> {
                    val role=when {
                        t.kind[n]=="OBJECT_DECLARATION" -> if (t.modifier(n,"companion")) "COMPANION_OBJECT" else "OBJECT"
                        t.has(n,"interface") -> "INTERFACE"
                        t.has(t.child(n,"MODIFIER_LIST"),"enum") -> "ENUM_CLASS"
                        else -> "CLASS"
                    }
                    val name=t.name(n).ifEmpty { if (role=="COMPANION_OBJECT") "Companion" else "" }
                    if (name.isEmpty()) return@each
                    val key=owner+(if (owner.endsWith('/')) "" else ".")+name
                    val outer = if (t.modifier(n,"inner")) index.get(owner) else null
                    val c=ClassInfo(key,parametersOf(n) + outer?.params.orEmpty(),role)
                    c.enclosingReceiver = outer?.self
                    classAt[n]=c
                    index.define(c)
                    c.variance = t.vars(n).map {
                        val modifiers = t.child(it, "MODIFIER_LIST")
                        when {
                            t.has(modifiers,"out") -> Variance.OUT
                            t.has(modifiers,"in") -> Variance.IN
                            else -> Variance.INVARIANT
                        }
                    }
                    if (role=="COMPANION_OBJECT") index.get(owner)?.companionName=name
                    collect(t.child(n,"CLASS_BODY"),key)
                }
                "TYPEALIAS" -> {
                    val id=pack+t.name(n)
                    val parameters = parametersOf(n)
                    index.declareAlias(id, parameters) {
                        type(t.child(n,"TYPE_REFERENCE"), owner, parameters.toSet(), inAlias = true)
                    }
                }
            }
        }
    }

    private fun outerType(name:String):String {
        val path=name.replace('.','/')
        val first=path.substringBefore('/')
        explicit[first]?.let { return index.canonical(it+path.drop(first.length)) ?: UNKNOWN }
        index.canonical(pack+path)?.let { return it }
        if ('/' in path) index.canonical(path)?.let { return it }
        var found:String?=null
        for (star in stars) {
            val hit=index.canonical(star+path) ?: continue
            if (hit in platformMappings) continue
            if (found!=null && found!=hit) return UNKNOWN
            found=hit
        }
        if (found!=null) return found
        if (path in primitiveArrays) return ROOT + path
        for (base in defaults) index.canonical(base+"/"+path)?.let { return it }
        return UNKNOWN
    }
    fun typeName(name:String,owner:String):String {
        var scope=owner
        while (!scope.endsWith('/') && scope.isNotEmpty()) {
            val nested=scope+"."+name
            if (index.get(nested)!=null) return nested
            scope=scope.substringBeforeLast('.',"")
        }
        return byName.getOrPut(name) { outerType(name) }
    }
    fun type(node:Int,home:String,variables:Set<Ty>,supertype:Boolean=false,asArgument:Boolean=false,inAlias:Boolean=false):Ty {
        if (node<0) return unknown
        return when(t.kind[node]) {
            "TYPE_REFERENCE" -> {
                val result = type(t.last(node),home,variables,supertype,asArgument,inAlias)
                if (result.lambda && t.has(t.child(node,"MODIFIER_LIST"),"suspend")) {
                    result.copy(key = "kotlin/coroutines/SuspendFunction" + result.args.lastIndex)
                }
                else result
            }
            "NULLABLE_TYPE" -> type(node+1,home,variables).optional()
            "USER_TYPE" -> {
                val arguments=t.child(node,"TYPE_ARGUMENT_LIST")
                val n=if (arguments<0) t.raw(node) else t.text.substring(t.begin[node],t.begin[arguments]).trim()
                variables.firstOrNull { it.key == n }?.let { return it }
                val key=typeName(n,home)
                if (key==UNKNOWN) return unknown
                val alias=index.alias(key)
                if (alias!=null && arguments<0) return if (asArgument) Ty(key) else if (alias.open) unknown else alias
                // A fixed alias preserves its argument names. Substituting a generic alias expands them.
                val args=if (arguments<0) emptyList() else t.nodes(arguments,"TYPE_PROJECTION").map {
                    if (t.raw(it)=="*") Ty("*") else if (t.has(it,"MODIFIER_LIST")) unknown else type(t.child(it,"TYPE_REFERENCE"),home,variables,asArgument=supertype || (inAlias && variables.isEmpty()))
                }
                if (alias!=null) {
                    if (asArgument && index.get(key)?.flavor=="ALIAS") return Ty(key,args)
                    if (t.raw(arguments).contains('@')) return unknown
                    val vars=index.get(key)?.params ?: return unknown
                    if (args.size!=vars.size) return unknown
                    return alias.sub(vars.zip(args).toMap())
                }
                if (args.isEmpty() && index.get(key)?.params?.isNotEmpty()==true) return unknown
                if (args.isEmpty()) index.get(key)?.self ?: Ty(key) else Ty(key,args)
            }
            "FUNCTION_TYPE" -> {
                val receiver=t.child(node,"FUNCTION_TYPE_RECEIVER")
                val inputs=t.parameters(node).map { p ->
                    val ty=type(t.child(p,"TYPE_REFERENCE"),home,variables,asArgument=inAlias)
                    val name=t.name(p)
                    if (name.isEmpty()) ty else ty.copy(parameterName=name)
                }
                val result=type(t.last(node),home,variables)
                if (receiver<0) function(inputs,result) else {
                    val self=type(t.child(receiver,"TYPE_REFERENCE"),home,variables)
                    function(listOf(self)+inputs,result).copy(receiverFunction=true)
                }
            }
            else -> unknown
        }
    }
    fun params(n:Int,home:String,vars:Set<Ty>) = t.parameters(n).map { p ->
        Parameter(t.name(p),type(t.child(p,"TYPE_REFERENCE"),home,vars),t.has(p,"EQ"),t.modifier(p,"vararg"),p)
    }
    fun declare(n:Int,home:String,local:Boolean=false):Def {
        val fn=t.kind[n]=="FUNCTION"
        val id=t.child(n,"IDENTIFIER")
        val own = parametersOf(n)
        val visible = own.toSet() + index.get(home)?.params.orEmpty()
        val vars = bounds(n,home,own,visible)
        var result=unknown
        var receiver:Ty?=null
        var declaredResult=false
        t.each(n) {
            if (t.kind[it]=="TYPE_REFERENCE") {
                val ty=type(it,home,visible)
                if (it<id) receiver=ty else {
                    declaredResult=true
                    result=ty
                }
            }
        }
        val accessor=if (fn) -1 else t.child(n,"PROPERTY_ACCESSOR")
        if (!declaredResult && accessor>=0 && t.has(accessor,"TYPE_REFERENCE")) {
            result=type(t.child(accessor,"TYPE_REFERENCE"),home,visible)
        }
        val body=when {
            t.has(n,"EQ") -> t.right(n)
            fn -> t.child(n,"BLOCK")
            else -> t.right(accessor)
        }
        if (fn && !t.has(n,"EQ") && !t.has(n,"COLON")) result=unit
        return Def(if (local) "<local>/" else home,t.name(n),if (fn) "F" else "V",result,
            if (fn) params(n,home,visible) else emptyList(),receiver,vars,t,n,body,t.modifier(n,"private"))
    }
    fun build(scope:Int=0, home:String=pack) {
        t.each(scope) { n ->
            when(t.kind[n]) {
                "FUNCTION","PROPERTY" -> {
                    val d=declare(n,home)
                    if (d.name.isNotEmpty()) {
                        index.add(d)
                        declarations.add(d)
                    }
                }
                "SECONDARY_CONSTRUCTOR" -> {
                    val owner = index.get(home) ?: return@each
                    val vars = owner.params.toSet()
                    val parameters = params(n, home, vars)
                    val declaration = Def(
                        home, home.substringAfterLast('/').substringAfterLast('.'), "C", owner.self,
                        parameters, vars = index.sources.getValue(home).bounds,
                        tree = t, node = n, restricted = t.modifier(n,"private"),
                    )
                    index.add(declaration)
                    declarations.add(declaration)
                }
                "ENUM_ENTRY" -> {
                    val entry=Def(home,t.name(n),"E",Ty(home),tree=t,node=n,body=t.child(n,"INITIALIZER_LIST"))
                    index.add(entry)
                    if(entry.body>=0) declarations.add(entry)
                }
                "CLASS","OBJECT_DECLARATION" -> {
                    val c=classAt[n] ?: return@each
                    val owner=c.key
                    val vars=c.params.toSet()
                    val source = index.sources.getValue(owner)
                    val declared = c.params.filter { it.slot?.owner == n }
                    val captured = c.enclosingReceiver?.let { index.sources.getValue(it.key).bounds }
                    val local = bounds(n,owner,declared,vars)
                    source.bounds = if (captured == null) local else local + captured
                    t.each(t.child(n,"SUPER_TYPE_LIST")) { entry ->
                        val ref=if (t.kind[entry]=="SUPER_TYPE_CALL_ENTRY") t.child(t.child(entry,"CONSTRUCTOR_CALLEE"),"TYPE_REFERENCE") else t.child(entry,"TYPE_REFERENCE")
                        if (ref>=0) {
                            val parent = type(ref,home,vars,supertype=true)
                            c.parents.add(parent)
                            if (t.kind[entry]=="DELEGATED_SUPER_TYPE_ENTRY") {
                                index.sources.getValue(owner).delegate(parent,t.last(entry))
                            }
                        }
                    }
                    val ctor=t.child(n,"PRIMARY_CONSTRUCTOR")
                    val pp=params(ctor,owner,vars)
                    if (pp.isNotEmpty()) initializerParameters[owner]=pp
                    val tab=t.child(n,"CLASS_BODY")
                    if (c.flavor=="CLASS" && !t.modifier(n,"abstract") && !t.modifier(n,"sealed") && !t.modifier(n,"annotation") && (ctor>=0 || !t.has(tab,"SECONDARY_CONSTRUCTOR"))) {
                        val d=Def(owner,t.name(n),"C",c.self,pp,vars=source.bounds,tree=t,node=if (ctor<0) n else ctor,restricted=t.modifier(ctor,"private"))
                        index.sources.getValue(owner).declareConstructor(d)
                    }
                    val declaration = index.sources.getValue(owner)
                    for (p in pp) declaration.declareField(p)
                    declaration.declareSerializer()
                    build(tab,owner)
                }
            }
        }
    }
}
class Module(trees:List<Tree>, library:Index) {
    val index=Index(library)
    val files=trees.map { FileInfo(it,index) }
    val byTree=files.associateBy { it.t }
    init {
        index.resolveAliases()
        for (file in files) for ((node,type) in file.classAt) {
            index.sources[type.key] = ClassDeclaration(file,node,type)
        }
        for (source in index.sources.values) source.declareCompanion()
        for (f in files) f.build()
    }
}
