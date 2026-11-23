package com.wasimaster.wmchroma.platform

import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.database.sqlite.SQLiteStatement
import com.wasimaster.wmchroma.data.ChromaStore
import com.wasimaster.wmchroma.data.Row
import com.wasimaster.wmchroma.data.Sql

/** [Sql] over the phone's SQLite. The schema itself is [com.wasimaster.wmchroma.data.Schema]'s job. */
class AndroidSql(private val db: SQLiteDatabase) : Sql {

    private fun bind(st: SQLiteStatement, args: Array<out Any?>) {
        args.forEachIndexed { i, a ->
            val at = i + 1
            when (a) {
                null -> st.bindNull(at)
                is Boolean -> st.bindLong(at, if (a) 1 else 0)
                is Int -> st.bindLong(at, a.toLong())
                is Long -> st.bindLong(at, a)
                is Double -> if (a.isNaN()) st.bindNull(at) else st.bindDouble(at, a)
                is Float -> st.bindDouble(at, a.toDouble())
                else -> st.bindString(at, a.toString())
            }
        }
    }

    override fun exec(sql: String, vararg args: Any?) {
        if (args.isEmpty()) {
            db.execSQL(sql)
            return
        }
        db.compileStatement(sql).use { st ->
            bind(st, args)
            st.execute()
        }
    }

    override fun insert(sql: String, vararg args: Any?): Long = db.compileStatement(sql).use { st ->
        bind(st, args)
        st.executeInsert()
    }

    override fun <T> query(sql: String, vararg args: Any?, map: (Row) -> T): List<T> {
        // rawQuery binds strings only, which breaks LIMIT ? and nulls; a factory binds each
        // argument with its own type before the cursor runs.
        val factory = SQLiteDatabase.CursorFactory { _, driver, editTable, query ->
            args.forEachIndexed { i, a ->
                val at = i + 1
                when (a) {
                    null -> query.bindNull(at)
                    is Boolean -> query.bindLong(at, if (a) 1 else 0)
                    is Int -> query.bindLong(at, a.toLong())
                    is Long -> query.bindLong(at, a)
                    is Double -> if (a.isNaN()) query.bindNull(at) else query.bindDouble(at, a)
                    is Float -> query.bindDouble(at, a.toDouble())
                    else -> query.bindString(at, a.toString())
                }
            }
            android.database.sqlite.SQLiteCursor(driver, editTable, query)
        }
        return db.rawQueryWithFactory(factory, sql, null, "").use { c ->
            val row = CursorRow(c)
            val out = ArrayList<T>(c.count)
            while (c.moveToNext()) out += map(row)
            out
        }
    }

    override fun <T> transaction(block: () -> T): T {
        db.beginTransaction()
        try {
            val r = block()
            db.setTransactionSuccessful()
            return r
        } finally {
            db.endTransaction()
        }
    }

    private class CursorRow(val c: Cursor) : Row {
        override fun long(i: Int): Long = c.getLong(i)
        override fun string(i: Int): String? = c.getString(i)
        override fun double(i: Int): Double = c.getDouble(i)
        override fun isNull(i: Int): Boolean = c.isNull(i)
    }
}

/** The app's one database, opened in WAL mode. */
class ChromaDb private constructor(context: Context) : SQLiteOpenHelper(context, "chroma.db", null, 1) {
    override fun onConfigure(db: SQLiteDatabase) {
        db.enableWriteAheadLogging()
    }

    // The store migrates itself (Schema.migrate), so both callbacks are empty on purpose.
    override fun onCreate(db: SQLiteDatabase) = Unit
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    companion object {
        @Volatile private var store: ChromaStore? = null

        /** The process-wide store, opened on first use. */
        fun store(context: Context): ChromaStore = store ?: synchronized(this) {
            store ?: ChromaStore(AndroidSql(ChromaDb(context.applicationContext).writableDatabase)).also { store = it }
        }
    }
}
