package com.unihelper.app.data.model;

import org.json.JSONObject;

public class ReportItem {
    public int id;
    public int reporterId;
    public String reporterName;
    public String targetType;
    public int targetId;
    public String targetSummary;
    public String reason;
    public String comment;
    public String status;
    public String adminNote;
    public String createdAt;

    public static ReportItem fromJson(JSONObject obj) {
        ReportItem r = new ReportItem();
        r.id = obj.optInt("id", 0);
        r.reporterId = obj.optInt("reporter_id", 0);
        r.reporterName = obj.optString("reporter_name", "");
        r.targetType = obj.optString("target_type", "");
        r.targetId = obj.optInt("target_id", 0);
        r.targetSummary = obj.optString("target_summary", "");
        r.reason = obj.optString("reason", "");
        r.comment = obj.optString("comment", "");
        r.status = obj.optString("status", "pending");
        r.adminNote = obj.isNull("admin_note") ? "" : obj.optString("admin_note", "");
        r.createdAt = obj.optString("created_at", "");
        return r;
    }
}