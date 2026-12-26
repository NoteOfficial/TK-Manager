package com.example.core

/**
 * Enhanced pure-Kotlin structural Smali -> Java decompiler.
 * - Tracks referenced types and emits clean import lines.
 * - Folds `invoke-*` directly into subsequent `move-result*` assignments.
 * - Translates arithmetic, bitwise, shift, conversion, array, cast, instance-of,
 *   const-class, comparison, field access, branches, try/catch directives, and switches.
 * - Clearly labeled as a structural decompilation from Smali bytecode.
 */
object SmaliToJavaDecompiler {

    @JvmStatic
    fun decompile(smali: String): String {
        if (smali.isBlank()) return "// Empty Smali input."
        val lines = smali.lines()
        val imports = linkedSetOf<String>()
        val headerOut = StringBuilder(smali.length + 512)
        var className = "UnknownClass"
        var pkgName = ""
        var superName = "Object"
        var classMods = "public class"
        val interfaces = mutableListOf<String>()
        val fields = mutableListOf<String>()
        val methods = mutableListOf<MethodBlock>()

        var currentMethod: MethodBlock? = null
        var pendingInvokeExpr: String? = null

        fun registerImport(fq: String) {
            val base = fq.removeSuffix("[]")
            if (base.contains('.') && !base.startsWith("java.lang.") &&
                base !in setOf("boolean", "byte", "short", "char", "int", "long", "float", "double", "void")
            ) {
                if (pkgName.isEmpty() || base.substringBeforeLast('.') != pkgName) {
                    imports.add(base)
                }
            }
        }

        fun flushPendingInvoke() {
            val expr = pendingInvokeExpr ?: return
            currentMethod?.statements?.add("$expr;")
            pendingInvokeExpr = null
        }

        for (raw in lines) {
            val line = raw.trim()
            if (line.isEmpty() || line.startsWith("#")) continue

            when {
                line.startsWith(".class ") -> {
                    val tokens = line.removePrefix(".class ").split(Regex("\\s+"))
                    val desc = tokens.lastOrNull() ?: continue
                    val mods = tokens.dropLast(1).filter { !it.startsWith("L") }
                    val isInterface = "interface" in mods
                    val isEnum = "enum" in mods
                    val isAbstract = "abstract" in mods && !isInterface
                    val access = mods.filter { it in setOf("public", "private", "protected", "static", "final") }
                        .joinToString(" ")
                    classMods = buildString {
                        if (access.isNotEmpty()) append(access).append(' ')
                        if (isAbstract) append("abstract ")
                        append(when {
                            isInterface -> "interface"
                            isEnum -> "enum"
                            else -> "class"
                        })
                    }
                    val fq = descriptorToJava(desc)
                    val dot = fq.lastIndexOf('.')
                    if (dot > 0) {
                        pkgName = fq.substring(0, dot)
                        className = fq.substring(dot + 1)
                    } else {
                        className = fq
                    }
                }
                line.startsWith(".super ") -> {
                    superName = descriptorToJava(line.removePrefix(".super ").trim())
                    registerImport(superName)
                }
                line.startsWith(".implements ") -> {
                    val iface = descriptorToJava(line.removePrefix(".implements ").trim())
                    registerImport(iface)
                    interfaces.add(iface)
                }
                line.startsWith(".field ") && currentMethod == null -> {
                    fields.add(parseField(line.removePrefix(".field ").trim(), ::registerImport))
                }
                line.startsWith(".method ") -> {
                    pendingInvokeExpr = null
                    currentMethod = MethodBlock(
                        parseMethodSignature(line.removePrefix(".method ").trim(), className, ::registerImport)
                    )
                }
                line == ".end method" -> {
                    flushPendingInvoke()
                    currentMethod?.let { methods.add(it) }
                    currentMethod = null
                }
                currentMethod != null -> {
                    when {
                        line.startsWith("invoke-") -> {
                            flushPendingInvoke()
                            pendingInvokeExpr = parseInvokeExpr(line, ::registerImport)
                        }
                        line.startsWith("move-result") -> {
                            val reg = line.substringAfter(' ').trim()
                            val expr = pendingInvokeExpr
                            if (expr != null) {
                                currentMethod.statements.add("$reg = $expr;")
                                pendingInvokeExpr = null
                            } else {
                                currentMethod.statements.add("$reg = /* result */;")
                            }
                        }
                        else -> {
                            flushPendingInvoke()
                            val stmt = translateOpcode(line, ::registerImport)
                            if (stmt.isNotEmpty()) currentMethod.statements.add(stmt)
                        }
                    }
                }
            }
        }

        headerOut.append("// Decompiled from Smali bytecode (Enhanced Structural Decompiler)\n\n")
        if (pkgName.isNotEmpty()) {
            headerOut.append("package ").append(pkgName).append(";\n\n")
        }
        if (imports.isNotEmpty()) {
            imports.sorted().forEach { headerOut.append("import ").append(it).append(";\n") }
            headerOut.append("\n")
        }
        headerOut.append(classMods).append(' ').append(className)
        if (superName != "java.lang.Object" && superName != "Object" && !classMods.contains("interface")) {
            headerOut.append(" extends ").append(shortType(superName))
        }
        if (interfaces.isNotEmpty()) {
            headerOut.append(" implements ").append(interfaces.joinToString(", ") { shortType(it) })
        }
        headerOut.append(" {\n")

        if (fields.isNotEmpty()) {
            headerOut.append("\n")
            for (f in fields) headerOut.append("    ").append(f).append("\n")
        }
        for (m in methods) {
            headerOut.append("\n    ").append(m.signature).append(" {\n")
            for (s in m.statements) {
                if (s.startsWith("LBL:")) {
                    headerOut.append("    ").append(s.removePrefix("LBL:")).append("\n")
                } else {
                    headerOut.append("        ").append(s).append("\n")
                }
            }
            headerOut.append("    }\n")
        }
        headerOut.append("}\n")
        return headerOut.toString()
    }

    private data class MethodBlock(
        val signature: String,
        val statements: MutableList<String> = mutableListOf()
    )

    private fun parseField(raw: String, onType: (String) -> Unit): String {
        val parts = raw.split("=", limit = 2)
        val left = parts[0].trim().split(Regex("\\s+"))
        val nameType = left.lastOrNull() ?: return "// field $raw"
        val mods = left.dropLast(1).joinToString(" ")
        val name = nameType.substringBefore(':')
        val fq = descriptorToJava(nameType.substringAfter(':', "Ljava/lang/Object;"))
        onType(fq)
        val init = parts.getOrNull(1)?.trim()
        return buildString {
            if (mods.isNotEmpty()) append(mods).append(' ')
            append(shortType(fq)).append(' ').append(name)
            if (!init.isNullOrEmpty()) append(" = ").append(init)
            append(';')
        }
    }

    private fun parseMethodSignature(raw: String, className: String, onType: (String) -> Unit): String {
        val tokens = raw.split(Regex("\\s+"))
        val sig = tokens.lastOrNull() ?: return "void method()"
        val mods = tokens.dropLast(1).filter { it != "constructor" }.joinToString(" ")
        val name = sig.substringBefore('(')
        val paramsRaw = sig.substringAfter('(', "").substringBefore(')', "")
        val retRaw = sig.substringAfter(')', "V")
        val params = splitDescriptors(paramsRaw).mapIndexed { idx, d ->
            val fq = descriptorToJava(d)
            onType(fq)
            "${shortType(fq)} p${idx + 1}"
        }
        val retFq = descriptorToJava(retRaw)
        onType(retFq)
        val ret = shortType(retFq)
        return buildString {
            if (mods.isNotEmpty()) append(mods).append(' ')
            when (name) {
                "<init>" -> append(className).append('(').append(params.joinToString(", ")).append(')')
                "<clinit>" -> append("static /* <clinit> */")
                else -> append(ret).append(' ').append(name).append('(').append(params.joinToString(", ")).append(')')
            }
        }
    }

    private fun parseInvokeExpr(line: String, onType: (String) -> Unit): String {
        val argsRaw = line.substringAfter('{', "").substringBefore('}', "")
        val args = argsRaw.split(',').map { it.trim() }.filter { it.isNotEmpty() }
        val ref = line.substringAfter("},", "").trim()
        val ownerFq = descriptorToJava(ref.substringBefore("->"))
        onType(ownerFq)
        val owner = shortType(ownerFq)
        val mName = ref.substringAfter("->").substringBefore('(')
        val isStatic = line.startsWith("invoke-static")
        return when {
            mName == "<init>" && args.isNotEmpty() ->
                "${args[0]} = new $owner(${args.drop(1).joinToString(", ")})"
            isStatic -> "$owner.$mName(${args.joinToString(", ")})"
            args.isNotEmpty() -> "${args[0]}.$mName(${args.drop(1).joinToString(", ")})"
            else -> "$owner.$mName()"
        }
    }

    private fun translateOpcode(line: String, onType: (String) -> Unit): String {
        val arith = parseBinaryOrLiteralOp(line)
        if (arith != null) return arith

        return when {
            line.startsWith(".locals ") || line.startsWith(".registers ") ||
                line.startsWith(".line ") || line.startsWith(".param ") ||
                line.startsWith(".end ") || line.startsWith(".annotation ") ||
                line.startsWith(".source ") -> ""
            line.startsWith(".catch ") -> {
                val exType = descriptorToJava(line.removePrefix(".catch ").substringBefore(' ').trim())
                onType(exType)
                "// catch (${shortType(exType)}) ${line.substringAfter("}").trim()}"
            }
            line.startsWith(".catchall ") -> "// catch (Throwable) ${line.substringAfter(' ').trim()}"
            line.startsWith(":") -> "LBL:$line"
            line.startsWith("const-string") -> {
                val reg = line.substringAfter(' ').substringBefore(',').trim()
                val literal = line.substringAfter(',', "\"\"").trim()
                "$reg = $literal;"
            }
            line.startsWith("const-class ") -> {
                val reg = line.substringAfter(' ').substringBefore(',').trim()
                val fq = descriptorToJava(line.substringAfter(',').trim())
                onType(fq)
                "$reg = ${shortType(fq)}.class;"
            }
            line.startsWith("const") -> {
                val reg = line.substringAfter(' ').substringBefore(',').trim()
                val valStr = line.substringAfter(',', "0").trim()
                "$reg = $valStr;"
            }
            line.startsWith("move-exception ") -> "/* caught */ ${line.substringAfter(' ').trim()} = exception;"
            line.startsWith("move") -> {
                val parts = line.substringAfter(' ').split(',').map { it.trim() }
                if (parts.size >= 2) "${parts[0]} = ${parts[1]};" else "// $line"
            }
            line.startsWith("new-instance ") -> {
                val reg = line.substringAfter(' ').substringBefore(',').trim()
                val fq = descriptorToJava(line.substringAfter(',').trim())
                onType(fq)
                "$reg = new ${shortType(fq)}(); // allocated"
            }
            line.startsWith("new-array ") -> {
                val parts = line.substringAfter(' ').split(',').map { it.trim() }
                if (parts.size >= 3) {
                    val fq = descriptorToJava(parts[2])
                    onType(fq)
                    val elem = shortType(fq).removeSuffix("[]")
                    "${parts[0]} = new $elem[${parts[1]}];"
                } else "// $line"
            }
            line.startsWith("array-length ") -> {
                val parts = line.substringAfter(' ').split(',').map { it.trim() }
                if (parts.size >= 2) "${parts[0]} = ${parts[1]}.length;" else "// $line"
            }
            line.startsWith("aget") -> {
                val parts = line.substringAfter(' ').split(',').map { it.trim() }
                if (parts.size >= 3) "${parts[0]} = ${parts[1]}[${parts[2]}];" else "// $line"
            }
            line.startsWith("aput") -> {
                val parts = line.substringAfter(' ').split(',').map { it.trim() }
                if (parts.size >= 3) "${parts[1]}[${parts[2]}] = ${parts[0]};" else "// $line"
            }
            line.startsWith("check-cast ") -> {
                val reg = line.substringAfter(' ').substringBefore(',').trim()
                val fq = descriptorToJava(line.substringAfter(',').trim())
                onType(fq)
                "$reg = (${shortType(fq)}) $reg;"
            }
            line.startsWith("instance-of ") -> {
                val parts = line.substringAfter(' ').split(',').map { it.trim() }
                if (parts.size >= 3) {
                    val fq = descriptorToJava(parts[2])
                    onType(fq)
                    "${parts[0]} = ${parts[1]} instanceof ${shortType(fq)};"
                } else "// $line"
            }
            line.startsWith("sget") -> {
                val reg = line.substringAfter(' ').substringBefore(',').trim()
                val fieldRef = line.substringAfter(',').trim()
                val ownerFq = descriptorToJava(fieldRef.substringBefore("->"))
                onType(ownerFq)
                val fName = fieldRef.substringAfter("->").substringBefore(':')
                "$reg = ${shortType(ownerFq)}.$fName;"
            }
            line.startsWith("sput") -> {
                val reg = line.substringAfter(' ').substringBefore(',').trim()
                val fieldRef = line.substringAfter(',').trim()
                val ownerFq = descriptorToJava(fieldRef.substringBefore("->"))
                onType(ownerFq)
                val fName = fieldRef.substringAfter("->").substringBefore(':')
                "${shortType(ownerFq)}.$fName = $reg;"
            }
            line.startsWith("iget") -> {
                val parts = line.substringAfter(' ').split(',').map { it.trim() }
                if (parts.size >= 3) {
                    val fName = parts[2].substringAfter("->").substringBefore(':')
                    "${parts[0]} = ${parts[1]}.$fName;"
                } else "// $line"
            }
            line.startsWith("iput") -> {
                val parts = line.substringAfter(' ').split(',').map { it.trim() }
                if (parts.size >= 3) {
                    val fName = parts[2].substringAfter("->").substringBefore(':')
                    "${parts[1]}.$fName = ${parts[0]};"
                } else "// $line"
            }
            line.startsWith("if-") -> {
                val op = when {
                    line.startsWith("if-eqz") -> "== 0"
                    line.startsWith("if-nez") -> "!= 0"
                    line.startsWith("if-ltz") -> "< 0"
                    line.startsWith("if-gez") -> ">= 0"
                    line.startsWith("if-gtz") -> "> 0"
                    line.startsWith("if-lez") -> "<= 0"
                    line.startsWith("if-eq ") -> "=="
                    line.startsWith("if-ne ") -> "!="
                    line.startsWith("if-lt ") -> "<"
                    line.startsWith("if-ge ") -> ">="
                    line.startsWith("if-gt ") -> ">"
                    line.startsWith("if-le ") -> "<="
                    else -> "?"
                }
                val body = line.substringAfter(' ').split(',').map { it.trim() }
                if (body.size == 2) "if (${body[0]} $op) goto ${body[1]};"
                else if (body.size >= 3) "if (${body[0]} $op ${body[1]}) goto ${body[2]};"
                else "// $line"
            }
            line.startsWith("neg-") || line.startsWith("not-") -> {
                val sym = if (line.startsWith("neg-")) "-" else "~"
                val parts = line.substringAfter(' ').split(',').map { it.trim() }
                if (parts.size >= 2) "${parts[0]} = $sym${parts[1]};" else "// $line"
            }
            line.contains("-to-") && line.contains(',') -> {
                val opName = line.substringBefore(' ')
                val targetType = opName.substringAfterLast("-to-")
                val parts = line.substringAfter(' ').split(',').map { it.trim() }
                if (parts.size >= 2) "${parts[0]} = ($targetType) ${parts[1]};" else "// $line"
            }
            line.startsWith("cmp") -> {
                val parts = line.substringAfter(' ').split(',').map { it.trim() }
                if (parts.size >= 3) "${parts[0]} = compare(${parts[1]}, ${parts[2]});" else "// $line"
            }
            line.startsWith("goto") -> "goto ${line.substringAfter(' ').trim()};"
            line == "return-void" -> "return;"
            line.startsWith("return") -> "return ${line.substringAfter(' ').trim()};"
            line.startsWith("throw ") -> "throw ${line.substringAfter(' ').trim()};"
            line.startsWith("monitor-enter ") -> "synchronized (${line.substringAfter(' ').trim()}) {"
            line.startsWith("monitor-exit ") -> "} // monitor-exit ${line.substringAfter(' ').trim()}"
            line.startsWith("packed-switch ") || line.startsWith("sparse-switch ") -> {
                val parts = line.substringAfter(' ').split(',').map { it.trim() }
                if (parts.size >= 2) "switch (${parts[0]}) /* -> ${parts[1]} */" else "// $line"
            }
            else -> "// $line"
        }
    }

    private fun parseBinaryOrLiteralOp(line: String): String? {
        val opcode = line.substringBefore(' ')
        val sym = when {
            opcode.startsWith("add-") -> "+"
            opcode.startsWith("sub-") || opcode.startsWith("rsub-") -> "-"
            opcode.startsWith("mul-") -> "*"
            opcode.startsWith("div-") -> "/"
            opcode.startsWith("rem-") -> "%"
            opcode.startsWith("and-") -> "&"
            opcode.startsWith("or-") -> "|"
            opcode.startsWith("xor-") -> "^"
            opcode.startsWith("shl-") -> "<<"
            opcode.startsWith("shr-") -> ">>"
            opcode.startsWith("ushr-") -> ">>>"
            else -> return null
        }
        val parts = line.substringAfter(' ', "").split(',').map { it.trim() }
        return when {
            opcode.endsWith("/2addr") && parts.size >= 2 -> "${parts[0]} $sym= ${parts[1]};"
            parts.size >= 3 -> "${parts[0]} = ${parts[1]} $sym ${parts[2]};"
            else -> null
        }
    }

    internal fun descriptorToJava(desc: String): String = when {
        desc.startsWith("[") -> "${descriptorToJava(desc.substring(1))}[]"
        desc.startsWith("L") && desc.endsWith(";") -> desc.substring(1, desc.length - 1).replace('/', '.')
        desc == "V" -> "void"
        desc == "Z" -> "boolean"
        desc == "B" -> "byte"
        desc == "S" -> "short"
        desc == "C" -> "char"
        desc == "I" -> "int"
        desc == "J" -> "long"
        desc == "F" -> "float"
        desc == "D" -> "double"
        else -> desc
    }

    private fun shortType(fq: String): String {
        val arr = if (fq.endsWith("[]")) "[]" else ""
        val base = fq.removeSuffix("[]")
        return (base.substringAfterLast('.').ifEmpty { base }) + arr
    }

    private fun splitDescriptors(raw: String): List<String> {
        val out = mutableListOf<String>()
        var i = 0
        while (i < raw.length) {
            val start = i
            while (i < raw.length && raw[i] == '[') i++
            if (i < raw.length && raw[i] == 'L') {
                val end = raw.indexOf(';', i)
                if (end < 0) break
                out.add(raw.substring(start, end + 1))
                i = end + 1
            } else if (i < raw.length) {
                out.add(raw.substring(start, i + 1))
                i++
            }
        }
        return out
    }
}
