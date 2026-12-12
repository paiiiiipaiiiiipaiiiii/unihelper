package com.unihelper.app.ui.reviews;

import android.app.AlertDialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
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
import com.unihelper.app.data.model.ReviewItem;
import com.unihelper.app.data.model.User;
import com.unihelper.app.data.remote.ApiClient;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class ReviewsFragment extends Fragment {

    private ApiClient apiClient;
    private ReviewsAdapter adapter;
    private Spinner spinnerType;
    private EditText etSearch;
    private TextView tvSummary;
    private final String[] typeCodes = {"", "university", "teacher"};

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_reviews, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        apiClient = new ApiClient(requireContext());
        spinnerType = view.findViewById(R.id.spinnerReviewType);
        etSearch = view.findViewById(R.id.etReviewSearch);
        tvSummary = view.findViewById(R.id.tvReviewSummary);

        String[] labels = {"Все отзывы", "О вузах/колледжах", "О преподавателях"};
        spinnerType.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_dropdown_item, labels));

        RecyclerView rv = view.findViewById(R.id.rvReviews);
        rv.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new ReviewsAdapter();
        rv.setAdapter(adapter);

        view.findViewById(R.id.btnSearchReviews).setOnClickListener(v -> loadReviews());
        view.findViewById(R.id.fabAddReview).setOnClickListener(v -> showAddReviewDialog());
        loadReviews();
    }

    private void loadReviews() {
        Map<String, String> params = new HashMap<>();
        params.put("target_type", typeCodes[spinnerType.getSelectedItemPosition()]);
        params.put("q", etSearch.getText().toString().trim());

        apiClient.get("/api/reviews.php", params, new ApiClient.ApiCallback() {
            @Override
            public void onSuccess(JSONObject json) {
                double avg = json.optDouble("average_rating", 0.0);
                int count = json.optInt("count", 0);
                tvSummary.setText(String.format(Locale.US, "Найдено отзывов: %d • Средний рейтинг: %.2f / 5", count, avg));

                List<ReviewItem> items = new ArrayList<>();
                JSONArray arr = json.optJSONArray("items");
                if (arr != null) {
                    for (int i = 0; i < arr.length(); i++) {
                        items.add(ReviewItem.fromJson(arr.optJSONObject(i)));
                    }
                }
                adapter.setItems(items);
            }

            @Override
            public void onError(String message) {
                Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void showAddReviewDialog() {
        User u = AppDatabaseHelper.getInstance(requireContext()).getSavedUser();
        LinearLayout box = new LinearLayout(requireContext());
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(40, 20, 40, 10);

        Spinner spTarget = new Spinner(requireContext());
        spTarget.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_dropdown_item,
                new String[]{"Об учебном заведении", "О преподавателе"}));

        EditText etUniv = new EditText(requireContext());
        etUniv.setHint("Университет / колледж");
        if (u != null) etUniv.setText(u.university);

        EditText etTeacher = new EditText(requireContext());
        etTeacher.setHint("ФИО преподавателя (если выбран преподаватель)");

        Spinner spRating = new Spinner(requireContext());
        spRating.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_dropdown_item,
                new String[]{"5", "4", "3", "2", "1"}));

        EditText etComment = new EditText(requireContext());
        etComment.setHint("Ваш отзыв");

        box.addView(spTarget);
        box.addView(etUniv);
        box.addView(etTeacher);
        box.addView(spRating);
        box.addView(etComment);

        new AlertDialog.Builder(requireContext())
                .setTitle("Новый отзыв")
                .setView(box)
                .setPositiveButton("Опубликовать", (d, w) -> {
                    try {
                        boolean isTeacher = spTarget.getSelectedItemPosition() == 1;
                        JSONObject body = new JSONObject();
                        body.put("target_type", isTeacher ? "teacher" : "university");
                        body.put("university", etUniv.getText().toString().trim());
                        body.put("teacher_name", etTeacher.getText().toString().trim());
                        body.put("rating", Integer.parseInt(spRating.getSelectedItem().toString()));
                        body.put("comment", etComment.getText().toString().trim());

                        apiClient.postJson("/api/reviews.php", body, new ApiClient.ApiCallback() {
                            @Override
                            public void onSuccess(JSONObject json) {
                                Toast.makeText(requireContext(), "Отзыв добавлен!", Toast.LENGTH_SHORT).show();
                                loadReviews();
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