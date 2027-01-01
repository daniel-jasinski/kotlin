#!/usr/bin/env python3
"""Prints random composable programs for compose.sh, one for each seed.

Arguments: the first seed and the number of programs.

Every program is valid, comes to an end and prints no identity of an object.
An expression is built for a type in a context, which is a dictionary:

* comp: whether composable code may be called
* vars: the variables in scope
* rets, loops: what can leave the code, such as `return@Box` or `break`
* place: whether the code runs as part of the function around it
* depth, result: how deep it is nested, and the type that `return` needs

Every third program has its functions in a library of its own.
"""
import random
import sys

MORE = ['W<Int>', 'W<U>', 'M', 'Pair<Int, String>', 'Double', 'Long', 'I', 'Set<String>', 'W<List<Int>>', 'Char', 'Float']
T = ['Int', 'String', 'Boolean', 'S', 'U', 'List<Int>', 'E', 'V', 'Int?', '() -> Int', 'C', 'CI'] + MORE
W = [9, 8, 4, 3, 2, 2, 2, 2, 2, 4, 5, 2] + [1] * len(MORE)
SHOWN = ['Int', 'String', 'Boolean', 'S', 'U', 'List<Int>', 'E', 'V', 'Int?'] + MORE
NAME = {'C': '@Composable () -> Unit', 'CI': '@Composable (Int) -> Unit'}
HEAD = '''import tree.*
import androidx.compose.runtime.*

data class S(val a: Int, val b: String)
class U(var a: Int) { override fun toString() = "U$a" }
enum class E { A, B, D }
class W<T>(val t: T) { override fun toString() = "W$t"; override fun equals(other: Any?) = other is W<*> && other.t == t; override fun hashCode() = 1 }
class M(val l: List<Int>, private val n: Int) { override fun toString() = "M$l$n" }
@Immutable interface I { val k: Int }
data class J(override val k: Int) : I
@JvmInline value class V(val v: Int)
val LocalN = compositionLocalOf { 7 }
val LocalS = staticCompositionLocalOf { "st" }
fun plain(f: () -> Int): Int = f() + 1
inline fun twice(f: (Int) -> Unit) { f(1); f(2) }
fun said(s: String): String { log.add("said $s"); return s }
@Composable fun <T> Gen(x: T, f: @Composable (T) -> Unit) { log.add("Gen"); f(x) }
@Composable fun <T : Any> Opt(x: T?, other: @Composable () -> Unit = { Line("none") }, f: @Composable T.() -> Unit) { log.add("Opt"); if (x != null) x.f() else other() }
@Composable inline fun <T> Inl(x: T, n: Int = 1, f: @Composable (T) -> Unit) { log.add("Inl $n"); f(x) }
@Composable fun <T> keep(x: T): T = rememberUpdatedState(x).value
@Composable inline fun <reified T> named(x: T, crossinline f: () -> String = { "nm" }): String = remember(x) { T::class.simpleName + f() }
val Int.more: Int @Composable get() = remember(this) { this + 1 }
interface Face { @Composable fun Show(n: Int, s: String = "d$n"); @Composable fun num(n: Int = 3): Int }
class FA(val k: Int) : Face { @Composable override fun Show(n: Int, s: String) { Line("FA $k $n $s") }; @Composable override fun num(n: Int): Int = remember(n) { n + k } }
object FB : Face { @Composable override fun Show(n: Int, s: String) { Box("FB") { Line("$n $s") } }; @Composable override fun num(n: Int): Int = n * 2 }
fun interface Sam { @Composable fun Draw(n: Int) }
@Composable fun Sams(n: Int, s: Sam) { log.add("Sams"); s.Draw(n) }
@Composable fun Plain() { Line("plain") }
'''

# What the code may do with a parameter of an inline function.
ANYTHING, IN_PLACE, CALLED = 0, 1, 2


class Var:
    def __init__(self, name, type, mut=False, state=False, limit=ANYTHING):
        self.name, self.type, self.mut, self.state, self.limit = name, type, mut, state, limit


class Fn:
    pass


class Program:

    def __init__(g, seed): g.seed = seed; g.r = random.Random(seed); g.n = 0; g.fns = []; g.budget = 0

    def new(g, p): g.n += 1; return f'{p}{g.n}'

    def chance(g, p): return g.r.random() < p

    def vars(g, c, t): return [v for v in c['vars'] if v.type == t and not v.limit]
    # ---- expressions ----

    def ex(g, c, t, d=2):
        r = g.r; vs = g.vars(c, t)
        if c['comp'] and d > 0 and g.chance(.16):
            e = g.comp(c, t, d)
            if e: return e
        if d > 0 and g.chance(.07) and t not in ('C', 'CI'):
            a, b = g.ex(c, t, d-1), g.ex(c, t, d-1)
            if t == '() -> Int': a, b = f'({a})', f'({b})'
            return f'(if ({g.ex(c, "Boolean", d-1)}) {a} else {b})'
        if d > 0 and g.chance(.04) and t in ('Int', 'String'): return f'when ({g.ex(c, "Int", 0)} % 3) {{ 0 -> {g.ex(c, t, d-1)}; 1 -> {g.ex(c, t, d-1)}; else -> {g.ex(c, t, d-1)} }}'
        if vs and g.chance(.6 if d > 0 else .85): return r.choice(vs).name
        e = lambda u: g.ex(c, u, d-1)
        if t == 'Int':
            if d <= 0: return str(r.randint(0, 9))
            k = r.randint(0, 9)
            fs = [v for v in c['vars'] if v.type == '() -> Int' and (not v.limit or v.limit == CALLED or c['place'])]
            if k < 3: return f'({e("Int")} {r.choice("+-*")} {e("Int")})'
            if k == 3: return f'{e("String")}.length'
            if k == 4: return f'{e("S")}.a'
            if k == 5: return f'{e("List<Int>")}.size'
            if k == 6 and fs: return f'{r.choice(fs).name}()'
            if k == 7: return r.choice([f'({e("Int?")} ?: {e("Int")})', f'{e("W<Int>")}.t', f'{e("Pair<Int, String>")}.first', f'{e("Double")}.toInt()', f'{e("I")}.k', f'{e("Long")}.toInt()'])
            if k == 8: return f'plain {g.lam(c, d)}'
            return f'({e("Int")} % {r.randint(2, 4)})'
        if t == 'String':
            if d <= 0: return '"' + r.choice('xyzw') + '"'
            k = r.randint(0, 4)
            if k < 2: return f'"{r.choice("klm")}${{{e(r.choice(SHOWN))}}}"'
            if k == 2: return f'({e("String")} + {e("Int")})'
            if k == 3: return f'{e("S")}.b'
            return f'said({e("String")})' if g.chance(.4) else f'{e("E")}.name'
        if t == 'Boolean':
            if d <= 0: return r.choice(['true', 'false'])
            k = r.randint(0, 5)
            if k < 2: return f'({e("Int")} {r.choice(["<", ">", "==", "!="])} {e("Int")})'
            if k == 2: return f'({e("Boolean")} {r.choice(["&&", "||"])} {e("Boolean")})'
            if k == 3: return f'!{e("Boolean")}'
            if k == 4: return f'({e("String")} == {e("String")})'
            return f'({e("Int?")} {r.choice(["==", "!="])} null)'
        if t == 'S': return f'S({g.ex(c, "Int", d-1)}, {g.ex(c, "String", d-1)})'
        if t.startswith('W<'): return f'W({g.ex(c, t[2:-1], d-1)})'
        if t == 'M': return f'M({g.ex(c, "List<Int>", d-1)}, {g.ex(c, "Int", d-1)})'
        if t == 'Pair<Int, String>': return f'({g.ex(c, "Int", d-1)} to {g.ex(c, "String", d-1)})'
        if t == 'Double': return f'{g.ex(c, "Int", d-1)}.toDouble()'
        if t == 'Float': return f'{g.ex(c, "Int", d-1)}.toFloat()'
        if t == 'Long': return f'{g.ex(c, "Int", d-1)}.toLong()'
        if t == 'Char': return f'"abcdefgh"[{g.ex(c, "Int", d-1)} and 7]'
        if t == 'I': return f'J({g.ex(c, "Int", d-1)})'
        if t == 'Set<String>': return f'setOf({g.ex(c, "String", d-1)}, "s")'
        if t == 'U': return f'U({g.ex(c, "Int", d-1)})'
        if t == 'V': return f'V({g.ex(c, "Int", d-1)})'
        if t == 'E': return r.choice(['E.A', 'E.B', 'E.D']) if g.chance(.7) else f'E.entries[({g.ex(c, "Int", d-1)} and 7) % 3]'
        if t == 'List<Int>': return 'listOf(' + ', '.join(g.ex(c, 'Int', 0) for _ in range(r.randint(1, 3))) + ')' if g.chance(.7) else f'List(({g.ex(c, "Int", d-1)} and 3)) {{ it }}'
        if t == 'Int?': return '(null as Int?)' if g.chance(.3) else f'{g.ex(c, "Int", d-1)}.takeIf {{ it > {r.randint(0, 3)} }}'
        if t == '() -> Int': return g.lam(c, d)
        if t == 'C': return g.content(c, None, d)
        if t == 'CI': return g.content(c, 'Int', d)

    def lam(g, c, d, unit=False):
        i = {**c, 'comp': False, 'place': False, 'rets': [], 'loops': [], 'vars': [v for v in c['vars'] if v.limit != IN_PLACE]}
        ms = [v for v in i['vars'] if v.mut]
        if unit: return '{ ' + (f'{g.r.choice(ms).name} += {g.r.randint(1, 3)}' if ms else f'log.add("act {g.new("k")}")') + ' }'
        return '{ ' + g.ex(i, 'Int', max(d-1, 0)) + ' }'

    def content(g, c, arg, d, inline=False, name=None, place=False):
        """A composable lambda. In place it can leave the code around it."""
        i = dict(c); i['comp'] = True; i['vars'] = list(c['vars'])
        if not inline: i.update(place=False, rets=[], loops=[], vars=[v for v in i['vars'] if v.limit != IN_PLACE])
        elif not place: i.update(rets=[], loops=[], place=False, vars=[v for v in i['vars'] if v.limit != IN_PLACE])
        head = ''
        if arg: v = g.new('i'); i['vars'].append(Var(v, arg)); head = f' {v} ->'
        if name: i['rets'] = i['rets'] + [f'return@{name}']
        i['loops'] = []
        i['depth'] = c['depth'] + 1
        return '{' + head + ' ' + '; '.join(g.body(i, g.r.randint(1, 2))) + ' }'

    def comp(g, c, t, d):
        r = g.r; k = r.randint(0, 5); pure = {**c, 'comp': False, 'rets': [], 'loops': []}
        if t in ('C', 'CI'): return None
        if k <= 2:
            keys = ', '.join(g.ex(c if g.chance(.15) else pure, u, int(u != '() -> Int')) for u in [r.choice(['Int', 'String', 'S', 'U', 'Boolean', 'E', 'V', 'Int?', '() -> Int']) for _ in range(r.choice([0, 1, 1, 2, 3]))])
            inner = {**pure, 'place': False, 'vars': [v for v in c['vars'] if v.limit != IN_PLACE]}
            return f'remember{"(" + keys + ")" if keys else ""} {{ {g.ex(inner, t, 1)} }}'
        fs = [f for f in g.fns if f.result == t]
        if k <= 4 and fs: return g.call(r.choice(fs), c, d-1)
        if k == 4 and t in SHOWN and 'U' not in t and t not in ('M',): return f'keep({g.ex(c, t, d-1)})'
        if t == 'Int' and g.chance(.4): return r.choice([f'{g.face(c)}.num({g.ex(c, "Int", 1) if g.chance(.5) else ""})', f'{g.ex(c, "Int", 0)}.more', f'keep({g.ex(c, "Int", 1)})'])
        if t == 'String' and g.chance(.3): return f'named({g.ex(c, r.choice(["Int", "String", "S"]), 1)}){" { " + g.ex({**pure, "place": False, "vars": [v for v in c["vars"] if v.limit != IN_PLACE]}, "String", 1) + " }" if g.chance(.5) else ""}'
        if t == 'Int' and k == 5: return 'LocalN.current'
        if t == 'String' and k == 5: return 'LocalS.current'
        return None

    def face(g, c): return g.r.choice(['FB', f'FA({g.ex(c, "Int", 0)})', f'(FB as Face)', f'(FA({g.ex(c, "Int", 0)}) as Face)'])

    def more(g, c):
        """Statements with the forms that are rarer."""
        r = g.r; k = r.randint(0, 15); pure = {**c, 'comp': False, 'rets': [], 'loops': [], 'place': False, 'vars': [v for v in c['vars'] if v.limit != IN_PLACE]}
        block = lambda c, n=2: '; '.join(g.body({**c, 'depth': c['depth']+1}, r.randint(1, n)))
        apart = {**c, 'rets': [], 'loops': [], 'place': False, 'vars': [v for v in c['vars'] if v.limit != IN_PLACE]}
        t = r.choice(SHOWN); v = g.new('g')
        if k == 0: return [f'Gen({g.ex(c, t, 1)}) {{ {v} -> {block({**apart, "vars": apart["vars"] + [Var(v, t)], "rets": ["return@Gen"]})} }}']
        if k == 1: return [f'Inl({g.ex(c, t, 1)}{", " + g.ex(c, "Int", 1) if g.chance(.5) else ""}) {{ {v} -> {block({**c, "vars": c["vars"] + [Var(v, t)], "rets": c["rets"] + ["return@Inl"], "loops": []})} }}']
        if k == 2:
            t = r.choice(['Int?', 'Int', 'S']); return [f'Opt({g.ex(c, t, 1)}{", { " + block(apart, 1) + " }" if g.chance(.4) else ""}) {{ val {v} = this; {block({**apart, "vars": apart["vars"] + [Var(v, t.strip("?"))], "rets": ["return@Opt"]})} }}']
        if k == 3 or k == 4:
            if c['depth'] > 2 or c.get('inl'): return [g.line(c)]
            a = g.new('a'); n = g.new('L'); b = g.new('a'); budget = g.budget; g.budget = 3
            body = block({**apart, 'rets': ['return'], 'result': None, 'vars': apart['vars'] + [Var(a, 'Int'), Var(b, 'String')]}); g.budget = budget
            out = [f'@Composable fun {n}({a}: Int, {b}: String = "w${{{a}}}") {{ {body} }}']
            c['locals'] = c.get('locals', []) + [n]
            return out + [f'{n}({g.ex(c, "Int", 1)})']
        if k == 5 and c.get('locals'): return [f'{r.choice(c["locals"])}({g.ex(c, "Int", 1)}, {g.ex(c, "String", 1)})']
        if k == 6: return [f'val {v} = remember {{ movableContentOf {{ {block({**apart, "depth": 3}, 1)} }} }}', f'if ({g.ex(c, "Boolean", 1)}) {v}() else Box("{g.new("x")}") {{ {v}() }}']
        if k == 7: c['vars'].append(Var(v, 'Int')); return [f'val {v} by remember({g.ex(pure, "Int", 1)}) {{ derivedStateOf {{ {g.ex(pure, "Int", 1)} }} }}']
        if k == 8: return [f'LaunchedEffect({g.ex(c, t, 1)}) {{ log.add("go ${{{g.ex(pure, "Int", 1)}}}") }}']
        if k == 9 and c['rets']:
            out = r.choice(c['rets']); out += ' ' + g.ex(c, c['result'], 1) if out == 'return' and c['result'] else ''
            e = g.ex(c, 'Int?', 1); c['vars'].append(Var(v, 'Int')); return [f'val {v} = {e} ?: {out}']
        if k == 10: return [f'{g.face(c)}.Show({g.ex(c, "Int", 1)}{", " + g.ex(c, "String", 1) if g.chance(.5) else ""})']
        if k == 11: return [f'Sams({g.ex(c, "Int", 1)}) {{ {v} -> {block({**apart, "vars": apart["vars"] + [Var(v, "Int")]}, 1)} }}']
        if k == 12: return [f'Box("{g.new("x")}", ::Plain)']
        if k == 13:
            e = g.ex(pure, 'Int', 1); c['vars'].append(Var(v, 'Int')); return [f'var {v} = {e}', f'if ({g.ex(c, "Boolean", 1)}) {v} += 2']
        if k == 14: return [f'val {v} = object {{ @Composable fun Go(n: Int) {{ {block({**apart, "vars": apart["vars"] + [Var("n", "Int")]}, 1)} }} }}', f'{v}.Go({g.ex(c, "Int", 1)})']
        if k == 15:
            e = g.ex(pure, 'Int', 1); w = g.new('g'); c['vars'].append(Var(w, 'Int')); return [f'val {w} = try {{ {e} }} catch (e: Exception) {{ 0 }}']
        return [g.line(c)]

    def call(g, f, c, d):
        r = g.r; args = []; named = False; trail = ''
        ps = f.params
        for i, p in enumerate(ps):
            if p.default and g.chance(.45): named = True; continue
            inl = f.inline and p.kind != 'noinline'
            if p.type in ('C', 'CI'):
                vs = [v for v in g.vars(c, p.type)]
                # An inline function of the module can take a parameter of another one.
                if vs and g.chance(.35): a = r.choice(vs).name
                else: a = g.content(c, 'Int' if p.type == 'CI' else None, d, inline=inl, name=f.name, place=inl and p.kind != 'crossinline')
                if i == len(ps)-1 and a.startswith('{'): trail = ' ' + a; continue
            elif p.type == '() -> Int' and inl:
                j = {**c, 'rets': [], 'loops': [], 'place': c['place'] and p.kind != 'crossinline'}
                if p.kind == 'crossinline': j['vars'] = [v for v in c['vars'] if v.limit != IN_PLACE]
                j['comp'] = False
                a = '{ ' + g.ex(j, 'Int', 1) + ' }'
            else: a = g.ex(c, p.type, d)
            args.append(f'{p.name} = {a}' if named else a)
        if not named and len(args) > 1 and g.chance(.1) and not trail:
            args = [f'{p.name} = {a}' for p, a in zip(ps, args)]; r.shuffle(args)
        pre = '' if not f.receiver else (g.ex(c, f.receiver, 1) + '.')
        if f.member: pre = r.choice(['O(1).', 'O(m0).' if c['m0'] else 'O(2).'])
        return f'{pre}{f.name}({", ".join(args)}){trail}'
    # ---- statements ----

    def body(g, c, n):
        c['vars'] = list(c['vars']); out = []
        for _ in range(n):
            if g.budget <= 0: break
            out += g.st(c)
        return out or [f'Line("{g.new("e")}")']

    def line(g, c): return f'Line("{g.new("t")} ${{{g.ex(c, g.r.choice(SHOWN), 2)}}}")'

    def st(g, c):
        r = g.r; g.budget -= 1; k = r.randint(0, 99); deep = c['depth'] > 3
        sub = lambda n=2, **m: '{ ' + '; '.join(g.body({**c, 'depth': c['depth']+1, **m}, r.randint(1, n))) + ' }'
        if k < 22 or deep and k > 50: return [g.line(c)]
        if k < 32:
            s = f'if ({g.ex(c, "Boolean", 2)}) {sub()}'
            return [s + (f' else {sub()}' if g.chance(.5) else '')]
        if k < 36: return [f'when {{ {g.ex(c, "Boolean", 2)} -> {sub(1)}; {g.ex(c, "Boolean", 1)} -> {sub(1)}; else -> {sub(1)} }}']
        if k < 39: return [f'when ({g.ex(c, "E", 1)}) {{ E.A -> {sub(1)}; E.B -> {g.line(c)}; E.D -> {{ }} }}']
        if k < 45:
            i = g.new('i'); l = g.new('l'); lab = f'{l}@ ' if g.chance(.3) else ''
            loops = c['loops'] + ([f'@{l}'] if lab else []) + ['']
            what = r.choice([f'0 until ({g.ex(c, "Int", 1)} and 3)', g.ex(c, 'List<Int>', 1), '0..1'])
            b = '; '.join(g.body({**c, 'depth': c['depth']+1, 'vars': c['vars'] + [Var(i, 'Int')], 'loops': [x for x in loops if x != '' ] + ['']}, 2))
            if g.chance(.3): b = f'key({i}) {{ {"; ".join(g.body({**c, "depth": c["depth"]+1, "vars": c["vars"] + [Var(i, "Int")], "loops": []}, 2))} }}'
            return [f'{lab}for ({i} in {what}) {{ {b} }}']
        if k < 48:
            i = g.new('w'); return [f'var {i} = 0', f'while ({i} < ({g.ex(c, "Int", 1)} and 3) && {i} < 3) {{ {i}++; {"; ".join(g.body({**c, "depth": c["depth"]+1, "vars": c["vars"] + [Var(i, "Int")], "loops": [""]}, 2))} }}']
        if k < 51 and (c['rets'] or c['loops']):
            outs = [x + (' ' + g.ex(c, c['result'], 1) if x == 'return' and c['result'] else '') for x in c['rets']] + [f'{w}{l}' for l in c['loops'] for w in ('continue', 'break')]
            return [f'if ({g.ex(c, "Boolean", 2)}) {r.choice(outs)}']
        if k < 62:
            t = r.choices(T, W)[0]; v = g.new('v'); typed = f': {NAME.get(t, t)}'
            e = g.ex(c, t, 2); c['vars'].append(Var(v, t)); return [f'val {v}{typed} = {e}']
        if k < 66:
            v = g.new('s'); e = g.ex({**c, 'comp': False, 'rets': [], 'loops': []}, 'Int', 1); c['vars'].append(Var(v, 'Int', mut=True, state=True))
            return [f'var {v} by remember {{ mutableStateOf({e}) }}']
        if k < 70: return [f'Press("{g.new("b")}") {g.lam({**c, "vars": [v for v in c["vars"] if v.state or not v.mut]}, 1, unit=True)}' if g.chance(.8) else f'Press("{g.new("b")} {"$"}{{{g.ex(c, "Int", 1)}}}") {{ log.add("pressed") }}']
        if k < 76: return [f'Box("{g.new("x")}") {g.content(c, None, 1, name="Box")}']
        if k < 79:
            cs = [v for v in c['vars'] if v.type in ('C', 'CI') and (not v.limit or v.limit == CALLED or c['place'])]
            if cs: v = r.choice(cs); return [f'{v.name}({g.ex(c, "Int", 1) if v.type == "CI" else ""})']
        if k < 81:
            fn = r.choice(['twice', 'repeat', 'forEach', 'let', 'run', 'also']); i = g.new('i'); j = {**c, 'depth': c['depth']+1, 'vars': c['vars'] + [Var(i, 'Int')], 'loops': [], 'rets': c['rets'] + [f'return@{fn}'] * (fn in ('twice', 'repeat', 'forEach', 'also'))}
            b = '; '.join(g.body(j, 2))
            if fn in ('let', 'run') : b += '; Unit'
            if fn == 'run': b = b.replace(i, '3')
            return [{'twice': f'twice {{ {i} -> {b} }}', 'repeat': f'repeat({g.ex(c, "Int", 1)} and 3) {{ {i} -> {b} }}', 'forEach': f'{g.ex(c, "List<Int>", 1)}.forEach {{ {i} -> {b} }}', 'let': f'{g.ex(c, "Int?", 1)}?.let {{ {i} -> {b} }}', 'run': f'run {{ {b} }}', 'also': f'{g.ex(c, "Int", 1)}.also {{ {i} -> {b} }}'}[fn]]
        if k < 82: return g.more(c)
        if k < 84: return [f'key({g.ex(c, r.choice(["Int", "String", "S", "E"]), 1)}) {sub(2, loops=[])}']
        if k < 86: return [f'CompositionLocalProvider({r.choice(["LocalN provides " + g.ex(c, "Int", 1), "LocalS provides " + g.ex(c, "String", 1)])}) {g.content(c, None, 1, name="CompositionLocalProvider")}']
        if k < 88:
            pure = {**c, 'comp': False, 'rets': [], 'loops': [], 'place': False, 'vars': [v for v in c['vars'] if v.limit != IN_PLACE]}
            if g.chance(.5): return [f'DisposableEffect({g.ex(c, "Int", 1)}) {{ log.add("on ${{{g.ex(pure, "Int", 1)}}}"); onDispose {{ log.add("off ${{{g.ex(pure, "Int", 1)}}}") }} }}']
            return [f'SideEffect {{ log.add("side ${{{g.ex(pure, "String", 1)}}}") }}']
        if g.chance(.55): return g.more(c)
        fs = g.fns
        if fs:
            f = r.choice(fs); s = g.call(f, c, 1)
            if s[0] in '({"!' or s.startswith('when') or s.startswith('if'): s = f'val {g.new("q")} = {s}'
            return [s]
        return [g.line(c)]
    # ---- declarations ----

    def fn(g, i):
        r = g.r; f = Fn(); f.name = f'F{i}'; f.inline = g.chance(.25); f.params = []; f.receiver = None; f.member = False
        f.result = r.choice(['Int', 'String', 'Boolean', 'S', 'Int?', 'V']) if g.chance(.25) else None
        if f.result: f.name = f'f{i}'
        if g.chance(.15): f.receiver = r.choice(['Int', 'String', 'S', 'V'])
        elif not f.inline and g.chance(.15): f.member = True
        n = r.choice([0, 1, 1, 2, 2, 3, 4, 5, r.randint(9, 23) if g.chance(.5) else 3])
        vars = [Var('this', f.receiver)] if f.receiver else []
        if f.member: vars.append(Var('o', 'Int'))
        c = dict(comp=True, vars=vars, rets=['return'], loops=[], place=True, depth=0, result=f.result, m0=False, inl=f.inline)
        sig = []
        for j in range(n):
            p = Var(f'p{j}', r.choices(T, W)[0]); p.kind = ''; p.default = None
            if f.inline and p.type in ('C', 'CI', '() -> Int'):
                p.kind = r.choice(['', '', 'crossinline', 'noinline']); p.limit = {'': IN_PLACE, 'crossinline': CALLED, 'noinline': ANYTHING}[p.kind]
            if g.chance(.35):
                g.budget = 2
                dc = {**c, 'rets': [], 'loops': [], 'vars': [v for v in c['vars'] if v.limit == 0]}
                p.default = g.ex(dc, p.type, int(not p.limit))
                if p.limit and p.default[0] != '{': p.default = None
            f.params.append(p); c['vars'].append(p)
            sig.append(f'{p.kind + " " if p.kind else ""}{p.name}: {NAME.get(p.type, p.type)}' + (f' = {p.default}' if p.default else ''))
        g.budget = r.randint(2, 7)
        if f.receiver: c['vars'] = [Var('self', f.receiver) if v.name == 'this' else v for v in c['vars']]
        b = [f'log.add("{f.name}")'] + (['val self = this'] if f.receiver else []) + g.body(c, g.budget)
        if f.result: b.append('return ' + g.ex(c, f.result, 2))
        ann = '@Composable ' + ('@NonRestartableComposable ' if not f.result and g.chance(.08) else '@NonSkippableComposable ' if not f.result and not f.inline and g.chance(.05) else '')
        text = f'{ann}{"inline " if f.inline else ""}fun {f.receiver + "." if f.receiver else ""}{f.name}({", ".join(sig)}){": " + f.result if f.result else ""} {{\n    ' + '\n    '.join(b) + '\n}'
        g.fns.append(f); return f, text

    def text(g):
        out = []; mem = []
        for i in range(g.r.randint(2, 6)):
            f, t = g.fn(i); (mem if f.member else out).append(t)
        out.append('class O(val o: Int) {\n' + '\n'.join(mem) + '\n}') if mem else None
        g.budget = g.r.randint(4, 10)
        c = dict(comp=True, vars=[Var('m0', 'Int'), Var('m1', 'String'), Var('m2', 'Boolean')], rets=['return'], loops=[], place=True, depth=0, result=None, m0=True)
        b = g.body(c, g.budget)
        for f in g.fns: g.budget = 2; b.append(g.fix(g.call(f, c, 1)))
        out.append('@Composable fun Main(model: Model) {\n    val m0 = model.count(); val m1 = model.name(); val m2 = model.flag.value\n    ' + '\n    '.join(b) + '\n}')
        if g.seed % 3: return HEAD + '\n'.join(out) + '\nfun box() = recompose { Main(it) }\n'
        return '// MODULE: library\n// FILE: library.kt\n' + HEAD + '\n'.join(out[:-1]) + '\n// MODULE: main(library)\n// FILE: main.kt\nimport tree.*\nimport androidx.compose.runtime.*\n' + out[-1] + '\nfun box() = recompose { Main(it) }\n'

    def fix(g, s): return f'val {g.new("q")} = {s}' if s[0] in '({"!' or s.startswith('when') or s.startswith('if') or s.startswith('remember') else s


first, count = int(sys.argv[1]), int(sys.argv[2])
sys.stdout.write(''.join(f'// CASE: r{s}\n' + Program(s).text() for s in range(first, first + count)))
