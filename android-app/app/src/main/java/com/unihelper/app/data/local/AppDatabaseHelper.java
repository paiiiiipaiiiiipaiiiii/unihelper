package com.unihelper.app.data.local;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import com.unihelper.app.data.model.ScheduleItem;
import com.unihelper.app.data.model.User;

import java.util.ArrayList;
import java.util.List;

public class AppDatabaseHelper extends SQLiteOpenHelper {

    private static final String DB_NAME = "edu_platform_local.db";
    private static final int DB_VERSION = 1;

    private static AppDatabaseHelper instance;

    public static synchronized AppDatabaseHelper getInstance(Context context) {
        if (instance == null) {
            instance = new AppDatabaseHelper(context.getApplicationContext());
        }
        return instance;
    }

    private AppDatabaseHelper(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE user_session (" +
                "id INTEGER PRIMARY KEY, " +
                "token TEXT NOT NULL, " +
                "full_name TEXT NOT NULL, " +
                "university TEXT NOT NULL, " +
                "faculty TEXT NOT NULL, " +
                "group_name TEXT NOT NULL, " +
                "course INTEGER NOT NULL, " +
                "email TEXT NOT NULL, " +
                "role TEXT NOT NULL)");

        db.execSQL("CREATE TABLE app_settings (" +
                "setting_key TEXT PRIMARY KEY, " +
                "setting_value TEXT NOT NULL)");

        db.execSQL("CREATE TABLE schedule_cache (" +
                "id INTEGER NOT NULL, " +
                "university TEXT NOT NULL, " +
                "faculty TEXT NOT NULL, " +
                "group_name TEXT NOT NULL, " +
                "day_of_week INTEGER NOT NULL, " +
                "pair_number INTEGER NOT NULL, " +
                "start_time TEXT NOT NULL, " +
                "end_time TEXT NOT NULL, " +
                "subject TEXT NOT NULL, " +
                "teacher_name TEXT NOT NULL, " +
                "room TEXT NOT NULL, " +
                "lesson_type TEXT NOT NULL, " +
                "week_type TEXT NOT NULL, " +
                "cached_at INTEGER NOT NULL, " +
                "PRIMARY KEY (id, university, group_name))");

        db.execSQL("CREATE INDEX idx_cache_lookup ON schedule_cache(university, group_name, day_of_week, pair_number)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.execSQL("DROP TABLE IF EXISTS user_session");
        db.execSQL("DROP TABLE IF EXISTS app_settings");
        db.execSQL("DROP TABLE IF EXISTS schedule_cache");
        onCreate(db);
    }

    //Сессия и профиль

    public void saveSession(String token, User user) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            db.delete("user_session", null, null);
            ContentValues cv = new ContentValues();
            cv.put("id", user.id);
            cv.put("token", token);
            cv.put("full_name", user.fullName);
            cv.put("university", user.university);
            cv.put("faculty", user.faculty);
            cv.put("group_name", user.groupName);
            cv.put("course", user.course);
            cv.put("email", user.email);
            cv.put("role", user.role);
            db.insert("user_session", null, cv);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    public String getToken() {
        SQLiteDatabase db = getReadableDatabase();
        try (Cursor c = db.rawQuery("SELECT token FROM user_session LIMIT 1", null)) {
            if (c.moveToFirst()) {
                return c.getString(0);
            }
        }
        return null;
    }

    public User getSavedUser() {
        SQLiteDatabase db = getReadableDatabase();
        try (Cursor c = db.rawQuery("SELECT id, full_name, university, faculty, group_name, course, email, role FROM user_session LIMIT 1", null)) {
            if (c.moveToFirst()) {
                User u = new User();
                u.id = c.getInt(0);
                u.fullName = c.getString(1);
                u.university = c.getString(2);
                u.faculty = c.getString(3);
                u.groupName = c.getString(4);
                u.course = c.getInt(5);
                u.email = c.getString(6);
                u.role = c.getString(7);
                return u;
            }
        }
        return null;
    }

    public void clearSession() {
        getWritableDatabase().delete("user_session", null, null);
    }

    //Темы

    public void setDarkTheme(boolean enabled) {
        ContentValues cv = new ContentValues();
        cv.put("setting_key", "is_dark_theme");
        cv.put("setting_value", enabled ? "1" : "0");
        getWritableDatabase().insertWithOnConflict("app_settings", null, cv, SQLiteDatabase.CONFLICT_REPLACE);
    }

    public boolean isDarkTheme() {
        SQLiteDatabase db = getReadableDatabase();
        try (Cursor c = db.rawQuery("SELECT setting_value FROM app_settings WHERE setting_key = 'is_dark_theme'", null)) {
            if (c.moveToFirst()) {
                return "1".equals(c.getString(0));
            }
        }
        return false;
    }

    //Офлайн расписания

    public void replaceScheduleCache(String university, String groupName, List<ScheduleItem> items) {
        SQLiteDatabase db = getWritableDatabase();
        long now = System.currentTimeMillis();
        db.beginTransaction();
        try {
            db.delete("schedule_cache", "university = ? AND group_name = ?", new String[]{university, groupName});
            for (ScheduleItem s : items) {
                ContentValues cv = new ContentValues();
                cv.put("id", s.id);
                cv.put("university", s.university);
                cv.put("faculty", s.faculty);
                cv.put("group_name", s.groupName);
                cv.put("day_of_week", s.dayOfWeek);
                cv.put("pair_number", s.pairNumber);
                cv.put("start_time", s.startTime);
                cv.put("end_time", s.endTime);
                cv.put("subject", s.subject);
                cv.put("teacher_name", s.teacherName);
                cv.put("room", s.room);
                cv.put("lesson_type", s.lessonType);
                cv.put("week_type", s.weekType);
                cv.put("cached_at", now);
                db.insert("schedule_cache", null, cv);
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    public List<ScheduleItem> getCachedSchedule(String university, String groupName, String weekType) {
        List<ScheduleItem> list = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();

        String sql = "SELECT id, university, faculty, group_name, day_of_week, pair_number, start_time, end_time, " +
                "subject, teacher_name, room, lesson_type, week_type " +
                "FROM schedule_cache WHERE university = ? AND group_name = ?";
        List<String> args = new ArrayList<>();
        args.add(university);
        args.add(groupName);

        if ("odd".equals(weekType) || "even".equals(weekType)) {
            sql += " AND (week_type = ? OR week_type = 'all')";
            args.add(weekType);
        }
        sql += " ORDER BY day_of_week ASC, pair_number ASC, start_time ASC";

        try (Cursor c = db.rawQuery(sql, args.toArray(new String[0]))) {
            while (c.moveToNext()) {
                ScheduleItem s = new ScheduleItem();
                s.id = c.getInt(0);
                s.university = c.getString(1);
                s.faculty = c.getString(2);
                s.groupName = c.getString(3);
                s.dayOfWeek = c.getInt(4);
                s.pairNumber = c.getInt(5);
                s.startTime = c.getString(6);
                s.endTime = c.getString(7);
                s.subject = c.getString(8);
                s.teacherName = c.getString(9);
                s.room = c.getString(10);
                s.lessonType = c.getString(11);
                s.weekType = c.getString(12);
                list.add(s);
            }
        }
        return list;
    }

    public List<String[]> getCachedUniversityGroups() {
        List<String[]> pairs = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        try (Cursor c = db.rawQuery("SELECT DISTINCT university, group_name FROM schedule_cache ORDER BY university ASC, group_name ASC", null)) {
            while (c.moveToNext()) {
                pairs.add(new String[]{c.getString(0), c.getString(1)});
            }
        }
        return pairs;
    }
}