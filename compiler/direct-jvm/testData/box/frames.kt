// WITH_STDLIB
// Code whose types differ where branches meet, which the class file has to describe.
open class A { open fun name() = "A" }
class B : A() { override fun name() = "B" }
class C : A() { override fun name() = "C" }
class Pair3(val a: Int, val b: Long, val c: Any?)

fun wide(n: Int): Long {
    var v0 = n + 0
    var v1 = n + 1L
    var v2 = n + 2
    var v3 = n + 3L
    var v4 = n + 4
    var v5 = n + 5L
    var v6 = n + 6
    var v7 = n + 7L
    var v8 = n + 8
    var v9 = n + 9L
    var v10 = n + 10
    var v11 = n + 11L
    var v12 = n + 12
    var v13 = n + 13L
    var v14 = n + 14
    var v15 = n + 15L
    var v16 = n + 16
    var v17 = n + 17L
    var v18 = n + 18
    var v19 = n + 19L
    var v20 = n + 20
    var v21 = n + 21L
    var v22 = n + 22
    var v23 = n + 23L
    var v24 = n + 24
    var v25 = n + 25L
    var v26 = n + 26
    var v27 = n + 27L
    var v28 = n + 28
    var v29 = n + 29L
    var v30 = n + 30
    var v31 = n + 31L
    var v32 = n + 32
    var v33 = n + 33L
    var v34 = n + 34
    var v35 = n + 35L
    var v36 = n + 36
    var v37 = n + 37L
    var v38 = n + 38
    var v39 = n + 39L
    var v40 = n + 40
    var v41 = n + 41L
    var v42 = n + 42
    var v43 = n + 43L
    var v44 = n + 44
    var v45 = n + 45L
    var v46 = n + 46
    var v47 = n + 47L
    var v48 = n + 48
    var v49 = n + 49L
    var v50 = n + 50
    var v51 = n + 51L
    var v52 = n + 52
    var v53 = n + 53L
    var v54 = n + 54
    var v55 = n + 55L
    var v56 = n + 56
    var v57 = n + 57L
    var v58 = n + 58
    var v59 = n + 59L
    var v60 = n + 60
    var v61 = n + 61L
    var v62 = n + 62
    var v63 = n + 63L
    var v64 = n + 64
    var v65 = n + 65L
    var v66 = n + 66
    var v67 = n + 67L
    var v68 = n + 68
    var v69 = n + 69L
    var v70 = n + 70
    var v71 = n + 71L
    var v72 = n + 72
    var v73 = n + 73L
    var v74 = n + 74
    var v75 = n + 75L
    var v76 = n + 76
    var v77 = n + 77L
    var v78 = n + 78
    var v79 = n + 79L
    var v80 = n + 80
    var v81 = n + 81L
    var v82 = n + 82
    var v83 = n + 83L
    var v84 = n + 84
    var v85 = n + 85L
    var v86 = n + 86
    var v87 = n + 87L
    var v88 = n + 88
    var v89 = n + 89L
    var v90 = n + 90
    var v91 = n + 91L
    var v92 = n + 92
    var v93 = n + 93L
    var v94 = n + 94
    var v95 = n + 95L
    var v96 = n + 96
    var v97 = n + 97L
    var v98 = n + 98
    var v99 = n + 99L
    var v100 = n + 100
    var v101 = n + 101L
    var v102 = n + 102
    var v103 = n + 103L
    var v104 = n + 104
    var v105 = n + 105L
    var v106 = n + 106
    var v107 = n + 107L
    var v108 = n + 108
    var v109 = n + 109L
    var v110 = n + 110
    var v111 = n + 111L
    var v112 = n + 112
    var v113 = n + 113L
    var v114 = n + 114
    var v115 = n + 115L
    var v116 = n + 116
    var v117 = n + 117L
    var v118 = n + 118
    var v119 = n + 119L
    var v120 = n + 120
    var v121 = n + 121L
    var v122 = n + 122
    var v123 = n + 123L
    var v124 = n + 124
    var v125 = n + 125L
    var v126 = n + 126
    var v127 = n + 127L
    var v128 = n + 128
    var v129 = n + 129L
    var v130 = n + 130
    var v131 = n + 131L
    var v132 = n + 132
    var v133 = n + 133L
    var v134 = n + 134
    var v135 = n + 135L
    var v136 = n + 136
    var v137 = n + 137L
    var v138 = n + 138
    var v139 = n + 139L
    var v140 = n + 140
    var v141 = n + 141L
    var v142 = n + 142
    var v143 = n + 143L
    var v144 = n + 144
    var v145 = n + 145L
    var v146 = n + 146
    var v147 = n + 147L
    var v148 = n + 148
    var v149 = n + 149L
    var v150 = n + 150
    var v151 = n + 151L
    var v152 = n + 152
    var v153 = n + 153L
    var v154 = n + 154
    var v155 = n + 155L
    var v156 = n + 156
    var v157 = n + 157L
    var v158 = n + 158
    var v159 = n + 159L
    var v160 = n + 160
    var v161 = n + 161L
    var v162 = n + 162
    var v163 = n + 163L
    var v164 = n + 164
    var v165 = n + 165L
    var v166 = n + 166
    var v167 = n + 167L
    var v168 = n + 168
    var v169 = n + 169L
    var v170 = n + 170
    var v171 = n + 171L
    var v172 = n + 172
    var v173 = n + 173L
    var v174 = n + 174
    var v175 = n + 175L
    var v176 = n + 176
    var v177 = n + 177L
    var v178 = n + 178
    var v179 = n + 179L
    var v180 = n + 180
    var v181 = n + 181L
    var v182 = n + 182
    var v183 = n + 183L
    var v184 = n + 184
    var v185 = n + 185L
    var v186 = n + 186
    var v187 = n + 187L
    var v188 = n + 188
    var v189 = n + 189L
    var v190 = n + 190
    var v191 = n + 191L
    var v192 = n + 192
    var v193 = n + 193L
    var v194 = n + 194
    var v195 = n + 195L
    var v196 = n + 196
    var v197 = n + 197L
    var v198 = n + 198
    var v199 = n + 199L
    for (i in 0..1) { v198 += i; v199 += i.toLong() }
    return v0 + v1 + v2 + v3 + v4 + v5 + v6 + v7 + v8 + v9 + v10 + v11 + v12 + v13 + v14 + v15 + v16 + v17 + v18 + v19 + v20 + v21 + v22 + v23 + v24 + v25 + v26 + v27 + v28 + v29 + v30 + v31 + v32 + v33 + v34 + v35 + v36 + v37 + v38 + v39 + v40 + v41 + v42 + v43 + v44 + v45 + v46 + v47 + v48 + v49 + v50 + v51 + v52 + v53 + v54 + v55 + v56 + v57 + v58 + v59 + v60 + v61 + v62 + v63 + v64 + v65 + v66 + v67 + v68 + v69 + v70 + v71 + v72 + v73 + v74 + v75 + v76 + v77 + v78 + v79 + v80 + v81 + v82 + v83 + v84 + v85 + v86 + v87 + v88 + v89 + v90 + v91 + v92 + v93 + v94 + v95 + v96 + v97 + v98 + v99 + v100 + v101 + v102 + v103 + v104 + v105 + v106 + v107 + v108 + v109 + v110 + v111 + v112 + v113 + v114 + v115 + v116 + v117 + v118 + v119 + v120 + v121 + v122 + v123 + v124 + v125 + v126 + v127 + v128 + v129 + v130 + v131 + v132 + v133 + v134 + v135 + v136 + v137 + v138 + v139 + v140 + v141 + v142 + v143 + v144 + v145 + v146 + v147 + v148 + v149 + v150 + v151 + v152 + v153 + v154 + v155 + v156 + v157 + v158 + v159 + v160 + v161 + v162 + v163 + v164 + v165 + v166 + v167 + v168 + v169 + v170 + v171 + v172 + v173 + v174 + v175 + v176 + v177 + v178 + v179 + v180 + v181 + v182 + v183 + v184 + v185 + v186 + v187 + v188 + v189 + v190 + v191 + v192 + v193 + v194 + v195 + v196 + v197 + v198 + v199
}

fun changing(n: Int): String {
    var x: Any? = null
    var a: A = B()
    for (i in 0 until n) {
        x = when (i) { 0 -> 1; 1 -> "s"; 2 -> intArrayOf(i); 3 -> arrayOf("t"); else -> 2.5 }
        a = if (i % 2 == 0) C() else B()
    }
    return (if (x is IntArray) "ints" else if (x is Array<*>) "array" else x.toString()) + a.name()
}

// The instance is on the stack without its constructor while the branches run.
fun early(b: Boolean, s: String?): Pair3 = Pair3(if (b) 1 else 2, if (s == null) 3L else s.length.toLong(), try { s!!.length } catch (e: NullPointerException) { if (b) "none" else null })

fun handled(n: Int): String {
    var s: String? = null
    var d = 0.5
    var l = 1L
    try {
        for (i in 0..n) { s = "at$i"; d += i; if (i == 2) error("two"); l = l shl 1 }
        s = "end"
    } catch (e: IllegalStateException) {
        return "$s $d $l ${e.message}"
    } finally {
        l++
        if (n > 5) return "many $l"
    }
    return "$s $d $l"
}

fun arrays(k: Int): String {
    val a = if (k == 0) arrayOf(arrayOf("x")) else if (k == 1) arrayOf(intArrayOf(7)) else arrayOf(B())
    val b = if (k == 0) arrayOf(B()) else arrayOf(C())
    val x = a[0]
    return (if (x is Array<*>) x[0].toString() else if (x is IntArray) x[0].toString() else (x as A).name()) + b[0].name()
}

fun once(): Int { while (true) { return 5 } }
fun never(): Int { do { if (once() == 5) return 6 } while (false); throw IllegalStateException() }

fun switches(n: Int, s: String): Long = when (n) { 1 -> 10L; 2 -> 20L; 3 -> 30L; 4 -> 40L; -1000 -> 5L; else -> when (s) { "Aa" -> 1L; "BB" -> 2L; else -> 3L } }

fun check(what: String, expected: Any?, actual: Any?) { if (expected != actual) throw AssertionError("$what: $actual instead of $expected") }

fun box(): String {
    check("wide", 20102L + 200 * 7 - 200, wide(7))
    check("changing", listOf("nullB", "1C", "sB", "intsC", "arrayB", "2.5C"), (0..5).map(::changing))
    check("early", "1 3 none", early(true, null).let { "${it.a} ${it.b} ${it.c}" })
    check("early", "2 2 2", early(false, "ab").let { "${it.a} ${it.b} ${it.c}" })
    check("handled", listOf("end 1.5 5", "at2 3.5 4 two", "many 5"), listOf(1, 4, 6).map(::handled))
    check("arrays", listOf("xB", "7C", "BC"), (0..2).map(::arrays))
    check("never", 6, never())
    check("switches", listOf(10L, 40L, 5L, 1L, 2L, 3L), listOf(1 to "", 4 to "", -1000 to "", 9 to "Aa", 9 to "BB", 9 to "").map { (n, s) -> switches(n, s) })
    return "OK"
}
