package com.unihelper.app.ui.materials;

import android.app.AlertDialog;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.unihelper.app.R;
import com.unihelper.app.data.local.AppDatabaseHelper;
import com.unihelper.app.data.model.MaterialItem;
import com.unihelper.app.data.model.User;
import com.unihelper.app.data.remote.ApiClient;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class MaterialsFragment extends Fragment {

    private ApiClient apiClient;
    private MaterialsAdapter adapter;
    private EditText etSearch, etFilterUniv, etFilterDir;
    private Spinner spinnerFileType;
    private Uri pendingFileUri;
    private TextView tvPickedFile;

    private final ActivityResultLauncher<String[]> filePickerLauncher =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri != null) {
                    pendingFileUri = uri;
                    if (tvPickedFile != null) {
                        tvPickedFile.setText("Выбран файл: " + uri.getLastPathSegment());
                    }
                }
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_materials, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        apiClient = new ApiClient(requireContext());
        etSearch = view.findViewById(R.id.etSearchQuery);
        etFilterUniv = view.findViewById(R.id.etFilterUniv);
        etFilterDir = view.findViewById(R.id.etFilterDir);
        spinnerFileType = view.findViewById(R.id.spinnerFileType);

        String[] types = {"Все форматы", "pdf", "docx", "pptx", "zip"};
        spinnerFileType.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_dropdown_item, types));

        RecyclerView rv = view.findViewById(R.id.rvMaterials);
        rv.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new MaterialsAdapter(new MaterialsAdapter.MaterialListener() {
            @Override
            public void onDownload(MaterialItem item) {
                apiClient.downloadFile(item.downloadUrl, item.originalFilename, new ApiClient.FileDownloadCallback() {
                    @Override
                    public void onSuccess(java.io.File savedFile) {
                        Toast.makeText(requireContext(), "Сохранено: " + savedFile.getAbsolutePath(), Toast.LENGTH_LONG).show();
                    }

                    @Override
                    public void onError(String message) {
                        Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
                    }
                });
            }

            @Override
            public void onRate(MaterialItem item) {
                showRateDialog(item);
            }

            @Override
            public void onReport(MaterialItem item) {
                showReportDialog(item);
            }
        });
        rv.setAdapter(adapter);

        view.findViewById(R.id.btnSearchMaterials).setOnClickListener(v -> loadMaterials());
        view.findViewById(R.id.fabUploadMaterial).setOnClickListener(v -> showUploadDialog());

        loadMaterials();
    }

    private void loadMaterials() {
        Map<String, String> params = new HashMap<>();
        params.put("q", etSearch.getText().toString().trim());
        params.put("university", etFilterUniv.getText().toString().trim());
        params.put("direction", etFilterDir.getText().toString().trim());
        int typePos = spinnerFileType.getSelectedItemPosition();
        if (typePos > 0) {
            params.put("file_type", spinnerFileType.getSelectedItem().toString());
        }

        apiClient.get("/api/materials.php", params, new ApiClient.ApiCallback() {
            @Override
            public void onSuccess(JSONObject json) {
                List<MaterialItem> list = new ArrayList<>();
                JSONArray arr = json.optJSONArray("items");
                if (arr != null) {
                    for (int i = 0; i < arr.length(); i++) {
                        list.add(MaterialItem.fromJson(arr.optJSONObject(i)));
                    }
                }
                adapter.setItems(list);
            }

            @Override
            public void onError(String message) {
                Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void showUploadDialog() {
        pendingFileUri = null;
        User u = AppDatabaseHelper.getInstance(requireContext()).getSavedUser();

        LinearLayout box = new LinearLayout(requireContext());
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(40, 20, 40, 10);

        EditText etTitle = new EditText(requireContext());
        etTitle.setHint("Название материала");
        EditText etDesc = new EditText(requireContext());
        etDesc.setHint("Описание");
        EditText etAuthor = new EditText(requireContext());
        etAuthor.setHint("Автор материала");
        EditText etUniv = new EditText(requireContext());
        etUniv.setHint("Университет/колледж");
        if (u != null) etUniv.setText(u.university);
        EditText etDir = new EditText(requireContext());
        etDir.setHint("Направление / тема");

        Button btnPick = new Button(requireContext());
        btnPick.setText("Выбрать файл (PDF, DOCX, PPTX, ZIP)");
        tvPickedFile = new TextView(requireContext());
        tvPickedFile.setText("Файл не выбран");

        btnPick.setOnClickListener(v -> filePickerLauncher.launch(new String[]{
                "application/pdf",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                "application/vnd.openxmlformats-officedocument.presentationml.presentation",
                "application/zip"
        }));

        box.addView(etTitle);
        box.addView(etDesc);
        box.addView(etAuthor);
        box.addView(etUniv);
        box.addView(etDir);
        box.addView(btnPick);
        box.addView(tvPickedFile);

        new AlertDialog.Builder(requireContext())
                .setTitle("Загрузка учебного материала")
                .setView(box)
                .setPositiveButton("Загрузить", (d, w) -> {
                    if (pendingFileUri == null) {
                        Toast.makeText(requireContext(), "Выберите файл.", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    apiClient.uploadMaterial(
                            etTitle.getText().toString().trim(),
                            etDesc.getText().toString().trim(),
                            etAuthor.getText().toString().trim(),
                            etUniv.getText().toString().trim(),
                            etDir.getText().toString().trim(),
                            pendingFileUri,
                            new ApiClient.ApiCallback() {
                                @Override
                                public void onSuccess(JSONObject json) {
                                    Toast.makeText(requireContext(), "Материал загружен!", Toast.LENGTH_SHORT).show();
                                    loadMaterials();
                                }

                                @Override
                                public void onError(String message) {
                                    Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show();
                                }
                            }
                    );
                })
                .setNegativeButton("Отмена", null)
                .show();
    }

    private void showRateDialog(MaterialItem item) {
        String[] stars = {"1 — Плохо", "2 — Слабо", "3 — Нормально", "4 — Хорошо", "5 — Отлично"};
        new AlertDialog.Builder(requireContext())
                .setTitle("Оценить: " + item.title)
                .setItems(stars, (d, which) -> {
                    try {
                        JSONObject body = new JSONObject();
                        body.put("material_id", item.id);
                        body.put("rating", which + 1);
                        apiClient.postJson("/api/rate_material.php", body, new ApiClient.ApiCallback() {
                            @Override
                            public void onSuccess(JSONObject json) {
                                Toast.makeText(requireContext(), "Оценка сохранена!", Toast.LENGTH_SHORT).show();
                                loadMaterials();
                            }

                            @Override
                            public void onError(String message) {
                                Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
                            }
                        });
                    } catch (Exception ignored) {}
                })
                .show();
    }

    private void showReportDialog(MaterialItem item) {
        LinearLayout box = new LinearLayout(requireContext());
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(40, 20, 40, 10);

        Spinner spTarget = new Spinner(requireContext());
        String[] targets = {"На учебный материал", "На пользователя (" + item.uploaderName + ")"};
        spTarget.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_dropdown_item, targets));

        Spinner spReason = new Spinner(requireContext());
        String[] reasons = {"spam", "plagiarism", "inappropriate", "wrong_info", "abuse", "other"};
        spReason.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_dropdown_item, reasons));

        EditText etComment = new EditText(requireContext());
        etComment.setHint("Комментарий к жалобе");

        box.addView(spTarget);
        box.addView(spReason);
        box.addView(etComment);

        new AlertDialog.Builder(requireContext())
                .setTitle("Отправить жалобу")
                .setView(box)
                .setPositiveButton("Отправить", (d, w) -> {
                    try {
                        boolean reportUser = spTarget.getSelectedItemPosition() == 1;
                        JSONObject body = new JSONObject();
                        body.put("target_type", reportUser ? "user" : "material");
                        body.put("target_id", reportUser ? item.uploaderId : item.id);
                        body.put("reason", reasons[spReason.getSelectedItemPosition()]);
                        body.put("comment", etComment.getText().toString().trim());

                        apiClient.postJson("/api/reports.php", body, new ApiClient.ApiCallback() {
                            @Override
                            public void onSuccess(JSONObject json) {
                                Toast.makeText(requireContext(), "Жалоба отправлена на модерацию.", Toast.LENGTH_SHORT).show();
                            }

                            @Override
                            public void onError(String message) {
                                Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
                            }
                        });
                    } catch (Exception ignored) {}
                })
                .setNegativeButton("Отмена", null)
                .show();
    }
}