package org.jetbrains.kotlin.direct

// Kinds of syntax nodes, as compile-time constants so that a dispatch on a kind is a table switch.
// The names are those the Kotlin parser gives its element types.
internal const val BLOCK = 1
internal const val CLASS = 2
internal const val FUNCTION = 3
internal const val PROPERTY = 4
internal const val OBJECT_DECLARATION = 5
internal const val TYPEALIAS = 6
internal const val ENUM_ENTRY = 7
internal const val CLASS_INITIALIZER = 8
internal const val SECONDARY_CONSTRUCTOR = 9
internal const val PRIMARY_CONSTRUCTOR = 10
internal const val PACKAGE_DIRECTIVE = 11
internal const val IMPORT_LIST = 12
internal const val IMPORT_DIRECTIVE = 13
internal const val IMPORT_ALIAS = 14
internal const val FILE_ANNOTATION_LIST = 15
internal const val MODIFIER_LIST = 16
internal const val ANNOTATION = 17
internal const val ANNOTATION_ENTRY = 18
internal const val ANNOTATION_TARGET = 19
internal const val CONSTRUCTOR_CALLEE = 20
internal const val TYPE_PARAMETER_LIST = 21
internal const val TYPE_PARAMETER = 22
internal const val TYPE_CONSTRAINT_LIST = 23
internal const val TYPE_CONSTRAINT = 24
internal const val TYPE_REFERENCE = 25
internal const val USER_TYPE = 26
internal const val NULLABLE_TYPE = 27
internal const val FUNCTION_TYPE = 28
internal const val FUNCTION_TYPE_RECEIVER = 29
internal const val INTERSECTION_TYPE = 30
internal const val DYNAMIC_TYPE = 31
internal const val TYPE_ARGUMENT_LIST = 32
internal const val TYPE_PROJECTION = 33
internal const val VALUE_PARAMETER_LIST = 34
internal const val VALUE_PARAMETER = 35
internal const val CONTEXT_PARAMETER_LIST = 36
internal const val CONTEXT_RECEIVER_LIST = 37
internal const val SUPER_TYPE_LIST = 38
internal const val SUPER_TYPE_CALL_ENTRY = 39
internal const val SUPER_TYPE_ENTRY = 40
internal const val DELEGATED_SUPER_TYPE_ENTRY = 41
internal const val CLASS_BODY = 42
internal const val INITIALIZER_LIST = 43
internal const val CONSTRUCTOR_DELEGATION_CALL = 44
internal const val CONSTRUCTOR_DELEGATION_REFERENCE = 45
internal const val PROPERTY_ACCESSOR = 46
internal const val PROPERTY_DELEGATE = 47
internal const val BACKING_FIELD = 48
internal const val COMPANION_BLOCK = 49
internal const val REFERENCE_EXPRESSION = 50
internal const val CALL_EXPRESSION = 51
internal const val VALUE_ARGUMENT_LIST = 52
internal const val VALUE_ARGUMENT = 53
internal const val VALUE_ARGUMENT_NAME = 54
internal const val LAMBDA_ARGUMENT = 55
internal const val LAMBDA_EXPRESSION = 56
internal const val FUNCTION_LITERAL = 57
internal const val ANNOTATED_EXPRESSION = 58
internal const val LABELED_EXPRESSION = 59
internal const val LABEL_QUALIFIER = 60
internal const val LABEL = 61
internal const val BINARY_EXPRESSION = 62
internal const val PREFIX_EXPRESSION = 63
internal const val POSTFIX_EXPRESSION = 64
internal const val BINARY_WITH_TYPE = 65
internal const val IS_EXPRESSION = 66
internal const val OPERATION_REFERENCE = 67
internal const val PARENTHESIZED = 68
internal const val ARRAY_ACCESS_EXPRESSION = 69
internal const val INDICES = 70
internal const val DOT_QUALIFIED_EXPRESSION = 71
internal const val SAFE_ACCESS_EXPRESSION = 72
internal const val INTEGER_CONSTANT = 73
internal const val FLOAT_CONSTANT = 74
internal const val BOOLEAN_CONSTANT = 75
internal const val CHARACTER_CONSTANT = 76
internal const val NULL = 77
internal const val STRING_TEMPLATE = 78
internal const val LITERAL_STRING_TEMPLATE_ENTRY = 79
internal const val ESCAPE_STRING_TEMPLATE_ENTRY = 80
internal const val SHORT_STRING_TEMPLATE_ENTRY = 81
internal const val LONG_STRING_TEMPLATE_ENTRY = 82
internal const val STRING_INTERPOLATION_PREFIX = 83
internal const val COLLECTION_LITERAL_EXPRESSION = 84
internal const val THIS_EXPRESSION = 85
internal const val SUPER_EXPRESSION = 86
internal const val OBJECT_LITERAL = 87
internal const val CALLABLE_REFERENCE_EXPRESSION = 88
internal const val CLASS_LITERAL_EXPRESSION = 89
internal const val DESTRUCTURING_DECLARATION = 90
internal const val DESTRUCTURING_DECLARATION_ENTRY = 91
internal const val IF = 92
internal const val CONDITION = 93
internal const val THEN = 94
internal const val ELSE = 95
internal const val WHEN = 96
internal const val WHEN_ENTRY = 97
internal const val WHEN_ENTRY_GUARD = 98
internal const val WHEN_CONDITION_WITH_EXPRESSION = 99
internal const val WHEN_CONDITION_IS_PATTERN = 100
internal const val WHEN_CONDITION_IN_RANGE = 101
internal const val FOR = 102
internal const val LOOP_RANGE = 103
internal const val BODY = 104
internal const val WHILE = 105
internal const val DO_WHILE = 106
internal const val TRY = 107
internal const val CATCH = 108
internal const val FINALLY = 109
internal const val RETURN = 110
internal const val THROW = 111
internal const val BREAK = 112
internal const val CONTINUE = 113
internal const val IDENTIFIER = 114
internal const val EQ = 115
internal const val COLON = 116
internal const val ARROW = 117
internal const val MUL = 118
internal const val QUEST = 119
internal const val AT = 120
internal const val PLUS = 121
internal const val MINUS = 122
internal const val DIV = 123
internal const val PERC = 124
internal const val PLUSPLUS = 125
internal const val MINUSMINUS = 126
internal const val EXCL = 127
internal const val EXCLEXCL = 128
internal const val EQEQ = 129
internal const val EXCLEQ = 130
internal const val EQEQEQ = 131
internal const val EXCLEQEQEQ = 132
internal const val GT = 133
internal const val LT = 134
internal const val LTEQ = 135
internal const val GTEQ = 136
internal const val ANDAND = 137
internal const val OROR = 138
internal const val ELVIS = 139
internal const val RANGE = 140
internal const val RANGE_UNTIL = 141
internal const val PLUSEQ = 142
internal const val MINUSEQ = 143
internal const val MULTEQ = 144
internal const val DIVEQ = 145
internal const val PERCEQ = 146
internal const val NOT_IN = 147
internal const val NOT_IS = 148
internal const val AS_SAFE = 149
internal const val COLONCOLON = 150
internal const val INTERPOLATION_PREFIX = 151
internal const val KW_VAL = 152
internal const val KW_VAR = 153
internal const val KW_FUN = 154
internal const val KW_CLASS = 155
internal const val KW_INTERFACE = 156
internal const val KW_OBJECT = 157
internal const val KW_TYPEALIAS = 158
internal const val KW_CONSTRUCTOR = 159
internal const val KW_INIT = 160
internal const val KW_BY = 161
internal const val KW_GET = 162
internal const val KW_SET = 163
internal const val KW_THIS = 164
internal const val KW_SUPER = 165
internal const val KW_IF = 166
internal const val KW_ELSE = 167
internal const val KW_AS = 168
internal const val KW_IS = 169
internal const val KW_IN = 170
internal const val KW_WHERE = 171
internal const val KW_OUT = 172
internal const val KW_FIELD = 173
internal const val KW_FILE = 174
internal const val KW_IMPORT = 175
internal const val KW_PACKAGE = 176
internal const val KW_COMPANION = 177
internal const val KW_PUBLIC = 178
internal const val KW_PRIVATE = 179
internal const val KW_PROTECTED = 180
internal const val KW_INTERNAL = 181
internal const val KW_ABSTRACT = 182
internal const val KW_OPEN = 183
internal const val KW_FINAL = 184
internal const val KW_SEALED = 185
internal const val KW_INNER = 186
internal const val KW_DATA = 187
internal const val KW_VALUE = 188
internal const val KW_INLINE = 189
internal const val KW_NOINLINE = 190
internal const val KW_CROSSINLINE = 191
internal const val KW_REIFIED = 192
internal const val KW_VARARG = 193
internal const val KW_OVERRIDE = 194
internal const val KW_OPERATOR = 195
internal const val KW_INFIX = 196
internal const val KW_TAILREC = 197
internal const val KW_EXTERNAL = 198
internal const val KW_SUSPEND = 199
internal const val KW_CONST = 200
internal const val KW_LATEINIT = 201
internal const val KW_ENUM = 202
internal const val KW_ANNOTATION = 203
internal const val KW_EXPECT = 204
internal const val KW_ACTUAL = 205
internal const val KW_CONTEXT = 206
internal const val KW_ALL = 207
internal const val KW_PROPERTY = 208
internal const val KW_RECEIVER = 209
internal const val KW_PARAM = 210
internal const val KW_SETPARAM = 211
internal const val KW_DELEGATE = 212
internal const val CONTEXT_RECEIVER = 213

internal val kindNames: Array<String> = arrayOf(
    "", "BLOCK", "CLASS", "FUNCTION", "PROPERTY", "OBJECT_DECLARATION", "TYPEALIAS", "ENUM_ENTRY",
    "CLASS_INITIALIZER", "SECONDARY_CONSTRUCTOR", "PRIMARY_CONSTRUCTOR", "PACKAGE_DIRECTIVE", "IMPORT_LIST",
    "IMPORT_DIRECTIVE", "IMPORT_ALIAS", "FILE_ANNOTATION_LIST", "MODIFIER_LIST", "ANNOTATION", "ANNOTATION_ENTRY",
    "ANNOTATION_TARGET", "CONSTRUCTOR_CALLEE", "TYPE_PARAMETER_LIST", "TYPE_PARAMETER", "TYPE_CONSTRAINT_LIST",
    "TYPE_CONSTRAINT", "TYPE_REFERENCE", "USER_TYPE", "NULLABLE_TYPE", "FUNCTION_TYPE", "FUNCTION_TYPE_RECEIVER",
    "INTERSECTION_TYPE", "DYNAMIC_TYPE", "TYPE_ARGUMENT_LIST", "TYPE_PROJECTION", "VALUE_PARAMETER_LIST",
    "VALUE_PARAMETER", "CONTEXT_PARAMETER_LIST", "CONTEXT_RECEIVER_LIST", "SUPER_TYPE_LIST", "SUPER_TYPE_CALL_ENTRY",
    "SUPER_TYPE_ENTRY", "DELEGATED_SUPER_TYPE_ENTRY", "CLASS_BODY", "INITIALIZER_LIST",
    "CONSTRUCTOR_DELEGATION_CALL", "CONSTRUCTOR_DELEGATION_REFERENCE", "PROPERTY_ACCESSOR", "PROPERTY_DELEGATE",
    "BACKING_FIELD", "COMPANION_BLOCK", "REFERENCE_EXPRESSION", "CALL_EXPRESSION", "VALUE_ARGUMENT_LIST",
    "VALUE_ARGUMENT", "VALUE_ARGUMENT_NAME", "LAMBDA_ARGUMENT", "LAMBDA_EXPRESSION", "FUNCTION_LITERAL",
    "ANNOTATED_EXPRESSION", "LABELED_EXPRESSION", "LABEL_QUALIFIER", "LABEL", "BINARY_EXPRESSION",
    "PREFIX_EXPRESSION", "POSTFIX_EXPRESSION", "BINARY_WITH_TYPE", "IS_EXPRESSION", "OPERATION_REFERENCE",
    "PARENTHESIZED", "ARRAY_ACCESS_EXPRESSION", "INDICES", "DOT_QUALIFIED_EXPRESSION", "SAFE_ACCESS_EXPRESSION",
    "INTEGER_CONSTANT", "FLOAT_CONSTANT", "BOOLEAN_CONSTANT", "CHARACTER_CONSTANT", "NULL", "STRING_TEMPLATE",
    "LITERAL_STRING_TEMPLATE_ENTRY", "ESCAPE_STRING_TEMPLATE_ENTRY", "SHORT_STRING_TEMPLATE_ENTRY",
    "LONG_STRING_TEMPLATE_ENTRY", "STRING_INTERPOLATION_PREFIX", "COLLECTION_LITERAL_EXPRESSION", "THIS_EXPRESSION",
    "SUPER_EXPRESSION", "OBJECT_LITERAL", "CALLABLE_REFERENCE_EXPRESSION", "CLASS_LITERAL_EXPRESSION",
    "DESTRUCTURING_DECLARATION", "DESTRUCTURING_DECLARATION_ENTRY", "IF", "CONDITION", "THEN", "ELSE", "WHEN",
    "WHEN_ENTRY", "WHEN_ENTRY_GUARD", "WHEN_CONDITION_WITH_EXPRESSION", "WHEN_CONDITION_IS_PATTERN",
    "WHEN_CONDITION_IN_RANGE", "FOR", "LOOP_RANGE", "BODY", "WHILE", "DO_WHILE", "TRY", "CATCH", "FINALLY", "RETURN",
    "THROW", "BREAK", "CONTINUE", "IDENTIFIER", "EQ", "COLON", "ARROW", "MUL", "QUEST", "AT", "PLUS", "MINUS", "DIV",
    "PERC", "PLUSPLUS", "MINUSMINUS", "EXCL", "EXCLEXCL", "EQEQ", "EXCLEQ", "EQEQEQ", "EXCLEQEQEQ", "GT", "LT",
    "LTEQ", "GTEQ", "ANDAND", "OROR", "ELVIS", "RANGE", "RANGE_UNTIL", "PLUSEQ", "MINUSEQ", "MULTEQ", "DIVEQ",
    "PERCEQ", "NOT_IN", "NOT_IS", "AS_SAFE", "COLONCOLON", "INTERPOLATION_PREFIX", "val", "var", "fun", "class",
    "interface", "object", "typealias", "constructor", "init", "by", "get", "set", "this", "super", "if", "else",
    "as", "is", "in", "where", "out", "field", "file", "import", "package", "companion", "public", "private",
    "protected", "internal", "abstract", "open", "final", "sealed", "inner", "data", "value", "inline", "noinline",
    "crossinline", "reified", "vararg", "override", "operator", "infix", "tailrec", "external", "suspend", "const",
    "lateinit", "enum", "annotation", "expect", "actual", "context", "all", "property", "receiver", "param", "setparam", "delegate",
    "CONTEXT_RECEIVER",
)
