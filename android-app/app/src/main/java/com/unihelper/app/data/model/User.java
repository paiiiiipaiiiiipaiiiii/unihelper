package com.unihelper.app.data.model;

import org.json.JSONObject;

public class User {
    public int id;
    public String fullName;
    public String university;
    public String faculty;
    public String groupName;
    public int course;
    public String email;
    public String role;

    public boolean isAdmin() {
        return "admin".equalsIgnoreCase(role);
    }

    public static User fromJson(JSONObject obj) {
        User u = new User();
        u.id = obj.optInt("id", 0);
        u.fullName = obj.optString("full_name", "");
        u.university = obj.optString("university", "");
        u.faculty = obj.optString("faculty", "");
        u.groupName = obj.optString("group_name", "");
        u.course = obj.optInt("course", 1);
        u.email = obj.optString("email", "");
        u.role = obj.optString("role", "student");
        return u;
    }
}