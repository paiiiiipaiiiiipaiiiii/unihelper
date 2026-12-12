package com.unihelper.app.data.model;

import org.json.JSONObject;

public class ScheduleItem {
    public int id;
    public String university;
    public String faculty;
    public String groupName;
    public int dayOfWeek;
    public int pairNumber;
    public String startTime;
    public String endTime;
    public String subject;
    public String teacherName;
    public String room;
    public String lessonType;
    public String weekType;

    public static ScheduleItem fromJson(JSONObject obj) {
        ScheduleItem s = new ScheduleItem();
        s.id = obj.optInt("id", 0);
        s.university = obj.optString("university", "");
        s.faculty = obj.optString("faculty", "");
        s.groupName = obj.optString("group_name", "");
        s.dayOfWeek = obj.optInt("day_of_week", 1);
        s.pairNumber = obj.optInt("pair_number", 1);
        s.startTime = obj.optString("start_time", "");
        s.endTime = obj.optString("end_time", "");
        s.subject = obj.optString("subject", "");
        s.teacherName = obj.optString("teacher_name", "");
        s.room = obj.optString("room", "");
        s.lessonType = obj.optString("lesson_type", "lecture");
        s.weekType = obj.optString("week_type", "all");
        return s;
    }

    public String getDayTitle() {
        switch (dayOfWeek) {
            case 1: return "Понедельник";
            case 2: return "Вторник";
            case 3: return "Среда";
            case 4: return "Четверг";
            case 5: return "Пятница";
            case 6: return "Суббота";
            case 7: return "Воскресенье";
            default: return "День " + dayOfWeek;
        }
    }
}