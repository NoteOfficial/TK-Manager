package com.example.core;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Full on-device SQLite database inspector and editor (no VIP lock).
 * Supports browsing tables/views, inspecting schemas, paginated/searched row viewing,
 * inserting/updating/deleting rows with automatic .bak backup, and executing raw SQL queries.
 */
public final class SqliteEditorEngine {

    public static final class TableInfo {
        public final String name;
        public final String type; // "table" or "view"
        public final long rowCount;

        public TableInfo(String name, String type, long rowCount) {
            this.name = name;
            this.type = type;
            this.rowCount = rowCount;
        }
    }

    public static final class ColumnInfo {
        public final int cid;
        public final String name;
        public final String type;
        public final boolean notNull;
        public final String defaultValue;
        public final boolean primaryKey;

        public ColumnInfo(int cid, String name, String type, boolean notNull, String defaultValue, boolean primaryKey) {
            this.cid = cid;
            this.name = name;
            this.type = type;
            this.notNull = notNull;
            this.defaultValue = defaultValue;
            this.primaryKey = primaryKey;
        }
    }

    public static final class RowRecord {
        public final long rowId; // -1 if unavailable (views / WITHOUT ROWID)
        public final List<String> values; // null represented as "NULL" marker via nullFlags
        public final boolean[] nullFlags;

        public RowRecord(long rowId, List<String> values, boolean[] nullFlags) {
            this.rowId = rowId;
            this.values = values;
            this.nullFlags = nullFlags;
        }
    }

    public static final class QueryResult {
        public final boolean success;
        public final String message;
        public final List<String> columns;
        public final List<RowRecord> rows;
        public final int totalRows;
        public final boolean hasRowId;
        public final long elapsedMs;

        public QueryResult(
                boolean success,
                String message,
                List<String> columns,
                List<RowRecord> rows,
                int totalRows,
                boolean hasRowId,
                long elapsedMs
        ) {
            this.success = success;
            this.message = message;
            this.columns = columns;
            this.rows = rows;
            this.totalRows = totalRows;
            this.hasRowId = hasRowId;
            this.elapsedMs = elapsedMs;
        }
    }

    public static boolean isSqliteFile(String fileName) {
        if (fileName == null) return false;
        String lower = fileName.toLowerCase(Locale.US);
        return lower.endsWith(".db")
                || lower.endsWith(".sqlite")
                || lower.endsWith(".sqlite3")
                || lower.endsWith(".db3");
    }

    public static String quoteIdent(String ident) {
        if (ident == null) return "\"\"";
        return "\"" + ident.replace("\"", "\"\"") + "\"";
    }

    public static boolean ensureBackup(File dbFile) {
        if (dbFile == null || !dbFile.isFile()) return false;
        File bak = new File(dbFile.getParentFile(), dbFile.getName() + ".bak");
        if (bak.exists()) return true;
        try (FileInputStream in = new FileInputStream(dbFile);
             FileOutputStream out = new FileOutputStream(bak)) {
            byte[] buf = new byte[32 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
            }
            out.flush();
            return true;
        } catch (IOException ignored) {
            return false;
        }
    }

    public static List<TableInfo> listTables(File dbFile) throws Exception {
        if (dbFile == null || !dbFile.isFile()) {
            throw new IOException("Database file not found");
        }
        List<TableInfo> tables = new ArrayList<>();
        SQLiteDatabase db = null;
        try {
            db = SQLiteDatabase.openDatabase(dbFile.getAbsolutePath(), null, SQLiteDatabase.OPEN_READONLY);
            try (Cursor c = db.rawQuery(
                    "SELECT name, type FROM sqlite_master WHERE type IN ('table','view') AND name NOT LIKE 'sqlite_%' ORDER BY type ASC, name ASC",
                    null
            )) {
                while (c.moveToNext()) {
                    String name = c.getString(0);
                    String type = c.getString(1);
                    long count = 0L;
                    try (Cursor cnt = db.rawQuery("SELECT COUNT(*) FROM " + quoteIdent(name), null)) {
                        if (cnt.moveToFirst()) count = cnt.getLong(0);
                    } catch (Throwable ignored) {
                    }
                    tables.add(new TableInfo(name, type, count));
                }
            }
        } finally {
            if (db != null) db.close();
        }
        return tables;
    }

    public static List<ColumnInfo> getTableSchema(File dbFile, String tableName) throws Exception {
        List<ColumnInfo> cols = new ArrayList<>();
        SQLiteDatabase db = null;
        try {
            db = SQLiteDatabase.openDatabase(dbFile.getAbsolutePath(), null, SQLiteDatabase.OPEN_READONLY);
            try (Cursor c = db.rawQuery("PRAGMA table_info(" + quoteIdent(tableName) + ")", null)) {
                while (c.moveToNext()) {
                    cols.add(new ColumnInfo(
                            c.getInt(0),
                            c.getString(1),
                            c.getString(2) == null ? "" : c.getString(2),
                            c.getInt(3) != 0,
                            c.isNull(4) ? null : c.getString(4),
                            c.getInt(5) != 0
                    ));
                }
            }
        } finally {
            if (db != null) db.close();
        }
        return cols;
    }

    public static QueryResult loadRows(
            File dbFile,
            String tableName,
            String searchQuery,
            int offset,
            int limit
    ) {
        long start = System.currentTimeMillis();
        SQLiteDatabase db = null;
        try {
            db = SQLiteDatabase.openDatabase(dbFile.getAbsolutePath(), null, SQLiteDatabase.OPEN_READONLY);
            List<ColumnInfo> schema = new ArrayList<>();
            try (Cursor sc = db.rawQuery("PRAGMA table_info(" + quoteIdent(tableName) + ")", null)) {
                while (sc.moveToNext()) {
                    schema.add(new ColumnInfo(
                            sc.getInt(0),
                            sc.getString(1),
                            sc.getString(2) == null ? "" : sc.getString(2),
                            sc.getInt(3) != 0,
                            sc.isNull(4) ? null : sc.getString(4),
                            sc.getInt(5) != 0
                    ));
                }
            }
            List<String> colNames = new ArrayList<>();
            for (ColumnInfo ci : schema) colNames.add(ci.name);

            String whereSql = "";
            String[] whereArgs = null;
            if (searchQuery != null && !searchQuery.trim().isEmpty() && !colNames.isEmpty()) {
                StringBuilder sb = new StringBuilder(" WHERE ");
                String like = "%" + searchQuery.trim() + "%";
                whereArgs = new String[colNames.size()];
                for (int i = 0; i < colNames.size(); i++) {
                    if (i > 0) sb.append(" OR ");
                    sb.append("CAST(").append(quoteIdent(colNames.get(i))).append(" AS TEXT) LIKE ?");
                    whereArgs[i] = like;
                }
                whereSql = sb.toString();
            }

            int total = 0;
            try (Cursor cnt = db.rawQuery("SELECT COUNT(*) FROM " + quoteIdent(tableName) + whereSql, whereArgs)) {
                if (cnt.moveToFirst()) total = cnt.getInt(0);
            }

            int safeLimit = Math.max(10, Math.min(200, limit));
            int safeOffset = Math.max(0, offset);
            boolean hasRowId = true;
            String sql;
            try {
                try (Cursor test = db.rawQuery("SELECT rowid FROM " + quoteIdent(tableName) + " LIMIT 1", null)) {
                    // supported
                }
                sql = "SELECT rowid AS _tk_rowid_, * FROM " + quoteIdent(tableName) + whereSql
                        + " LIMIT " + safeLimit + " OFFSET " + safeOffset;
            } catch (Throwable ignored) {
                hasRowId = false;
                sql = "SELECT * FROM " + quoteIdent(tableName) + whereSql
                        + " LIMIT " + safeLimit + " OFFSET " + safeOffset;
            }

            List<RowRecord> rows = new ArrayList<>();
            List<String> actualCols = new ArrayList<>();
            try (Cursor c = db.rawQuery(sql, whereArgs)) {
                int colStart = hasRowId ? 1 : 0;
                for (int i = colStart; i < c.getColumnCount(); i++) {
                    actualCols.add(c.getColumnName(i));
                }
                while (c.moveToNext()) {
                    long rowId = hasRowId ? c.getLong(0) : -1L;
                    int valCount = c.getColumnCount() - colStart;
                    List<String> vals = new ArrayList<>(valCount);
                    boolean[] nulls = new boolean[valCount];
                    for (int i = 0; i < valCount; i++) {
                        int idx = colStart + i;
                        int type = c.getType(idx);
                        if (type == Cursor.FIELD_TYPE_NULL) {
                            vals.add("NULL");
                            nulls[i] = true;
                        } else if (type == Cursor.FIELD_TYPE_BLOB) {
                            byte[] b = c.getBlob(idx);
                            vals.add("[BLOB " + (b == null ? 0 : b.length) + " B]");
                            nulls[i] = false;
                        } else {
                            vals.add(c.getString(idx));
                            nulls[i] = false;
                        }
                    }
                    rows.add(new RowRecord(rowId, vals, nulls));
                }
            }
            long elapsed = System.currentTimeMillis() - start;
            return new QueryResult(true, "Loaded " + rows.size() + " of " + total + " row(s)",
                    actualCols.isEmpty() ? colNames : actualCols, rows, total, hasRowId, elapsed);
        } catch (Throwable t) {
            return new QueryResult(false, "Query error: " + t.getMessage(),
                    Collections.emptyList(), Collections.emptyList(), 0, false, System.currentTimeMillis() - start);
        } finally {
            if (db != null) db.close();
        }
    }

    public static QueryResult updateRow(
            File dbFile,
            String tableName,
            long rowId,
            List<String> columns,
            List<String> values,
            boolean[] nullFlags
    ) {
        long start = System.currentTimeMillis();
        ensureBackup(dbFile);
        SQLiteDatabase db = null;
        try {
            db = SQLiteDatabase.openDatabase(dbFile.getAbsolutePath(), null, SQLiteDatabase.OPEN_READWRITE);
            ContentValues cv = new ContentValues();
            for (int i = 0; i < columns.size(); i++) {
                String col = columns.get(i);
                if (nullFlags != null && i < nullFlags.length && nullFlags[i]) {
                    cv.putNull(col);
                } else {
                    cv.put(col, i < values.size() ? values.get(i) : "");
                }
            }
            int updated = db.update(quoteIdent(tableName), cv, "rowid = ?", new String[]{String.valueOf(rowId)});
            return new QueryResult(updated > 0,
                    updated > 0 ? "Updated row #" + rowId + " (saved to DB)" : "No row updated",
                    Collections.emptyList(), Collections.emptyList(), updated, true, System.currentTimeMillis() - start);
        } catch (Throwable t) {
            return new QueryResult(false, "Update failed: " + t.getMessage(),
                    Collections.emptyList(), Collections.emptyList(), 0, false, System.currentTimeMillis() - start);
        } finally {
            if (db != null) db.close();
        }
    }

    public static QueryResult insertRow(
            File dbFile,
            String tableName,
            List<String> columns,
            List<String> values,
            boolean[] nullFlags
    ) {
        long start = System.currentTimeMillis();
        ensureBackup(dbFile);
        SQLiteDatabase db = null;
        try {
            db = SQLiteDatabase.openDatabase(dbFile.getAbsolutePath(), null, SQLiteDatabase.OPEN_READWRITE);
            ContentValues cv = new ContentValues();
            for (int i = 0; i < columns.size(); i++) {
                String col = columns.get(i);
                if (nullFlags != null && i < nullFlags.length && nullFlags[i]) {
                    cv.putNull(col);
                } else {
                    String val = i < values.size() ? values.get(i) : "";
                    if (!val.isEmpty()) cv.put(col, val);
                }
            }
            long id = db.insertOrThrow(quoteIdent(tableName), null, cv);
            return new QueryResult(true, "Inserted row #" + id + " (saved to DB)",
                    Collections.emptyList(), Collections.emptyList(), 1, true, System.currentTimeMillis() - start);
        } catch (Throwable t) {
            return new QueryResult(false, "Insert failed: " + t.getMessage(),
                    Collections.emptyList(), Collections.emptyList(), 0, false, System.currentTimeMillis() - start);
        } finally {
            if (db != null) db.close();
        }
    }

    public static QueryResult deleteRow(File dbFile, String tableName, long rowId) {
        long start = System.currentTimeMillis();
        ensureBackup(dbFile);
        SQLiteDatabase db = null;
        try {
            db = SQLiteDatabase.openDatabase(dbFile.getAbsolutePath(), null, SQLiteDatabase.OPEN_READWRITE);
            int count = db.delete(quoteIdent(tableName), "rowid = ?", new String[]{String.valueOf(rowId)});
            return new QueryResult(count > 0,
                    count > 0 ? "Deleted row #" + rowId : "Row not found",
                    Collections.emptyList(), Collections.emptyList(), count, true, System.currentTimeMillis() - start);
        } catch (Throwable t) {
            return new QueryResult(false, "Delete failed: " + t.getMessage(),
                    Collections.emptyList(), Collections.emptyList(), 0, false, System.currentTimeMillis() - start);
        } finally {
            if (db != null) db.close();
        }
    }

    public static QueryResult executeSql(File dbFile, String sql) {
        long start = System.currentTimeMillis();
        if (sql == null || sql.trim().isEmpty()) {
            return new QueryResult(false, "Enter a SQL statement",
                    Collections.emptyList(), Collections.emptyList(), 0, false, 0L);
        }
        String trimmed = sql.trim();
        String upper = trimmed.toUpperCase(Locale.US);
        boolean returnsRows = upper.startsWith("SELECT")
                || upper.startsWith("PRAGMA")
                || upper.startsWith("EXPLAIN")
                || upper.startsWith("WITH");
        SQLiteDatabase db = null;
        try {
            if (!returnsRows) ensureBackup(dbFile);
            db = SQLiteDatabase.openDatabase(
                    dbFile.getAbsolutePath(),
                    null,
                    returnsRows ? SQLiteDatabase.OPEN_READONLY : SQLiteDatabase.OPEN_READWRITE
            );
            if (returnsRows) {
                List<String> cols = new ArrayList<>();
                List<RowRecord> rows = new ArrayList<>();
                try (Cursor c = db.rawQuery(trimmed, null)) {
                    for (int i = 0; i < c.getColumnCount(); i++) cols.add(c.getColumnName(i));
                    int limit = 200;
                    while (c.moveToNext() && rows.size() < limit) {
                        List<String> vals = new ArrayList<>(c.getColumnCount());
                        boolean[] nulls = new boolean[c.getColumnCount()];
                        for (int i = 0; i < c.getColumnCount(); i++) {
                            int t = c.getType(i);
                            if (t == Cursor.FIELD_TYPE_NULL) {
                                vals.add("NULL");
                                nulls[i] = true;
                            } else if (t == Cursor.FIELD_TYPE_BLOB) {
                                byte[] b = c.getBlob(i);
                                vals.add("[BLOB " + (b == null ? 0 : b.length) + " B]");
                            } else {
                                vals.add(c.getString(i));
                            }
                        }
                        rows.add(new RowRecord(-1L, vals, nulls));
                    }
                }
                return new QueryResult(true, "Returned " + rows.size() + " row(s) in "
                        + (System.currentTimeMillis() - start) + " ms",
                        cols, rows, rows.size(), false, System.currentTimeMillis() - start);
            } else {
                db.execSQL(trimmed);
                return new QueryResult(true, "SQL executed successfully (" + (System.currentTimeMillis() - start) + " ms)",
                        Collections.emptyList(), Collections.emptyList(), 0, false, System.currentTimeMillis() - start);
            }
        } catch (Throwable t) {
            return new QueryResult(false, "SQL error: " + t.getMessage(),
                    Collections.emptyList(), Collections.emptyList(), 0, false, System.currentTimeMillis() - start);
        } finally {
            if (db != null) db.close();
        }
    }

    public static boolean createNewDatabase(File dbFile) {
        SQLiteDatabase db = null;
        try {
            File parent = dbFile.getParentFile();
            if (parent != null && !parent.exists()) parent.mkdirs();
            db = SQLiteDatabase.openOrCreateDatabase(dbFile, null);
            db.execSQL("CREATE TABLE IF NOT EXISTS notes (id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT, body TEXT, updated_at INTEGER)");
            return true;
        } catch (Throwable ignored) {
            return false;
        } finally {
            if (db != null) db.close();
        }
    }
}
