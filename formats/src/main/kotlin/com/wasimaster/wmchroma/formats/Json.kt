package com.wasimaster.wmchroma.formats

import com.wasimaster.wmchroma.engine.platform.hexDigits

/**
 * Just enough JSON for palette files, tokens and backups, with no reflection (so R8 has nothing
 * to keep). Parses to Map, List, String, Double, Boolean and null; nests no deeper than 64.
 */
object Json {
    class Bad(message: String) : Exception(message)

    fun parse(text: String): Any? {
        val p = P(text)
        p.ws()
        val v = p.value(0)
        p.ws()
        if (p.i != text.length) throw Bad("trailing text at ${p.i}")
        return v
    }

    fun parseOrNull(text: String): Any? = runCatching { parse(text) }.getOrNull()

    private class P(val s: String) {
        var i = 0
        fun ws() { while (i < s.length && s[i].isWhitespace()) i++ }
        fun value(depth: Int): Any? {
            if (depth > 64) throw Bad("too deep")
            ws()
            if (i >= s.length) throw Bad("end of text")
            return when (s[i]) {
                '{' -> obj(depth)
                '[' -> arr(depth)
                '"' -> str()
                't' -> lit("true", true)
                'f' -> lit("false", false)
                'n' -> lit("null", null)
                else -> num()
            }
        }
        fun lit(word: String, v: Any?): Any? {
            if (!s.startsWith(word, i)) throw Bad("bad literal at $i")
            i += word.length
            return v
        }
        fun num(): Double {
            val start = i
            while (i < s.length && (s[i].isDigit() || s[i] in "+-.eE")) i++
            return s.substring(start, i).toDoubleOrNull() ?: throw Bad("bad number at $start")
        }
        fun str(): String {
            i++
            val sb = StringBuilder()
            while (true) {
                if (i >= s.length) throw Bad("open string")
                val c = s[i++]
                when (c) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (i >= s.length) throw Bad("open escape")
                        when (val e = s[i++]) {
                            'n' -> sb.append('\n'); 't' -> sb.append('\t'); 'r' -> sb.append('\r')
                            'b' -> sb.append('\b'); 'f' -> sb.append('\u000c')
                            'u' -> {
                                if (i + 4 > s.length) throw Bad("short escape")
                                sb.append(s.substring(i, i + 4).toInt(16).toChar()); i += 4
                            }
                            else -> sb.append(e)
                        }
                    }
                    else -> sb.append(c)
                }
            }
        }
        fun obj(depth: Int): Map<String, Any?> {
            i++
            val m = LinkedHashMap<String, Any?>()
            ws()
            if (i < s.length && s[i] == '}') { i++; return m }
            while (true) {
                ws()
                if (i >= s.length || s[i] != '"') throw Bad("expected key at $i")
                val k = str()
                ws()
                if (i >= s.length || s[i] != ':') throw Bad("expected : at $i")
                i++
                m[k] = value(depth + 1)
                ws()
                if (i < s.length && s[i] == ',') { i++; continue }
                if (i < s.length && s[i] == '}') { i++; return m }
                throw Bad("expected , or } at $i")
            }
        }
        fun arr(depth: Int): List<Any?> {
            i++
            val l = ArrayList<Any?>()
            ws()
            if (i < s.length && s[i] == ']') { i++; return l }
            while (true) {
                l += value(depth + 1)
                ws()
                if (i < s.length && s[i] == ',') { i++; continue }
                if (i < s.length && s[i] == ']') { i++; return l }
                throw Bad("expected , or ] at $i")
            }
        }
    }

    /** Writes maps, lists, strings, numbers, booleans and null, indented by [indent] spaces. */
    fun write(v: Any?, indent: Int = 2): String = StringBuilder().also { w(it, v, indent, 0) }.toString()

    private fun w(sb: StringBuilder, v: Any?, ind: Int, level: Int) {
        fun nl(l: Int) { if (ind > 0) { sb.append('\n'); repeat(l * ind) { sb.append(' ') } } }
        when (v) {
            null -> sb.append("null")
            is String -> quote(sb, v)
            is Boolean -> sb.append(v)
            is Int, is Long -> sb.append(v)
            is Number -> {
                val d = v.toDouble()
                if (d == kotlin.math.round(d) && kotlin.math.abs(d) < 1e15) sb.append(d.toLong()) else sb.append(d)
            }
            is Map<*, *> -> {
                if (v.isEmpty()) { sb.append("{}"); return }
                sb.append('{')
                var first = true
                for ((k, x) in v) {
                    if (!first) sb.append(',')
                    first = false
                    nl(level + 1); quote(sb, k.toString()); sb.append(if (ind > 0) ": " else ":"); w(sb, x, ind, level + 1)
                }
                nl(level); sb.append('}')
            }
            is Iterable<*> -> {
                val l = v.toList()
                if (l.isEmpty()) { sb.append("[]"); return }
                sb.append('[')
                l.forEachIndexed { k, x -> if (k > 0) sb.append(','); nl(level + 1); w(sb, x, ind, level + 1) }
                nl(level); sb.append(']')
            }
            else -> quote(sb, v.toString())
        }
    }

    private fun quote(sb: StringBuilder, s: String) {
        sb.append('"')
        for (c in s) when {
            c == '"' -> sb.append("\\\"")
            c == '\\' -> sb.append("\\\\")
            c == '\n' -> sb.append("\\n")
            c == '\r' -> sb.append("\\r")
            c == '\t' -> sb.append("\\t")
            c < ' ' -> sb.append("\\u" + hexDigits(c.code, 4))
            else -> sb.append(c)
        }
        sb.append('"')
    }
}
