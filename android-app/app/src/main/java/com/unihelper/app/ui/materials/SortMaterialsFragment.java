package com.unihelper.app.ui.materials;

import android.app.AlertDialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Spinner;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.unihelper.app.R;
import com.unihelper.app.data.model.MaterialGroup;
import com.unihelper.app.data.model.MaterialItem;
import com.unihelper.app.data.remote.ApiClient;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class SortMaterialsFragment extends Fragment {

    private ApiClient apiClient;
    private SortedMaterialsAdapter adapter;
    private Spinner spinnerGroupBy, spinnerSortBy;

    private final String[] groupCodes = {"direction", "university", "none"};
    private final String[] sortCodes = {"rating", "date", "title"};

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_sort_materials, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        apiClient = new ApiClient(requireContext());
        spinnerGroupBy = view.findViewById(R.id.spinnerGroupBy);
        spinnerSortBy = view.findViewById(R.id.spinnerSortBy);

        String[] groupLabels = {"По темам/направлениям", "По вузам/колледжам", "Без группировки"};
        String[] sortLabels = {"По рейтингу", "По дате", "По названию"};
        spinnerGroupBy.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_dropdown_item, groupLabels));
        spinnerSortBy.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_dropdown_item, sortLabels));

        RecyclerView rv = view.findViewById(R.id.rvSortedMaterials);
        rv.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new SortedMaterialsAdapter(new MaterialsAdapter.MaterialListener() {
            @Override
            public void onDownload(MaterialItem item) {
                apiClient.downloadFile(item.downloadUrl, item.originalFilename, new ApiClient.FileDownloadCallback() {
                    @Override
                    public void onSuccess(java.io.File savedFile) {
                        Toast.makeText(requireContext(), "Сохранено: " + savedFile.getName(), Toast.LENGTH_SHORT).show();
                    }

                    @Override
                    public void onError(String message) {
                        Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
                    }
                });
            }

            @Override
            public void onRate(MaterialItem item) {
                String[] stars = {"1", "2", "3", "4", "5"};
                new AlertDialog.Builder(requireContext())
                        .setTitle("Оценить материал")
                        .setItems(stars, (d, which) -> {
                            try {
                                JSONObject b = new JSONObject();
                                b.put("material_id", item.id);
                                b.put("rating", which + 1);
                                apiClient.postJson("/api/rate_material.php", b, new ApiClient.ApiCallback() {
                                    @Override public void onSuccess(JSONObject json) { loadSorted(); }
                                    @Override public void onError(String message) { Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show(); }
                                });
                            } catch (Exception ignored) {}
                        }).show();
            }

            @Override
            public void onReport(MaterialItem item) {
                Toast.makeText(requireContext(), "Отправьте жалобу со вкладки Материалы.", Toast.LENGTH_SHORT).show();
            }
        });
        rv.setAdapter(adapter);

        view.findViewById(R.id.btnApplySort).setOnClickListener(v -> loadSorted());
        loadSorted();
    }

    private void loadSorted() {
        String groupBy = groupCodes[spinnerGroupBy.getSelectedItemPosition()];
        String sortBy = sortCodes[spinnerSortBy.getSelectedItemPosition()];

        Map<String, String> params = new HashMap<>();
        params.put("group_by", groupBy);
        params.put("sort_by", sortBy);
        params.put("order", "title".equals(sortBy) ? "ASC" : "DESC");

        apiClient.get("/api/sort_materials.php", params, new ApiClient.ApiCallback() {
            @Override
            public void onSuccess(JSONObject json) {
                List<MaterialGroup> groups = new ArrayList<>();
                JSONArray gArr = json.optJSONArray("groups");
                if (gArr != null) {
                    for (int i = 0; i < gArr.length(); i++) {
                        JSONObject gObj = gArr.optJSONObject(i);
                        MaterialGroup g = new MaterialGroup();
                        g.groupName = gObj.optString("group_name");
                        g.count = gObj.optInt("count");
                        JSONArray itemsArr = gObj.optJSONArray("items");
                        if (itemsArr != null) {
                            for (int j = 0; j < itemsArr.length(); j++) {
                                g.items.add(MaterialItem.fromJson(itemsArr.optJSONObject(j)));
                            }
                        }
                        groups.add(g);
                    }
                }

                List<MaterialItem> flat = new ArrayList<>();
                JSONArray fArr = json.optJSONArray("items");
                if (fArr != null) {
                    for (int i = 0; i < fArr.length(); i++) {
                        flat.add(MaterialItem.fromJson(fArr.optJSONObject(i)));
                    }
                }
                adapter.setGroupedData(groups, flat);
            }

            @Override
            public void onError(String message) {
                Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
            }
        });
    }
}