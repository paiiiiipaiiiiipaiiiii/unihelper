package com.unihelper.app.data.remote;

import android.content.ContentResolver;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.OpenableColumns;

import com.unihelper.app.data.local.AppDatabaseHelper;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class ApiClient {

    public interface ApiCallback {
        void onSuccess(JSONObject json);
        void onError(String message);
    }

    public interface FileDownloadCallback {
        void onSuccess(File savedFile);
        void onError(String message);
    }

    private static final MediaType JSON_MEDIA = MediaType.get("application/json; charset=utf-8");

    private final Context appContext;
    private final OkHttpClient client;
    private final ExecutorService executor = Executors.newCachedThreadPool();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    public ApiClient(Context context) {
        this.appContext = context.getApplicationContext();
        this.client = new OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .writeTimeout(30, TimeUnit.SECONDS)
                .build();
    }

    public void get(String endpoint, Map<String, String> queryParams, ApiCallback callback) {
        String url = buildUrl(endpoint, queryParams);
        Request.Builder builder = new Request.Builder().url(url).get();
        executeRequest(builder, callback);
    }

    public void postJson(String endpoint, JSONObject body, ApiCallback callback) {
        RequestBody requestBody = RequestBody.create(body.toString(), JSON_MEDIA);
        Request.Builder builder = new Request.Builder()
                .url(ApiConfig.BASE_URL + endpoint)
                .post(requestBody);
        executeRequest(builder, callback);
    }

    public void putJson(String endpoint, JSONObject body, ApiCallback callback) {
        RequestBody requestBody = RequestBody.create(body.toString(), JSON_MEDIA);
        Request.Builder builder = new Request.Builder()
                .url(ApiConfig.BASE_URL + endpoint)
                .put(requestBody);
        executeRequest(builder, callback);
    }

    public void delete(String endpoint, Map<String, String> queryParams, ApiCallback callback) {
        String url = buildUrl(endpoint, queryParams);
        Request.Builder builder = new Request.Builder().url(url).delete();
        executeRequest(builder, callback);
    }

    public void uploadMaterial(
            String title,
            String description,
            String materialAuthor,
            String university,
            String direction,
            Uri fileUri,
            ApiCallback callback
    ) {
        executor.execute(() -> {
            try {
                ContentResolver cr = appContext.getContentResolver();
                String fileName = resolveFileName(cr, fileUri);
                String mimeType = cr.getType(fileUri);
                if (mimeType == null) mimeType = "application/octet-stream";

                byte[] bytes;
                try (InputStream is = cr.openInputStream(fileUri);
                     ByteArrayOutputStream buffer = new ByteArrayOutputStream()) {
                    if (is == null) {
                        postError(callback, "Не удалось прочитать выбранный файл.");
                        return;
                    }
                    byte[] chunk = new byte[8192];
                    int read;
                    while ((read = is.read(chunk)) != -1) {
                        buffer.write(chunk, 0, read);
                        if (buffer.size() > 20 * 1024 * 1024) {
                            postError(callback, "Файл превышает ограничение в 20 МБ.");
                            return;
                        }
                    }
                    bytes = buffer.toByteArray();
                }

                RequestBody fileBody = RequestBody.create(bytes, MediaType.parse(mimeType));
                MultipartBody multipartBody = new MultipartBody.Builder()
                        .setType(MultipartBody.FORM)
                        .addFormDataPart("title", title)
                        .addFormDataPart("description", description)
                        .addFormDataPart("material_author", materialAuthor)
                        .addFormDataPart("university", university)
                        .addFormDataPart("direction", direction)
                        .addFormDataPart("file", fileName, fileBody)
                        .build();

                Request.Builder builder = new Request.Builder()
                        .url(ApiConfig.BASE_URL + "/api/materials.php")
                        .post(multipartBody);

                attachAuthHeader(builder);
                runSync(builder.build(), callback);
            } catch (Exception e) {
                postError(callback, "Ошибка загрузки: " + e.getMessage());
            }
        });
    }

    public void downloadFile(String relativeUrl, String fileName, FileDownloadCallback callback) {
        executor.execute(() -> {
            Request.Builder builder = new Request.Builder()
                    .url(ApiConfig.BASE_URL + relativeUrl)
                    .get();
            attachAuthHeader(builder);

            try (Response response = client.newCall(builder.build()).execute()) {
                if (!response.isSuccessful() || response.body() == null) {
                    mainHandler.post(() -> callback.onError("Ошибка скачивания (HTTP " + response.code() + ")"));
                    return;
                }
                File dir = appContext.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
                if (dir == null) dir = appContext.getFilesDir();
                File outFile = new File(dir, fileName);

                try (InputStream is = response.body().byteStream();
                     FileOutputStream fos = new FileOutputStream(outFile)) {
                    byte[] buf = new byte[8192];
                    int len;
                    while ((len = is.read(buf)) != -1) {
                        fos.write(buf, 0, len);
                    }
                }
                mainHandler.post(() -> callback.onSuccess(outFile));
            } catch (Exception e) {
                mainHandler.post(() -> callback.onError("Ошибка сети: " + e.getMessage()));
            }
        });
    }

    private void executeRequest(Request.Builder builder, ApiCallback callback) {
        executor.execute(() -> {
            attachAuthHeader(builder);
            runSync(builder.build(), callback);
        });
    }

    private void runSync(Request request, ApiCallback callback) {
        try (Response response = client.newCall(request).execute()) {
            String raw = response.body() != null ? response.body().string() : "{}";
            JSONObject json = new JSONObject(raw);
            if (response.isSuccessful() && json.optBoolean("success", true)) {
                mainHandler.post(() -> callback.onSuccess(json));
            } else {
                String err = json.optString("error", "Ошибка сервера (" + response.code() + ")");
                postError(callback, err);
            }
        } catch (Exception e) {
            postError(callback, "Нет связи с сервером: " + e.getMessage());
        }
    }

    private void attachAuthHeader(Request.Builder builder) {
        String token = AppDatabaseHelper.getInstance(appContext).getToken();
        if (token != null && !token.isEmpty()) {
            builder.addHeader("Authorization", "Bearer " + token);
        }
    }

    private void postError(ApiCallback callback, String msg) {
        mainHandler.post(() -> callback.onError(msg));
    }

    private String buildUrl(String endpoint, Map<String, String> params) {
        StringBuilder sb = new StringBuilder(ApiConfig.BASE_URL).append(endpoint);
        if (params != null && !params.isEmpty()) {
            sb.append("?");
            boolean first = true;
            for (Map.Entry<String, String> entry : params.entrySet()) {
                if (entry.getValue() == null || entry.getValue().isEmpty()) continue;
                if (!first) sb.append("&");
                first = false;
                sb.append(URLEncoder.encode(entry.getKey(), StandardCharsets.UTF_8))
                        .append("=")
                        .append(URLEncoder.encode(entry.getValue(), StandardCharsets.UTF_8));
            }
        }
        return sb.toString();
    }

    private String resolveFileName(ContentResolver cr, Uri uri) {
        try (Cursor c = cr.query(uri, null, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                int idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (idx >= 0) return c.getString(idx);
            }
        }
        return "material_file.pdf";
    }
}