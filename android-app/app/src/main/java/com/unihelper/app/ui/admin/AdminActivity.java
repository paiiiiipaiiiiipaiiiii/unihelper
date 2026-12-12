package com.unihelper.app.ui.admin;

import android.app.AlertDialog;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.unihelper.app.R;
import com.unihelper.app.data.model.ReportItem;
import com.unihelper.app.data.remote.ApiClient;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class AdminActivity extends AppCompatActivity {

    private ApiClient apiClient;
    private ReportsAdapter adapter;
    private Spinner spinnerStatus;
    private final String[] statuses = {"pending", "resolved", "rejected"};

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin);
        apiClient = new ApiClient(this);

        spinnerStatus = findViewById(R.id.spinnerReportStatus);
        spinnerStatus.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, statuses));

        RecyclerView rv = findViewById(R.id.rvReports);
        rv.setLayoutManager(new LinearLayoutManager(this));
        adapter = new ReportsAdapter(this::showModerateDialog);
        rv.setAdapter(adapter);

        findViewById(R.id.btnRefreshReports).setOnClickListener(v -> loadReports());
        findViewById(R.id.btnAdminAddSchedule).setOnClickListener(v -> showAddScheduleDialog());
        findViewById(R.id.btnAdminDelSchedule).setOnClickListener(v -> showDeleteScheduleDialog());

        loadReports();
    }

    private void loadReports() {
        Map<String, String> params = new HashMap<>();
        params.put("status", statuses[spinnerStatus.getSelectedItemPosition()]);
        apiClient.get("/api/admin_moderation.php", params, new ApiClient.ApiCallback() {
            @Override
            public void onSuccess(JSONObject json) {
                List<ReportItem> list = new ArrayList<>();
                JSONArray arr = json.optJSONArray("items");
                if (arr != null) {
                    for (int i = 0; i < arr.length(); i++) {
                        list.add(ReportItem.fromJson(arr.optJSONObject(i)));
                    }
                }
                adapter.setItems(list);
            }

            @Override
            public void onError(String message) {
                Toast.makeText(AdminActivity.this, message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void showModerateDialog(ReportItem item) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(40, 20, 40, 10);

        String[] actionLabels = {
                "Решить (без удаления)",
                "Удалить материал",
                "Заблокировать пользователя",
                "Отклонить жалобу"
        };
        String[] actionCodes = {"resolve_only", "resolve_delete_material", "resolve_block_user", "reject"};

        Spinner spAction = new Spinner(this);
        spAction.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, actionLabels));

        EditText etNote = new EditText(this);
        etNote.setHint("Комментарий администратора");
        box.addView(spAction);
        box.addView(etNote);

        new AlertDialog.Builder(this)
                .setTitle("Модерация жалобы #" + item.id)
                .setView(box)
                .setPositiveButton("Применить", (d, w) -> {
                    try {
                        JSONObject body = new JSONObject();
                        body.put("report_id", item.id);
                        body.put("action", actionCodes[spAction.getSelectedItemPosition()]);
                        body.put("admin_note", etNote.getText().toString().trim());

                        apiClient.postJson("/api/admin_moderation.php", body, new ApiClient.ApiCallback() {
                            @Override
                            public void onSuccess(JSONObject json) {
                                Toast.makeText(AdminActivity.this, "Решение применено.", Toast.LENGTH_SHORT).show();
                                loadReports();
                            }

                            @Override
                            public void onError(String message) {
                                Toast.makeText(AdminActivity.this, message, Toast.LENGTH_SHORT).show();
                            }
                        });
                    } catch (Exception ignored) {}
                })
                .setNegativeButton("Отмена", null)
                .show();
    }

    private void showAddScheduleDialog() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(36, 16, 36, 8);

        EditText etUniv = new EditText(this); etUniv.setHint("Университет/колледж");
        EditText etFac = new EditText(this); etFac.setHint("Факультет");
        EditText etGroup = new EditText(this); etGroup.setHint("Группа");
        EditText etDay = new EditText(this); etDay.setHint("День недели (1-7)");
        EditText etPair = new EditText(this); etPair.setHint("Номер пары (1-8)");
        EditText etStart = new EditText(this); etStart.setHint("Начало (09:00)");
        EditText etEnd = new EditText(this); etEnd.setHint("Конец (10:35)");
        EditText etSubj = new EditText(this); etSubj.setHint("Предмет");
        EditText etTeach = new EditText(this); etTeach.setHint("Преподаватель");
        EditText etRoom = new EditText(this); etRoom.setHint("Аудитория");

        box.addView(etUniv); box.addView(etFac); box.addView(etGroup);
        box.addView(etDay); box.addView(etPair); box.addView(etStart);
        box.addView(etEnd); box.addView(etSubj); box.addView(etTeach); box.addView(etRoom);

        new AlertDialog.Builder(this)
                .setTitle("Добавить пару в расписание")
                .setView(box)
                .setPositiveButton("Сохранить", (d, w) -> {
                    try {
                        JSONObject body = new JSONObject();
                        body.put("university", etUniv.getText().toString().trim());
                        body.put("faculty", etFac.getText().toString().trim());
                        body.put("group_name", etGroup.getText().toString().trim());
                        body.put("day_of_week", Integer.parseInt(etDay.getText().toString().trim()));
                        body.put("pair_number", Integer.parseInt(etPair.getText().toString().trim()));
                        body.put("start_time", etStart.getText().toString().trim());
                        body.put("end_time", etEnd.getText().toString().trim());
                        body.put("subject", etSubj.getText().toString().trim());
                        body.put("teacher_name", etTeach.getText().toString().trim());
                        body.put("room", etRoom.getText().toString().trim());
                        body.put("lesson_type", "lecture");
                        body.put("week_type", "all");

                        apiClient.postJson("/api/admin_schedule.php", body, new ApiClient.ApiCallback() {
                            @Override
                            public void onSuccess(JSONObject json) {
                                Toast.makeText(AdminActivity.this, "Занятие добавлено!", Toast.LENGTH_SHORT).show();
                            }

                            @Override
                            public void onError(String message) {
                                Toast.makeText(AdminActivity.this, message, Toast.LENGTH_LONG).show();
                            }
                        });
                    } catch (Exception e) {
                        Toast.makeText(this, "Проверьте числовые поля.", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Отмена", null)
                .show();
    }

    private void showDeleteScheduleDialog() {
        EditText etId = new EditText(this);
        etId.setHint("ID записи расписания");
        new AlertDialog.Builder(this)
                .setTitle("Удалить занятие")
                .setView(etId)
                .setPositiveButton("Удалить", (d, w) -> {
                    Map<String, String> params = new HashMap<>();
                    params.put("id", etId.getText().toString().trim());
                    apiClient.delete("/api/admin_schedule.php", params, new ApiClient.ApiCallback() {
                        @Override
                        public void onSuccess(JSONObject json) {
                            Toast.makeText(AdminActivity.this, "Удалено.", Toast.LENGTH_SHORT).show();
                        }

                        @Override
                        public void onError(String message) {
                            Toast.makeText(AdminActivity.this, message, Toast.LENGTH_SHORT).show();
                        }
                    });
                })
                .setNegativeButton("Отмена", null)
                .show();
    }
}