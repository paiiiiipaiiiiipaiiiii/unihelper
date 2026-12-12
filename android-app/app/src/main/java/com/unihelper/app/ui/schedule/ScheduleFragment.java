package com.unihelper.app.ui.schedule;

import android.app.AlertDialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.unihelper.app.R;
import com.unihelper.app.data.local.AppDatabaseHelper;
import com.unihelper.app.data.model.ScheduleItem;
import com.unihelper.app.data.model.User;
import com.unihelper.app.data.remote.ApiClient;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

public class ScheduleFragment extends Fragment {

    private AppDatabaseHelper dbHelper;
    private ApiClient apiClient;
    private ScheduleAdapter adapter;
    private TextView tvHeader, tvOfflineBanner;
    private Spinner spinnerWeekType;
    private String selectedUniversity = "";
    private String selectedGroup = "";
    private String selectedWeekType = "all";

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_schedule, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        dbHelper = AppDatabaseHelper.getInstance(requireContext());
        apiClient = new ApiClient(requireContext());

        tvHeader = view.findViewById(R.id.tvScheduleHeader);
        tvOfflineBanner = view.findViewById(R.id.tvOfflineBanner);
        spinnerWeekType = view.findViewById(R.id.spinnerWeekType);

        RecyclerView rv = view.findViewById(R.id.rvSchedule);
        rv.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new ScheduleAdapter();
        rv.setAdapter(adapter);

        User user = dbHelper.getSavedUser();
        if (user != null) {
            selectedUniversity = user.university;
            selectedGroup = user.groupName;
        }

        String[] weekLabels = {"Все недели", "Нечётная неделя (odd)", "Чётная неделя (even)"};
        String[] weekCodes = {"all", "odd", "even"};
        spinnerWeekType.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_dropdown_item, weekLabels));
        spinnerWeekType.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View v, int position, long id) {
                selectedWeekType = weekCodes[position];
                loadSchedule();
            }
            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });

        view.findViewById(R.id.btnMyGroup).setOnClickListener(v -> {
            User current = dbHelper.getSavedUser();
            if (current != null) {
                selectedUniversity = current.university;
                selectedGroup = current.groupName;
                loadSchedule();
            }
        });

        view.findViewById(R.id.btnSelectGroup).setOnClickListener(v -> openGroupPicker());
        loadSchedule();
    }

    private void loadSchedule() {
        if (selectedUniversity.isEmpty() || selectedGroup.isEmpty()) return;
        tvHeader.setText(selectedUniversity + " • " + selectedGroup);

        Map<String, String> params = new HashMap<>();
        params.put("university", selectedUniversity);
        params.put("group_name", selectedGroup);
        if (!"all".equals(selectedWeekType)) {
            params.put("week_type", selectedWeekType);
        }

        apiClient.get("/api/schedule.php", params, new ApiClient.ApiCallback() {
            @Override
            public void onSuccess(JSONObject json) {
                tvOfflineBanner.setVisibility(View.GONE);
                List<ScheduleItem> items = new ArrayList<>();
                JSONArray arr = json.optJSONArray("items");
                if (arr != null) {
                    for (int i = 0; i < arr.length(); i++) {
                        items.add(ScheduleItem.fromJson(arr.optJSONObject(i)));
                    }
                }
                if ("all".equals(selectedWeekType)) {
                    dbHelper.replaceScheduleCache(selectedUniversity, selectedGroup, items);
                }
                adapter.setItems(items);
            }

            @Override
            public void onError(String message) {
                List<ScheduleItem> cached = dbHelper.getCachedSchedule(selectedUniversity, selectedGroup, selectedWeekType);
                adapter.setItems(cached);
                tvOfflineBanner.setVisibility(View.VISIBLE);
                if (cached.isEmpty()) {
                    Toast.makeText(requireContext(), "Оффлайн-кэш для этой группы пуст.", Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    private void openGroupPicker() {
        Map<String, String> params = new HashMap<>();
        params.put("mode", "filters");
        apiClient.get("/api/schedule.php", params, new ApiClient.ApiCallback() {
            @Override
            public void onSuccess(JSONObject json) {
                JSONObject univObj = json.optJSONObject("universities");
                List<String> labels = new ArrayList<>();
                List<String[]> values = new ArrayList<>();
                if (univObj != null) {
                    Iterator<String> keys = univObj.keys();
                    while (keys.hasNext()) {
                        String univ = keys.next();
                        JSONArray groups = univObj.optJSONArray(univ);
                        if (groups != null) {
                            for (int i = 0; i < groups.length(); i++) {
                                JSONObject g = groups.optJSONObject(i);
                                String grp = g.optString("group_name");
                                labels.add(univ + " — " + grp);
                                values.add(new String[]{univ, grp});
                            }
                        }
                    }
                }
                if (labels.isEmpty()) {
                    showManualGroupDialog();
                    return;
                }
                new AlertDialog.Builder(requireContext())
                        .setTitle("Выберите вуз и группу")
                        .setItems(labels.toArray(new String[0]), (d, which) -> {
                            selectedUniversity = values.get(which)[0];
                            selectedGroup = values.get(which)[1];
                            loadSchedule();
                        })
                        .setNeutralButton("Ввести вручную", (d, w) -> showManualGroupDialog())
                        .show();
            }

            @Override
            public void onError(String message) {
                List<String[]> cachedGroups = dbHelper.getCachedUniversityGroups();
                if (cachedGroups.isEmpty()) {
                    showManualGroupDialog();
                    return;
                }
                String[] labels = new String[cachedGroups.size()];
                for (int i = 0; i < cachedGroups.size(); i++) {
                    labels[i] = cachedGroups.get(i)[0] + " — " + cachedGroups.get(i)[1];
                }
                new AlertDialog.Builder(requireContext())
                        .setTitle("Кэшированные группы (оффлайн)")
                        .setItems(labels, (d, which) -> {
                            selectedUniversity = cachedGroups.get(which)[0];
                            selectedGroup = cachedGroups.get(which)[1];
                            loadSchedule();
                        })
                        .show();
            }
        });
    }

    private void showManualGroupDialog() {
        LinearLayout layout = new LinearLayout(requireContext());
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(40, 20, 40, 10);
        EditText etU = new EditText(requireContext());
        etU.setHint("Университет/колледж");
        etU.setText(selectedUniversity);
        EditText etG = new EditText(requireContext());
        etG.setHint("Группа");
        etG.setText(selectedGroup);
        layout.addView(etU);
        layout.addView(etG);

        new AlertDialog.Builder(requireContext())
                .setTitle("Поиск расписания группы")
                .setView(layout)
                .setPositiveButton("Открыть", (d, w) -> {
                    selectedUniversity = etU.getText().toString().trim();
                    selectedGroup = etG.getText().toString().trim();
                    loadSchedule();
                })
                .setNegativeButton("Отмена", null)
                .show();
    }
}