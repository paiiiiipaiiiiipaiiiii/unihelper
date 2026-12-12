package com.unihelper.app.data.model;

import org.json.JSONObject;

public class MaterialItem {
    public int id;
    public String title;
    public String description;
    public String materialAuthor;
    public int uploaderId;
    public String uploaderName;
    public String university;
    public String direction;
    public String fileType;
    public String originalFilename;
    public long fileSize;
    public double avgRating;
    public int ratingsCount;
    public Integer myRating;
    public String downloadUrl;
    public String createdAt;

    public static MaterialItem fromJson(JSONObject obj) {
        MaterialItem m = new MaterialItem();
        m.id = obj.optInt("id", 0);
        m.title = obj.optString("title", "");
        m.description = obj.optString("description", "");
        m.materialAuthor = obj.optString("material_author", "");
        m.uploaderId = obj.optInt("uploader_id", 0);
        m.uploaderName = obj.optString("uploader_name", "");
        m.university = obj.optString("university", "");
        m.direction = obj.optString("direction", "");
        m.fileType = obj.optString("file_type", "");
        m.originalFilename = obj.optString("original_filename", "");
        m.fileSize = obj.optLong("file_size", 0);
        m.avgRating = obj.optDouble("avg_rating", 0.0);
        m.ratingsCount = obj.optInt("ratings_count", 0);
        m.myRating = obj.isNull("my_rating") ? null : obj.optInt("my_rating");
        m.downloadUrl = obj.optString("download_url", "");
        m.createdAt = obj.optString("created_at", "");
        return m;
    }
}