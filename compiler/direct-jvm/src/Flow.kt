// A refinement belongs to a branch scope. Only facts from a surviving
// path can be reused after a conditional exit. No second tree is built.
internal fun BodyChecker.branch(scope:Scope,condition:Int,truth:Boolean) {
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
internal fun BodyChecker.narrow(scope:Scope,test:Int,truth:Boolean):Scope {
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
internal fun BodyChecker.condition(scope:Scope,n:Int,expected:Ty):Ty {
    val test=t.last(t.child(n,"CONDITION"))
    val yes=narrow(scope,test,true)
    val no=narrow(scope,test,false)
    val predicate=eval(scope,test,bool)
    if (predicate!=bool) invalidate()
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
internal fun BodyChecker.localProperty(scope: Scope, node: Int): Def {
    val d = file.declare(node, scope.home, true)
    val value = eval(scope, d.body, d.type)
    if (d.type.invalid && !t.has(node,"COLON")) d.type = value
    if (!inf.assign(value, d.type)) invalidate()
    if (!d.type.closedOver(variables)) d.type = unknown
    scope.define(d)
    return d
}

internal fun BodyChecker.cases(scope:Scope,n:Int,expected:Ty):Ty {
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
    if ((!fallback && !exhaustive) || (!hasSubject && paren>=0)) invalidate()
    val live=arms.filter { it!=bottom }
    return when {
        live.isEmpty() -> bottom
        live.all { inf.assign(it,expected) } -> expected
        live.all { it==live.first() } -> live.first()
        else -> miss("when join")
    }
}
