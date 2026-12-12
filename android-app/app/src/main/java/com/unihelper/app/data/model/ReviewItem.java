package com.unihelper.app.data.model;

import org.json.JSONObject;

public class ReviewItem {
    public int id;
    public int userId;
    public String authorName;
    public String targetType;
    public String university;
    public String teacherName;
    public int rating;
    public String comment;
    public String createdAt;

    public static ReviewItem fromJson(JSONObject obj) {
        ReviewItem r = new ReviewItem();
        r.id = obj.optInt("id", 0);
        r.userId = obj.optInt("user_id", 0);
        r.authorName = obj.optString("author_name", "");
        r.targetType = obj.optString("target_type", "university");
        r.university = obj.optString("university", "");
        r.teacherName = obj.isNull("teacher_name") ? "" : obj.optString("teacher_name", "");
        r.rating = obj.optInt("rating", 5);
        r.comment = obj.optString("comment", "");
        r.createdAt = obj.optString("created_at", "");
        return r;
    }
}