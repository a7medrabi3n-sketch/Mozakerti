package com.personal.mozakerti;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import java.util.ArrayList;

/** قاعدة البيانات المحلية (SQLite). نسخة واحدة مشتركة في كل التطبيق. */
public class DB extends SQLiteOpenHelper {

    private static final String NAME = "mozakerti.db";
    private static final int VERSION = 1;
    private static final String[] COLUMNS = {"id", "title", "note", "due", "done", "audio"};
    private static DB sInstance;

    private DB(Context c) {
        super(c.getApplicationContext(), NAME, null, VERSION);
    }

    public static synchronized DB instance(Context c) {
        if (sInstance == null) sInstance = new DB(c);
        return sInstance;
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE tasks ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "title TEXT NOT NULL, "
                + "note TEXT, "
                + "due INTEGER NOT NULL DEFAULT 0, "
                + "done INTEGER NOT NULL DEFAULT 0, "
                + "audio TEXT)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // لو غيّرنا الجدول في نسخة جاية، الترقية تتكتب هنا.
    }

    public long add(String title, String note, long due, String audio) {
        ContentValues v = new ContentValues();
        v.put("title", title);
        v.put("note", note);
        v.put("due", due);
        v.put("done", 0);
        v.put("audio", audio);
        return getWritableDatabase().insert("tasks", null, v);
    }

    public void update(long id, String title, String note, long due) {
        ContentValues v = new ContentValues();
        v.put("title", title);
        v.put("note", note);
        v.put("due", due);
        getWritableDatabase().update("tasks", v, "id=?", new String[]{String.valueOf(id)});
    }

    public void setDone(long id, boolean done) {
        ContentValues v = new ContentValues();
        v.put("done", done ? 1 : 0);
        getWritableDatabase().update("tasks", v, "id=?", new String[]{String.valueOf(id)});
    }

    public void delete(long id) {
        getWritableDatabase().delete("tasks", "id=?", new String[]{String.valueOf(id)});
    }

    public Task find(long id) {
        Cursor c = getReadableDatabase().query("tasks", COLUMNS, "id=?",
                new String[]{String.valueOf(id)}, null, null, null);
        try {
            return c.moveToFirst() ? read(c) : null;
        } finally {
            c.close();
        }
    }

    /** المهام غير المكتملة الأول، وبعدها حسب الموعد */
    public ArrayList<Task> all() {
        ArrayList<Task> list = new ArrayList<>();
        Cursor c = getReadableDatabase().query("tasks", COLUMNS, null, null, null, null,
                "done ASC, CASE WHEN due = 0 THEN 1 ELSE 0 END, due ASC, id DESC");
        try {
            while (c.moveToNext()) list.add(read(c));
        } finally {
            c.close();
        }
        return list;
    }

    private static Task read(Cursor c) {
        return new Task(
                c.getLong(0),
                c.getString(1),
                c.getString(2),
                c.getLong(3),
                c.getInt(4) == 1,
                c.getString(5));
    }
                            }
