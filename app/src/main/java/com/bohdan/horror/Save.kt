package com.bohdan.horror

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.lang.reflect.Field
import java.lang.reflect.Modifier

// Маркер: об'єкт зі станом, який потрапляє в чекпоінт разом з Game
interface Snap

// Чекпоінти: знімок усіх полів Game (і вкладених Snap-об'єктів) у файл, відновлення назад
object Save {
    @Volatile private var dir: File? = null
    private const val NAME = "checkpoint.json"
    private const val VER = 1

    fun init(d: File) { dir = d }

    fun exists(): Boolean {
        val d = dir ?: return false
        return File(d, NAME).exists()
    }

    fun clear() {
        val d = dir ?: return
        try { File(d, NAME).delete() } catch (e: Exception) { }
    }

    fun checkpoint(g: Game) {
        val d = dir ?: return
        try {
            val js = JSONObject()
            js.put("v", VER)
            js.put("game", dump(g))
            val tmp = File(d, NAME + ".tmp")
            tmp.writeText(js.toString())
            val f = File(d, NAME)
            if (f.exists()) f.delete()
            tmp.renameTo(f)
        } catch (e: Throwable) { }
    }

    fun load(g: Game): Boolean {
        val d = dir ?: return false
        val f = File(d, NAME)
        if (!f.exists()) return false
        try {
            val js = JSONObject(f.readText())
            if (js.optInt("v", 0) != VER) return false
            restore(g, js.getJSONObject("game"))
            return true
        } catch (e: Throwable) {
            return false
        }
    }

    private val SKIP = setOf("moveX", "moveY", "throwHeld", "wantRestart", "ePressed", "fPressed", "pendingKey", "shootPressed", "nextPressed", "lookDx", "lookDy", "ckPending", "tapReq")

    private fun fin(x: Float): Double = if (x.isNaN() || x.isInfinite()) 0.0 else x.toDouble()

    private fun fieldsOf(o: Any): List<Field> {
        val out = ArrayList<Field>()
        var c: Class<*>? = o.javaClass
        while (c != null && c != Any::class.java) {
            for (f in c.declaredFields) {
                val m = f.modifiers
                if (Modifier.isStatic(m) || Modifier.isTransient(m) || f.isSynthetic || SKIP.contains(f.name)) continue
                out.add(f)
            }
            c = c.superclass
        }
        return out
    }

    private fun dump(o: Any): JSONObject {
        val js = JSONObject()
        for (f in fieldsOf(o)) {
            try {
                f.isAccessible = true
                val v = f.get(o)
                if (v == null) continue
                val k = f.name
                if (v is Float) { js.put(k, fin(v)) }
                else if (v is Double) { js.put(k, fin(v.toFloat())) }
                else if (v is Int) { js.put(k, v) }
                else if (v is Long) { js.put(k, v) }
                else if (v is Boolean) { js.put(k, v) }
                else if (v is String) { js.put(k, v) }
                else if (v is Enum<*>) { js.put(k, v.name) }
                else if (v is FloatArray) { val a = JSONArray(); for (x in v) a.put(fin(x)); js.put(k, a) }
                else if (v is IntArray) { val a = JSONArray(); for (x in v) a.put(x); js.put(k, a) }
                else if (v is BooleanArray) { val a = JSONArray(); for (x in v) a.put(x); js.put(k, a) }
                else if (v is Array<*>) {
                    if (!Modifier.isFinal(f.modifiers)) {
                        val a = JSONArray(); var allOk = true
                        for (e in v) {
                            if (e is FloatArray) { val b = JSONArray(); for (x in e) b.put(fin(x)); a.put(b) } else allOk = false
                        }
                        if (allOk) js.put(k, a)
                    }
                }
                else if (v is List<*>) {
                    val a = JSONArray(); var allOk = true
                    for (e in v) {
                        if (e is Int) { a.put(e) }
                        else if (e is String) { a.put(e) }
                        else if (e is Float) { a.put(fin(e)) }
                        else if (e is Pair<*, *>) {
                            val p = JSONObject()
                            val fa = e.first; val sb = e.second
                            p.put("a", if (fa is Int) fa else 0)
                            p.put("b", if (sb is String) sb else "")
                            a.put(p)
                        }
                        else allOk = false
                    }
                    if (allOk) js.put(k, a)
                }
                else if (v is Snap) { js.put(k, dump(v)) }
            } catch (e: Throwable) { }
        }
        return js
    }

    @Suppress("UNCHECKED_CAST")
    private fun restore(o: Any, js: JSONObject) {
        for (f in fieldsOf(o)) {
            try {
                val k = f.name
                if (!js.has(k)) continue
                f.isAccessible = true
                val t = f.type
                val isFinal = Modifier.isFinal(f.modifiers)
                if (t == Float::class.javaPrimitiveType) { if (!isFinal) f.setFloat(o, js.getDouble(k).toFloat()) }
                else if (t == Int::class.javaPrimitiveType) { if (!isFinal) f.setInt(o, js.getInt(k)) }
                else if (t == Boolean::class.javaPrimitiveType) { if (!isFinal) f.setBoolean(o, js.getBoolean(k)) }
                else if (t == Long::class.javaPrimitiveType) { if (!isFinal) f.setLong(o, js.getLong(k)) }
                else if (t == Double::class.javaPrimitiveType) { if (!isFinal) f.setDouble(o, js.getDouble(k)) }
                else if (t == String::class.java) { if (!isFinal) f.set(o, js.getString(k)) }
                else if (t.isEnum) {
                    if (!isFinal) {
                        val nm = js.getString(k)
                        for (c in t.enumConstants) { if ((c as Enum<*>).name == nm) { f.set(o, c); break } }
                    }
                }
                else if (t == FloatArray::class.java) {
                    val a = js.getJSONArray(k)
                    val cur = f.get(o) as FloatArray?
                    if (cur != null && cur.size == a.length()) { for (i in 0 until a.length()) cur[i] = a.getDouble(i).toFloat() }
                    else if (!isFinal) { val n = FloatArray(a.length()); for (i in 0 until n.size) n[i] = a.getDouble(i).toFloat(); f.set(o, n) }
                }
                else if (t == IntArray::class.java) {
                    val a = js.getJSONArray(k)
                    val cur = f.get(o) as IntArray?
                    if (cur != null && cur.size == a.length()) { for (i in 0 until a.length()) cur[i] = a.getInt(i) }
                    else if (!isFinal) { val n = IntArray(a.length()); for (i in 0 until n.size) n[i] = a.getInt(i); f.set(o, n) }
                }
                else if (t == BooleanArray::class.java) {
                    val a = js.getJSONArray(k)
                    val cur = f.get(o) as BooleanArray?
                    if (cur != null && cur.size == a.length()) { for (i in 0 until a.length()) cur[i] = a.getBoolean(i) }
                    else if (!isFinal) { val n = BooleanArray(a.length()); for (i in 0 until n.size) n[i] = a.getBoolean(i); f.set(o, n) }
                }
                else if (t.isArray && t.componentType == FloatArray::class.java) {
                    if (!isFinal) {
                        val a = js.getJSONArray(k)
                        val n = Array(a.length()) { i ->
                            val b = a.getJSONArray(i)
                            FloatArray(b.length()) { j -> b.getDouble(j).toFloat() }
                        }
                        f.set(o, n)
                    }
                }
                else if (List::class.java.isAssignableFrom(t)) {
                    val cur = f.get(o) as MutableList<Any?>?
                    if (cur != null) {
                        val a = js.getJSONArray(k)
                        cur.clear()
                        for (i in 0 until a.length()) {
                            val e = a.get(i)
                            if (e is JSONObject) { cur.add(Pair(e.optInt("a", 0), e.optString("b", ""))) }
                            else if (e is Int) { cur.add(e) }
                            else if (e is String) { cur.add(e) }
                            else if (e is Double) { cur.add(e.toFloat()) }
                        }
                    }
                }
                else if (Snap::class.java.isAssignableFrom(t)) {
                    val sub = f.get(o)
                    if (sub != null) restore(sub, js.getJSONObject(k))
                }
            } catch (e: Throwable) { }
        }
    }
}
