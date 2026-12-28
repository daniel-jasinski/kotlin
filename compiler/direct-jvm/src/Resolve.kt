data class Site(
    val t:Tree, val at:Int, val def:Def, val type:Ty, val dispatch:Ty?, val extension:Ty?,
    val names:List<String>, val inputs:List<Ty>, val formals:List<Ty>
)
class Reference(val tree:Tree,val node:Int,val id:String,val type:Ty,val function:Ty)
data class Body(val d:Def,val result:Ty,val checked:Boolean)
class Session(val module:Module) {
    val index=module.index
    val lookup=Lookup(index)
    val inference=Inference(index)
    val references=ArrayList<Reference>()
    // Erasing an annotation in a generic result can make two specializations
    // indistinguishable. Decline dependent member results in that case.
    val incompleteSpecializations=HashSet<Ty>()
    val sites=Bindings()
    val delegations = HashMap<Def,Def>()
    val bodies=ArrayList<Body>()
    val seen=HashSet<Def>()
    val issues=HashMap<String,Int>()
    fun analyze() {
        for (f in module.files) for (d in f.declarations) checkBody(d)
    }
    fun checkBody(d:Def) {
        if (d.tree==null || d in seen || d.evaluating) return
        d.evaluating=true
        val file=module.byTree.getValue(d.tree)
        val home=d.home
        val receiver=if (home.endsWith('/')) null else index.get(home)?.self
        val outer=Scope(file,home,receiver=receiver)
        val scope=outer.nest(d.ext)
        if (d.kind=="V" && receiver!=null && file.t.has(d.node,"EQ")) {
            for (p in file.initializerParameters[home].orEmpty()) {
                if (p.node>=0 && !file.t.has(p.node,"val") && !file.t.has(p.node,"var")) {
                    scope.introduce(p.node,p.name,p.localType())
                }
            }
        }
        BodyChecker(this,d,file).run(scope)
        seen.add(d)
        d.evaluating=false
    }
}
private val anyMembers = setOf("hashCode", "toString", "equals")
private val primitiveKeys = primitives.mapTo(HashSet()) { ROOT + it }
private val arithmetic=mapOf("+" to "plus","-" to "minus","*" to "times","/" to "div","%" to "rem",".." to "rangeTo")
private val unary=mapOf("+" to "unaryPlus","-" to "unaryMinus","!" to "not")
private val ignore=setOf("TYPE_REFERENCE","TYPE_ARGUMENT_LIST","TYPE_PARAMETER_LIST","MODIFIER_LIST","ANNOTATION_ENTRY","OPERATION_REFERENCE","LABEL_QUALIFIER","VALUE_ARGUMENT_NAME")
class BodyChecker(val session:Session,val root:Def,val file:FileInfo) {
    private val t=file.t
    private val index=session.index
    private val lookup=session.lookup
    private val bounds = index.sources[root.home]?.bounds?.takeIf { it.isNotEmpty() }?.let {
        root.vars + it
    } ?: root.vars
    private val variables = bounds.keys
    private val inf = if (bounds.isEmpty()) session.inference else Inference(index,bounds)
    private var valid=true
    private var returns=0
    private fun miss(reason:String):Ty {
        valid=false
        session.issues[reason]=(session.issues[reason] ?: 0)+1
        return unknown
    }
    private fun annotations(scope: Scope, node: Int) {
        val modifiers = t.child(node,"MODIFIER_LIST")
        t.each(modifiers) { n ->
            if (t.kind[n]=="ANNOTATION_ENTRY") {
                val args=t.nodes(t.child(n,"VALUE_ARGUMENT_LIST"),"VALUE_ARGUMENT")
                if(args.any { t.kind[t.last(it)]!="STRING_TEMPLATE" && t.kind[t.last(it)]!="CLASS_LITERAL_EXPRESSION" }) return@each
                for(arg in args) eval(scope,t.last(arg))
                val callee=t.child(n,"CONSTRUCTOR_CALLEE")
                val ty=file.type(t.child(callee,"TYPE_REFERENCE"),root.home,variables)
                if (!ty.invalid) t.inferred[n]=ty
            }
        }
    }
    fun run(scope:Scope) {
        if (root.name.all { it=='_' } && root.name.isNotEmpty() && !t.raw(t.child(root.node,"IDENTIFIER")).startsWith('`'))
            miss("reserved identifier")
        annotations(scope, root.node)
        val modifiers=t.child(root.node,"MODIFIER_LIST")
        val context=t.child(modifiers,"CONTEXT_PARAMETER_LIST")
        t.each(context) { p ->
            if (t.kind[p]=="VALUE_PARAMETER" && t.name(p)!="_")
                scope.introduce(p,t.name(p),file.type(t.child(p,"TYPE_REFERENCE"),root.home,variables))
        }
        for (p in root.params) {
            if (p.node>=0) annotations(scope,p.node)
            if (p.optional && p.node>=0) {
                val rhs=t.right(p.node)
                if (rhs>=0 && !inf.assign(eval(scope,rhs,p.type),p.type)) miss("default")
            }
            scope.introduce(p.node,p.name,p.localType())
        }
        if (root.kind=="C") {
            val owner = index.sources[root.home]
            if (owner?.primary === root) {
                for (expression in owner.delegates.values) eval(scope,expression)
            } else if (t.kind[root.node] == "SECONDARY_CONSTRUCTOR") {
                delegation(scope, owner)
            }
        }
        if (root.body<0) return
        if (root.kind=="E") {
            val call=t.child(root.body,"SUPER_TYPE_CALL_ENTRY")
            t.each(t.child(call,"VALUE_ARGUMENT_LIST")) { arg ->
                if(t.kind[arg]=="VALUE_ARGUMENT") eval(scope,t.last(arg))
            }
            return
        }
        val value=eval(scope,root.body,root.type)
        val block=t.kind[root.body]=="BLOCK"
        val inferred=when {
            block -> unit
            value.enhanced -> value.copy(enhanced=false)
            else -> value
        }
        if (root.type.invalid && !t.has(root.node,"COLON") && valid && !inferred.invalid && !inferred.key.startsWith('@')) root.type=inferred
        if (root.kind=="F") {
            if (block) {
                if (root.type!=unit && returns==0) valid=false
            } else if (!inf.assign(value,root.type)) valid=false
            session.bodies.add(Body(root,root.type,valid && !root.type.invalid))
        }
    }

    private fun delegation(scope: Scope, owner: ClassDeclaration?) {
        val call = t.child(root.node,"CONSTRUCTOR_DELEGATION_CALL")
        val ref = t.child(call,"CONSTRUCTOR_DELEGATION_REFERENCE")
        if (owner?.primary == null || t.raw(ref) != "this") {
            miss("unsupported constructor delegation")
            return
        }
        // No instance is available before the delegating constructor call.
        val before = scope.nest().apply { hidesReceiver = true }
        val args = t.nodes(t.child(call,"VALUE_ARGUMENT_LIST"),"VALUE_ARGUMENT").map {
            argument(before,t.last(it),t.raw(t.child(it,"VALUE_ARGUMENT_NAME")))
        }
        val choices = index.group(root.home,root.name).filter { it.kind == "C" }.map { Candidate(it) }
        val chosen = inf.solve(choices,args,owner.info.self,owner.info.params)
        if (chosen == null || chosen.target !== owner.primary || !inf.complete(chosen) ||
            args.any { it.lambda || it.ty.invalid } || t.has(root.node,"BLOCK")) {
            miss("unsupported constructor delegation")
            return
        }
        session.delegations[root] = chosen.target
    }

    private fun reference(scope:Scope,n:Int,recv:Ty?):Ty {
        val name=t.raw(n).trim('`')
        if (recv==null) {
            val d=scope.local(name)
            if (d!=null) {
                if (!d.type.closedOver(variables)) return miss("unbound variable")
                if (d.type.invalid) return miss("untyped local")
                session.sites.add(t,n,d,d.type)
                t.inferred[n]=d.type
                return scope.refined(d)
            }
        }
        if (recv==null && scope.shadowed(name)) return miss("unstable property")
        val candidates=if (recv?.variable==true && recv.parameter() in bounds) {
            val safe = t.up[n] >= 0 && t.kind[t.up[n]] == "SAFE_ACCESS_EXPRESSION"
            val dispatch = if (safe) recv.copy(key=recv.key+" & Any") else recv
            lookup.candidates(scope,name,false,bounds.getValue(recv.parameter())).map {
                if (it.extension != null) it.copy(extension=dispatch) else it.copy(dispatch=dispatch)
            }
        } else lookup.candidates(scope,name,false,recv)
        if (candidates.isEmpty()) {
            val c=lookup.qualifier(scope,name,recv)
            if (c!=null) return if (c.instance) c.self else Ty("@"+c.key)
        }
        // An inherited access on a refined local can still dispatch on the
        // declared type. Keep that evidence when refinement was unnecessary.
        if (recv!=null && candidates.size==1 && t.up[n]>=0 && t.kind[t.up[n]]=="DOT_QUALIFIED_EXPRESSION") {
            val left=t.up[n]+1
            if (t.kind[left]=="REFERENCE_EXPRESSION") {
                val original=scope.local(t.raw(left))?.type
                val choice=candidates.first()
                if (original!=null && !original.nullable && original!=recv && choice.d.home==original.key && choice.viewed==original)
                    return bind(scope,n,listOf(choice.copy(dispatch=original)),emptyList(),unknown,emptyList())
            }
        }
        return bind(scope,n,candidates,emptyList(),unknown,emptyList())
    }
    private fun argument(scope:Scope,x:Int,label:String="",want:Ty=unknown,trailing:Boolean=false):Arg {
        val literal=if (x>=0 && t.kind[x]=="INTEGER_CONSTANT") t.raw(x).replace("_","").toLongOrNull() else null
        val deferred=x>=0 && (t.kind[x]=="LAMBDA_EXPRESSION" || t.kind[x]=="CALLABLE_REFERENCE_EXPRESSION")
        val nested=x>=0 && (t.kind[x]=="CALL_EXPRESSION" || t.kind[x]=="DOT_QUALIFIED_EXPRESSION")
        return Arg(x,label,literal,if (deferred) unknown else eval(scope,x,if(nested) want else unknown),deferred,trailing)
    }
    private fun constructorHint(
        scope: Scope,
        choices: List<Candidate>,
        argument: Int,
        position: Int,
        label: String,
    ): Ty {
        if (choices.size < 2 || choices.any { it.d.kind != "C" }) return unknown
        if (t.kind[argument] != "CALL_EXPRESSION" || t.kind[argument + 1] != "REFERENCE_EXPRESSION") return unknown
        val name = t.raw(argument + 1).trim('`')
        val nested = lookup.candidates(scope, name, true, null).singleOrNull()?.d ?: return unknown
        val result = nested.type
        if (!result.open || result.variable || result.invalid) return unknown
        var hint: Ty? = null
        for (choice in choices) {
            val params = choice.d.params
            val parameter = if (label.isEmpty()) params.getOrNull(position) else params.find { it.name == label }
            val ty = parameter?.type ?: continue
            if (ty.invalid || ty.open) return unknown
            if (index.asParent(result, ty.key) == null) continue
            if (hint != null && hint != ty) return unknown
            hint = ty
        }
        return hint ?: unknown
    }

    private fun call(scope:Scope,n:Int,recv:Ty?,expected:Ty):Ty {
        val callee=n+1
        if (t.kind[callee]!="REFERENCE_EXPRESSION") return descend(scope,n)
        val name=t.raw(callee).trim('`')
        val local=if (recv==null) scope.local(name) else null
        val choices=lookup.candidates(scope,name,true,recv)
        val candidate=choices.singleOrNull()
        val args=ArrayList<Arg>(2)
        t.each(t.child(n,"VALUE_ARGUMENT_LIST")) { a ->
            if (t.kind[a]=="VALUE_ARGUMENT") {
                val label=t.raw(t.child(a,"VALUE_ARGUMENT_NAME"))
                val params=candidate?.d?.params
                val p=if (label.isEmpty()) params?.getOrNull(args.size) else params?.find { it.name==label }
                val formal=p?.type
                val want = when {
                    formal == null -> constructorHint(scope, choices, t.last(a), args.size, label)
                    formal.open -> unknown
                    else -> formal
                }
                args.add(argument(scope,t.last(a),label,want))
            }
        }
        t.each(n) { if (t.kind[it]=="LAMBDA_ARGUMENT") args.add(argument(scope,t.last(it),trailing=true)) }
        val typeArguments = t.child(n, "TYPE_ARGUMENT_LIST")
        val explicit = if (typeArguments < 0) emptyList() else t.nodes(typeArguments,"TYPE_PROJECTION").map {
            file.type(t.child(it,"TYPE_REFERENCE"),root.home,variables)
        }
        if (explicit.size==1 && !explicit[0].invalid) {
            for (option in choices) {
                val decl=option.d
                val output=decl.type
                if (decl.vars.size==1 && output.args.size==1 && output.args[0].invalid && decl.params.size==args.size)
                    session.incompleteSpecializations.add(Ty(output.key,explicit))
            }
        }
        if (local!=null && local.type.lambda) {
            val inputs=local.type.args.dropLast(1)
            val invoke=Def(local.type.key,"invoke","F",local.type.args.last(),inputs.mapIndexed { i,ty -> Parameter("p"+(i+1),ty) },origin="invoke")
            return bind(scope,callee,listOf(Candidate(invoke,local.type)),args,expected,explicit)
        }
        if (recv == null && name.firstOrNull()?.isUpperCase() == true &&
            choices.any { it.d.kind == "C" || it.d.name == "invoke" }) {
            val nearer = lookup.nearerCall(scope,name) { group ->
                // Keep ambiguous or incomplete groups. Treating them as
                // inapplicable could silently select the wrong factory.
                group.any { it.d.shape.invalidType } || args.any { it.lambda || it.ty.invalid } ||
                    group.any { inf.solve(listOf(it),args,unknown,explicit) != null }
            }
            if (nearer != null) return bind(scope,callee,nearer,args,expected,explicit)
        }
        // An inapplicable member does not hide a matching extension. Never
        // discard an ambiguity, an unknown parameter or a postponed argument.
        if (recv != null && candidate?.viewed != null && !recv.open && explicit.isEmpty() &&
            candidate.d.vars.isEmpty() && !candidate.d.shape.invalidType &&
            candidate.d.params.none { it.type.open || it.type.lambda } &&
            args.all { !it.ty.invalid && !it.lambda && it.literal == null && !it.ty.open && !it.ty.lambda } &&
            inf.solve(choices,args,expected,explicit) == null) {
            val extensions = lookup.imported(scope,name,true,recv)
            if (extensions.isNotEmpty()) return bind(scope,callee,extensions,args,expected,explicit)
        }
        return bind(scope,callee,choices,args,expected,explicit)
    }
    private fun callable(scope:Scope,n:Int,want:Ty):Reference? {
        if (!want.lambda || want.receiverFunction) return null
        val text=t.raw(n)
        val left=text.substringBefore("::")
        val name=text.substringAfter("::")
        val receiver=if (left.isEmpty()) null else index.get(file.typeName(left,scope.home))?.self ?: return null
        if (receiver!=null && (receiver.open || index.get(receiver.key)?.instance==true || scope.local(left)!=null)) return null
        val nested=receiver?.let { index.get(it.key+"."+name) }
        val methods=if (nested==null) lookup.candidates(scope,name,true,receiver)
            else index.group(nested.key,name).filter { it.kind=="C" }.map { Candidate(it) }
        val props=lookup.candidates(scope,name,false,receiver)
        val c=if (methods.isEmpty()) props.singleOrNull() else if (props.isEmpty()) methods.singleOrNull() else null
        val d=c?.d ?: return null
        val unbound=if (d.kind=="C" || receiver==null && c.dispatch==scope.self()) null else c.dispatch
        if (d.local || d.type.invalid || d.ext!=null || d.type.open || d.vars.isNotEmpty()) return null
        if (d.restricted && d.tree!==t || d.kind!="C" && unbound!=receiver || d.params.any { it.many || it.type.invalid || it.type.open }) return null
        if (!d.called && (receiver==null || d.tree?.has(d.node,"var")==true || d.tree==null && d.home!="kotlin/String")) return null
        val inputs=listOfNotNull(unbound)+d.params.map { it.type }
        if (inputs.size!=want.args.lastIndex || inputs.indices.any { !want.args[it].variable && inputs[it]!=want.args[it] }) return null
        if (!want.args.last().open && !inf.assign(d.type,want.args.last())) return null
        val args=listOfNotNull(unbound)+d.params.map { it.type.copy(parameterName=it.name) }+d.type
        val k=if (d.called) "KFunction" else "KProperty"
        val ty=Ty("kotlin/reflect/"+k+inputs.size,args)
        if (receiver!=null) {
            var child=n+1
            while (child<t.after[n]) {
                val key=file.typeName(t.raw(child),scope.home)
                val klass=index.get(key) ?: break
                val companion=klass.companionName
                t.inferred[child]=when {
                    klass.instance -> klass.self
                    companion!=null -> Ty(key+"."+companion)
                    klass.self==stringType -> Ty("kotlin/String.Companion")
                    else -> unit
                }
                if (t.kind[child]!="DOT_QUALIFIED_EXPRESSION") break
                child++
            }
        }
        val ref=Reference(t,n,d.id,ty,function(inputs,d.type))
        session.references.add(ref)
        return ref
    }
    private fun lambda(scope:Scope,n:Int,ty:Ty,hint:Ty=unknown):Ty {
        val fn=t.child(n,"FUNCTION_LITERAL")
        val target=if (ty.receiverFunction) ty.args.first() else null
        val nested=scope.nest(if (!ty.lambda) unknown else target)
        nested.hidesReceiver=!ty.lambda
        val params=t.parameters(fn)
        val wants=if (ty.lambda) ty.args.subList(if (target==null) 0 else 1,ty.args.lastIndex).map { if (it.parameterName==null) it else it.copy(parameterName=null) } else emptyList()
        if (ty.lambda && (params.isNotEmpty() && params.size!=wants.size ||
            params.isEmpty() && (wants.size>1 || wants.isNotEmpty() && t.has(fn,"ARROW")))) return unknown
        if (params.isEmpty()) {
            if (wants.size==1) nested.introduce(n,"it",wants.first())
            else if (!ty.lambda) nested.introduce(n,"it",unknown)
        } else for ((i,p) in params.withIndex()) {
            val declared=file.type(t.child(p,"TYPE_REFERENCE"),root.home,variables)
            val formal=wants.getOrNull(i)
            if (formal!=null && !formal.open && !declared.invalid && formal!=declared) return unknown
            val chosen=if (declared.invalid) formal ?: unknown else declared
            nested.introduce(p,t.name(p),chosen)
        }
        val expected=ty.args.lastOrNull() ?: unknown
        val block=t.child(fn,"BLOCK")
        val end=t.last(block)
        val inferFromContext=end>=0 && t.kind[end]=="CALL_EXPRESSION" && expected.variable && !hint.invalid && !hint.open
        val value=eval(nested,block,if (inferFromContext) hint else expected)
        if (expected==unit && !value.invalid && block>=0) t.inferred[block]=unit
        return if (!ty.lambda || wants.any { it.invalid } || value.invalid) unknown
            else function(if (target==null) wants else listOf(target)+wants,when {
                expected==unit || (!expected.variable && inf.assign(value,expected)) -> expected
                expected.nullable && expected.variable -> value.optional()
                else -> value
            }, ty.suspending).copy(receiverFunction=target!=null)
    }
    // A star in a nested type argument prevents exact specialization, but a
    // different outer classifier can still rule that constructor out.
    private fun disjointConstructor(d: Def, args: List<Arg>): Boolean {
        if (d.kind != "C" || d.shape.spread) return false
        for ((i, arg) in args.withIndex()) {
            val p = if (arg.label.isEmpty()) d.params.getOrNull(i) else d.params.find { it.name == arg.label }
            val formal = p?.type ?: continue
            val actual = arg.ty
            if (!formal.invalid || formal.key == UNKNOWN || formal.args.isEmpty() || formal.variable) continue
            if (actual.invalid || actual.open || actual.key == bottom.key || actual.key.startsWith("java/")) continue
            if (actual.key == formal.key || index.get(actual.key) == null || index.get(formal.key) == null) continue
            if (index.asParent(actual, formal.key) == null) return true
        }
        return false
    }

    private fun bind(scope:Scope,n:Int,choices:List<Candidate>,args:List<Arg>,expected:Ty,types:List<Ty>):Ty {
        val choicesSafe = if (choices.size > 1 && choices.any { it.d.shape.invalidType && !disjointConstructor(it.d, args) }) emptyList() else choices
        val sol=inf.solve(choicesSafe,args,expected,types)
        if (sol==null) {
            if (choicesSafe.isNotEmpty() && choicesSafe.all { it.d.kind == "C" && !it.d.shape.invalidType } &&
                args.none { it.ty.invalid } && t.kind[n] == "REFERENCE_EXPRESSION") {
                val owner = choicesSafe.first().d.home
                val companion = index.get(owner)?.companionName
                if (companion != null) {
                    val invokes = lookup.candidates(scope, "invoke", true, Ty("$owner.$companion")).filter { it.d.operator }
                    return bind(scope, n, invokes, args, expected, types)
                }
            }
            for (arg in args) if (arg.lambda && t.kind[arg.node]=="LAMBDA_EXPRESSION") lambda(scope,arg.node,unknown)
            return miss(if (choices.isEmpty()) "lookup" else "applicability")
        }
        val d=sol.target
        if (sol.choice.extension?.key?.startsWith("java/")==true) return miss("unindexed Java members")
        if (d===root && sol.choice.extension!=null && sol.choice.extension.key!=d.ext?.key) return miss("narrowed recursive extension")
        if (d.kind=="V" && d.home.endsWith('/') && d.ext==null && !root.home.endsWith('/') && index.get(root.home)?.parents?.isNotEmpty()==true) return miss("incomplete inherited property scope")
        if (d.kind=="V" && sol.choice.dispatch?.open==true && sol.choice.dispatch.args.isNotEmpty() && root.ext?.key!=sol.choice.dispatch.key &&
            !(sol.choice.viewed == sol.choice.dispatch && d.tree != null && sol.choice.dispatch.closedOver(variables))) return miss("open dispatch")
        // A caller variable and a library property parameter can share the
        // same spelling. Structural equality cannot establish their bounds.
        if (d.kind == "V" && d.origin == "library" && d.ext?.open == true &&
            d.ext == sol.choice.extension && d.type.open) return miss("unresolved extension bounds")
        if (d.type.open && d.vars.isNotEmpty() && t.raw(t.child(root.node,"TYPE_REFERENCE")).contains('@')) return miss("annotated context")
        if (d.type.invalid && d.body>=0) session.checkBody(d)
        if (d.restricted && d.tree!==t) return miss("visibility")
        val names=if (d.params.isEmpty()) null else ArrayList<String>(args.size)
        val actual=if (d.params.isEmpty()) null else ArrayList<Ty>(args.size)
        for ((i,arg) in args.withIndex()) {
            val p=d.params[sol.slots[i]]
            val expectedArg=p.type.sub(sol.vars)
            if (arg.lambda) {
                val reference=t.kind[arg.node]=="CALLABLE_REFERENCE_EXPRESSION"
                val ref=if (reference) callable(scope,arg.node,expectedArg) ?: return miss("reference") else null
                val hint=if (d.type.variable && d.type==expectedArg.args.lastOrNull()) expected else unknown
                arg.ty=ref?.type ?: lambda(scope,arg.node,expectedArg,hint)
                if (arg.ty.invalid || !inf.constrain(p.type,ref?.function ?: arg.ty,sol)) return miss("lambda")
            }
            if (arg.lambda) t.inferred[arg.node]=arg.ty
            if (arg.literal!=null && expectedArg.acceptsIntegerLiteral())
                arg.ty=expectedArg.optional(false)
            if (arg.literal!=null) t.inferred[arg.node]=arg.ty
            if (!p.many || i==d.params.lastIndex) {
                names!!.add(p.name)
                actual!!.add(if(p.many) expectedArg else arg.ty)
            }
        }
        if (!inf.complete(sol)) return miss("inference")
        // A throwing lambda may be typed before the other lambda fixes the result.
        for (i in args.indices) {
            val a = args[i]
            if (!a.lambda || !a.ty.lambda || a.ty.args.last() != bottom) continue
            val wanted = d.params[sol.slots[i]].type.sub(sol.vars)
            if (!wanted.lambda || wanted.args.last() == bottom) continue
            a.ty = a.ty.copy(args = a.ty.args.dropLast(1) + wanted.args.last())
            t.inferred[a.node] = a.ty
            actual!![i] = a.ty
        }
        if (d.vars.isNotEmpty() && args.isEmpty() && types.isEmpty()) {
            for ((key, bound) in d.vars) {
                val inferred = sol.vars[key] ?: continue
                if (bound == anyType && inferred.variable && bounds[inferred.parameter()]?.nullable == true) {
                    return miss("non-null type parameter bound")
                }
            }
        }
        if (d.params.lastOrNull()?.many==true && actual!!.lastOrNull()?.open==true) return miss("vararg")
        val result=sol.result
        if (result.invalid) return miss("inference")
        val choice=sol.choice
        val members = sol.members
        if (choice.dispatch?.invalid==true || choice.extension?.invalid==true || choice.dispatch?.nullable==true) return miss("receiver evidence")
        if (choice.extension!=null && d.name in anyMembers) return miss("Any member")
        if (choice.extension!=null && d.ext?.variable==true && (choice.extension.open || d.name=="to" && (choice.extension.key !in primitiveKeys || choice.extension.nullable || args.any { it.ty.open }))) return miss("open extension receiver")
        if (choice.extension!=null && d.name=="contains") return miss("collection operator")
        if (result.open && result!=root.type && sol.target.vars.isNotEmpty() && !(d.kind=="C" && d.tree!=null && result.closedOver(variables))) return miss("unresolved variable")
        if (d.id=="kotlin/String.plus" && t.kind[n]=="OPERATION_REFERENCE") return stringType
        if (choice.viewed!=null && d.type.open && choice.viewed in session.incompleteSpecializations)
            return miss("incomplete specialization")
        if (choice.viewed?.open==true && choice.dispatch?.key!=choice.viewed.key && d.type.open) return miss("open inherited substitution")
        val declared=if (choice.viewed!=null && choice.dispatch!=null && choice.viewed.key!=choice.dispatch.key && (members.isNotEmpty() || choice.specializedOwner != null)) {
            val declaredParams = if (d.params.none { it.optional }) d.params else d.params.map { it.copy(optional=false) }
            Def(choice.specializedOwner ?: choice.dispatch.key,d.name,d.kind,result,declaredParams,origin="inherited")
        } else d
        // A substituted member of a generic owner can inherit its default
        // arguments. Exposing declaration flags requires the override chain.
        if (d.origin=="library" && members.isNotEmpty() && d.params.any { it.optional } &&
            d.params.any { it.type.open } && sol.defaultsUsed>0) return miss("inherited default provenance")
        val evidence=if (d.params.isEmpty()) null else CallTypes(names!!,actual!!,d.params.map { it.type.sub(members) })
        session.sites.add(t,n,declared,result,choice.dispatch,choice.extension,evidence)
        return result
    }
    private fun branch(scope:Scope,condition:Int,truth:Boolean) {
        if (condition<0) return
        val op=t.child(condition,"OPERATION_REFERENCE")
        if (op<0) return
        val logical=t.raw(op)
        if (logical=="||" && !truth || logical=="&&" && truth) {
            branch(scope,condition+1,truth)
            branch(scope,t.last(condition),truth)
            return
        }
        if (t.kind[condition+1]!="REFERENCE_EXPRESSION") return
        val d=scope.local(t.raw(condition+1)) ?: return
        if (t.has(d.node,"var")) return
        val rhs=t.last(condition)
        val key=t.raw(op)
        if (d.type.variable && (key=="is" || key=="!is" || t.kind[rhs]=="NULL")) {
            scope.refine(d, unknown)
            return
        }
        if (t.kind[rhs]=="NULL" && (key=="!=" && truth || key=="==" && !truth)) scope.refine(d, d.type.optional(false))
        if (key=="is" && truth || key=="!is" && !truth) {
            val proposed=file.type(rhs,root.home,variables)
            scope.refine(d, if (inf.assign(proposed,d.type)) proposed else unknown)
        }
    }
    private fun narrow(scope:Scope,test:Int,truth:Boolean):Scope {
        if (test<0 || t.kind[test+1]!="THIS_EXPRESSION") return scope.nest()
        val key=t.raw(t.child(test,"OPERATION_REFERENCE"))
        val rhs=t.last(test)
        val ty=when {
            key=="is" && truth || key=="!is" && !truth -> file.type(rhs,root.home,variables)
            (key=="==" && !truth || key=="!=" && truth) && t.kind[rhs]=="NULL" -> scope.self().optional(false)
            else -> return scope.nest()
        }
        return scope.nest(if (!scope.self().open && inf.assign(ty,scope.self())) ty else unknown).apply { hidesReceiver=true }
    }
    private fun condition(scope:Scope,n:Int,expected:Ty):Ty {
        val test=t.last(t.child(n,"CONDITION"))
        val yes=narrow(scope,test,true)
        val no=narrow(scope,test,false)
        val predicate=eval(scope,test,bool)
        if (predicate!=bool) valid=false
        branch(yes,test,true)
        branch(no,test,false)
        val then = t.last(t.child(n,"THEN"))
        val left = eval(yes,then,expected)
        val other = t.last(t.child(n,"ELSE"))
        // The last expression of a Unit lambda has an expected Unit
        // result. Preserve the actual exit type for flow analysis.
        if (other < 0 && expected == unit && then >= 0 && t.kind[then] == "BLOCK")
            t.inferred[then] = unit
        val right = if (other < 0) unit else eval(no,other,expected)
        if (left==bottom || right==bottom) {
            val live = if (left==bottom) right else left
            if (live == bottom) return bottom
            scope.inheritFlow(if (left==bottom) no else yes)
            // Exiting arms refine the next statement. A surrounding return
            // can still impose a nullable expected type on the whole if.
            return if (other >= 0 && t.kind[t.up[n]] == "RETURN" &&
                expected.nullable && inf.assign(live,expected)) expected else live
        }
        if (left.key!=right.key && index.get(left.key)?.flavor=="ENUM_CLASS" && index.get(right.key)?.flavor=="ENUM_CLASS")
            return miss("enum intersection")
        if (t.kind[t.up[n]]=="WHEN_ENTRY" && !expected.invalid) {
            if (right==bottom.optional() && inf.assign(left,expected)) return left.optional()
            if (left==bottom.optional() && inf.assign(right,expected)) return right.optional()
            val common=index.commonParent(left,right)
            if(common!=null && inf.assign(common,expected)) return common
        }
        if (inf.assign(left,expected) && inf.assign(right,expected)) return expected
        if (left==right) return left
        if (other<0) return unit
        return miss("branch join")
    }
    private fun localProperty(scope: Scope, node: Int): Def {
        val d = file.declare(node, scope.home, true)
        val value = eval(scope, d.body, d.type)
        if (d.type.invalid && !t.has(node,"COLON")) d.type = value
        if (!inf.assign(value, d.type)) valid = false
        if (!d.type.closedOver(variables)) d.type = unknown
        scope.define(d)
        return d
    }

    private fun cases(scope:Scope,n:Int,expected:Ty):Ty {
        val paren=t.child(n,"LPAR")
        val subject=if (paren>=0) paren+1 else -1
        val hasSubject = subject >= 0
        val residual = scope.nest()
        val declared = if (hasSubject && t.kind[subject] == "PROPERTY") localProperty(residual, subject) else null
        val subjectType = declared?.type ?: if (hasSubject) eval(scope, subject) else unknown
        val d = declared ?: if (hasSubject && t.kind[subject] == "REFERENCE_EXPRESSION") scope.local(t.raw(subject)) else null
        // The implicit subject read keeps the declared local type.
        val declaredSubject = d?.type ?: subjectType
        val temp = if (subjectType.invalid || subjectType.open || subjectType.key.startsWith('@')) null
            else Def("<local>/", declared?.name ?: "<when-subject>", "V", declaredSubject,
                tree = t, node = subject, origin = "when")
        val remaining=index.enumEntries(subjectType.key)
        val arms=ArrayList<Ty>()
        var fallback=false
        t.each(n) { i ->
            if (t.kind[i]=="WHEN_ENTRY") {
                val patterns=t.nodes(i,"WHEN_CONDITION_IS_PATTERN")
                if(temp!=null) for (test in patterns) {
                    session.sites.add(t,test,temp,declaredSubject)
                    t.inferred[test]=bool
                }
                val pattern=if (t.has(i,"WHEN_CONDITION_WITH_EXPRESSION")) -1 else patterns.singleOrNull() ?: -1
                val thisMatch=t.has(n,"THIS_EXPRESSION") && patterns.isNotEmpty()
                val ty=if (pattern>=0 && t.raw(pattern).startsWith("is ")) file.type(t.child(pattern,"TYPE_REFERENCE"),root.home,variables) else unknown
                val nested=if (thisMatch) {
                    val current=scope.self()
                    val proven=if (!current.open && inf.assign(ty,current)) ty else unknown
                    scope.nest(proven).apply { hidesReceiver=true }
                } else residual.nest()
                if (t.has(i,"else")) fallback=true
                if (patterns.isNotEmpty() && d!=null) {
                    nested.refine(d, if (!d.type.open && !t.has(d.node,"var") && inf.assign(ty,d.type)) ty else unknown)
                } else if (subject>=0 && patterns.isNotEmpty()) nested.blocked=t.raw(subject)
                t.each(i) { j -> if (t.kind[j]=="WHEN_CONDITION_WITH_EXPRESSION") {
                    val test=t.last(j)
                    if (temp!=null) session.sites.add(t,test,temp,declaredSubject)
                    val before=session.sites.size
                    val value=eval(nested,test)
                    if(remaining!=null && session.sites.size>before && value==subjectType) remaining.remove(session.sites.lastSymbol())
                    if (!hasSubject && test>=0 && t.nodes(i,"WHEN_CONDITION_WITH_EXPRESSION").size==1) {
                        branch(nested,test,true)
                        branch(residual,test,false)
                    } else if (test>=0 && t.kind[test]=="IS_EXPRESSION") branch(nested,test,true)
                } }
                arms.add(eval(nested,t.last(i),expected))
            }
        }
        val exhaustive=remaining!=null && remaining.isEmpty() && !subjectType.nullable
        if ((!fallback && !exhaustive) || (!hasSubject && paren>=0)) valid=false
        val live=arms.filter { it!=bottom }
        return when {
            live.isEmpty() -> bottom
            live.all { inf.assign(it,expected) } -> expected
            live.all { it==live.first() } -> live.first()
            else -> miss("when join")
        }
    }
    private fun block(scope:Scope,n:Int,expected:Ty):Ty {
        val inner=scope.nest()
        var last=unit
        t.each(n) { x ->
            when (t.kind[x]) {
                "LBRACE","RBRACE","SEMICOLON" -> Unit
                "PROPERTY" -> {
                    localProperty(inner, x)
                    last=unit
                }
                "FUNCTION" -> {
                    val d=file.declare(x,scope.home,true)
                    inner.define(d)
                    miss("local function")
                }
                else -> last=eval(inner,x,if (t.after[x]==t.after[n]) expected else unknown)
            }
        }
        return last
    }
    private fun binary(scope:Scope,n:Int,expected:Ty):Ty {
        val op=t.child(n,"OPERATION_REFERENCE")
        val key=t.raw(op)
        val lhs=n+1
        val rhs=t.last(n)
        if (key in listOf("=","+=","-=","*=","/=","%=")) {
            eval(scope,rhs)
            scope.local(t.raw(lhs))?.let { scope.refine(it, unknown) }
            return miss("assignment")
        }
        if (key == "in" || key == "!in") {
            val receiver = eval(scope,rhs)
            val item = argument(scope,lhs)
            // Kotlin membership calls the right operand, with the left as its argument.
            val candidates = lookup.candidates(scope,"contains",true,receiver).filter { it.d.operator && it.d.type == bool }
            val result = bind(scope,op,candidates,listOf(item),bool,emptyList())
            return if (result == bool) bool else miss("membership")
        }
        val left=eval(scope,lhs)
        if (key=="is" || key=="!is") return bool
        if (key=="&&" || key=="||") {
            val right=narrow(scope,lhs,key=="&&")
            branch(right,lhs,key=="&&")
            eval(right,rhs,bool)
            return bool
        }
        val arg=argument(scope,rhs)
        if (key in listOf("==","!=","===","!==")) return bool
        if (key=="?:" && left.open) return miss("intersection refinement")
        if (key=="?:") return if (!left.invalid && (arg.ty==bottom || arg.ty==left.optional(false))) left.optional(false) else miss("elvis")
        if (key == "<" || key == ">" || key == "<=" || key == ">=") {
            val candidates = lookup.candidates(scope,"compareTo",true,left).filter {
                it.d.type == intType && (it.d.operator || it.d.home in primitiveKeys)
            }
            return if (bind(scope,op,candidates,listOf(arg),intType,emptyList()) == intType) bool else unknown
        }
        val name=arithmetic[key] ?: key
        return bind(scope,op,lookup.candidates(scope,name,true,left),listOf(arg),expected,emptyList())
    }
    private fun descend(scope:Scope,n:Int):Ty {
        val sub=scope.nest()
        t.each(n) { if (t.after[it]>it+1 && t.kind[it] !in ignore) eval(sub,it) }
        return miss(t.kind[n])
    }
    private fun eval(scope:Scope,n:Int,expected:Ty=unknown,recv:Ty?=null):Ty {
        if (n<0) return miss("absent")
        val result = evaluate(scope,n,expected,recv)
        if (t.inferred[n]==null) t.inferred[n] = if (result.key.startsWith('@')) {
            val c=index.get(result.key.drop(1))
            if (c?.companionName!=null) Ty(c.key+"."+c.companionName) else unit
        } else result
        return result
    }
    private fun evaluate(scope:Scope,n:Int,expected:Ty,recv:Ty?):Ty {
        return when (t.kind[n]) {
            "BLOCK" -> block(scope,n,expected)
            "PARENTHESIZED" -> eval(scope,n+2,expected)
            "REFERENCE_EXPRESSION" -> reference(scope,n,recv)
            "CALL_EXPRESSION" -> call(scope,n,recv,expected)
            "LAMBDA_EXPRESSION" -> lambda(scope,n,expected)
            "DOT_QUALIFIED_EXPRESSION","SAFE_ACCESS_EXPRESSION" -> {
                val obj=eval(scope,n+1)
                val safe=t.kind[n]=="SAFE_ACCESS_EXPRESSION"
                val ty=eval(scope,t.last(n),expected,if (safe) obj.optional(false) else obj)
                if (safe && obj.nullable) ty.optional() else ty
            }
            "BINARY_WITH_TYPE" -> {
                val value = eval(scope,n+1)
                val target = file.type(t.last(n),root.home,variables)
                val op = t.raw(t.child(n,"OPERATION_REFERENCE"))
                if (value.invalid || target.invalid || target.open || target.args.isNotEmpty() ||
                    target.platform || target.enhanced || op !in setOf("as","as?")) return miss("unsupported cast")
                if (op == "as?") target.optional() else target
            }
            "BINARY_EXPRESSION","IS_EXPRESSION" -> binary(scope,n,expected)
            "PREFIX_EXPRESSION" -> {
                val op=t.child(n,"OPERATION_REFERENCE")
                val target=t.last(n)
                val value=eval(scope,target)
                if (t.kind[target]=="INTEGER_CONSTANT") value
                else bind(scope,op,lookup.candidates(scope,unary[t.raw(op)] ?: "",true,value),emptyList(),expected,emptyList())
            }
            "POSTFIX_EXPRESSION" -> {
                val ty=eval(scope,n+1)
                if (t.raw(t.last(n))=="!!") ty.optional(false) else miss("postfix")
            }
            "NULL" -> bottom.optional()
            "INTEGER_CONSTANT" -> {
                val token = t.raw(n)
                if (token.endsWith('_') || token.endsWith("_L")) return miss("misplaced separator")
                val raw=token.replace("_","")
                when {
                    raw.endsWith("L") -> Ty("kotlin/Long")
                    raw.toLongOrNull()==null -> miss("non-decimal")
                    raw.toLong()>Int.MAX_VALUE -> Ty("kotlin/Long")
                    expected.key in listOf("kotlin/Long","kotlin/Short","kotlin/Byte") -> expected.optional(false)
                    else -> intType
                }
            }
            "FLOAT_CONSTANT" -> if (t.raw(n).endsWith("f",true)) Ty("kotlin/Float") else Ty("kotlin/Double")
            "BOOLEAN_CONSTANT" -> bool
            "CHARACTER_CONSTANT" -> if (validCharToken(t.raw(n))) Ty("kotlin/Char") else miss("invalid character literal")
            "STRING_TEMPLATE" -> {
                t.each(n) { part ->
                    if (t.kind[part]=="LITERAL_STRING_TEMPLATE_ENTRY" || t.kind[part]=="ESCAPE_STRING_TEMPLATE_ENTRY") t.inferred[part]=stringType
                    if ("INTERPOLATION" in t.kind[part] || t.kind[part].startsWith("LONG_STRING") || t.kind[part].startsWith("SHORT_STRING"))
                        t.each(part) { if (t.after[it]>it+1) eval(scope,it) }
                }
                stringType
            }
            "THIS_EXPRESSION" -> if (t.raw(n)=="this") {
                val original=scope.originalReceiver()
                if(!original.invalid) t.inferred[n]=original
                scope.self()
            } else miss("label")
            "WHEN" -> cases(scope,n,expected)
            "ARRAY_ACCESS_EXPRESSION" -> {
                val obj=eval(scope,n+1)
                val args=ArrayList<Arg>(2)
                t.each(t.child(n,"INDICES")) { i ->
                    if(t.kind[i] !in listOf("LBRACKET","RBRACKET","COMMA")) args.add(argument(scope,i))
                }
                bind(scope,n,lookup.candidates(scope,"get",true,obj),args,expected,emptyList())
            }
            "CLASS_LITERAL_EXPRESSION" -> {
                val child=n+1
                if (t.kind[child]!="REFERENCE_EXPRESSION" || scope.local(t.raw(child))!=null) return miss("class expression")
                val owner=index.get(file.typeName(t.raw(child),root.home)) ?: return miss("class literal")
                if (owner.self.open) return miss("generic class literal")
                t.inferred[child]=owner.self
                Ty("kotlin/reflect/KClass",listOf(owner.self))
            }
            "CALLABLE_REFERENCE_EXPRESSION" -> miss("callable reference")
            "IF" -> condition(scope,n,expected)
            "RETURN" -> {
                val result=if (t.last(n)==n+1) unit else eval(scope,t.last(n),root.type)
                if (!inf.assign(result,root.type)) valid=false
                returns++
                bottom
            }
            "THROW" -> { eval(scope,t.last(n)); bottom }
            "TYPE_REFERENCE" -> unknown
            else -> descend(scope,n)
        }
    }
}

// The lexer accepts incomplete character tokens for error recovery.
private fun validCharToken(text: String): Boolean {
    if (text.length < 3 || text.first() != '\'' || text.last() != '\'') return false
    return when (text.length) {
        3 -> text[1] != '\\' && text[1] != '\''
        4 -> text[1] == '\\' && text[2] in "tbnr\"$'\\"
        8 -> text.startsWith("'\\u") && (3..6).all { text[it].digitToIntOrNull(16) != null }
        else -> false
    }
}
