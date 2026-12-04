package com.taynotfound.abyssal.core

/** Sprache des Spiels: Deutsch (Original) oder Englisch. */
object Lang {
    @Volatile var english = false
}

/** Text in der eingestellten Sprache. */
fun tr(de: String, en: String): String = if (Lang.english) en else de

/** Zweisprachiger Text als „Deutsch|English“ (für Aufzählungen und Datenlisten). */
fun bi(s: String): String = if (Lang.english) s.substringAfter('|', s) else s.substringBefore('|')
