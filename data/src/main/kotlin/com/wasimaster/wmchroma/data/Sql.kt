package com.wasimaster.wmchroma.data

/** One result row, read by column position. */
interface Row {
    fun long(i: Int): Long
    fun int(i: Int): Int = long(i).toInt()
    fun double(i: Int): Double
    fun string(i: Int): String?
    fun isNull(i: Int): Boolean
    fun longOrNull(i: Int): Long? = if (isNull(i)) null else long(i)
    fun doubleOrNull(i: Int): Double? = if (isNull(i)) null else double(i)
    fun bool(i: Int): Boolean = long(i) != 0L
}

/**
 * The little of SQL the store needs, so it runs over Android's SQLite on the phone and over
 * JDBC in a JVM test. Arguments are bound, never spliced: Long, Int, Boolean, String, Double or null.
 */
interface Sql {
    fun exec(sql: String, vararg args: Any?)

    /** Runs an INSERT and returns the new row's id. */
    fun insert(sql: String, vararg args: Any?): Long

    fun <T> query(sql: String, vararg args: Any?, map: (Row) -> T): List<T>

    /** Runs [block] in one transaction; nested calls join the outer one. */
    fun <T> transaction(block: () -> T): T

    fun <T> one(sql: String, vararg args: Any?, map: (Row) -> T): T? = query(sql, *args, map = map).firstOrNull()

    fun long(sql: String, vararg args: Any?): Long? = one(sql, *args) { it.longOrNull(0) }
}
