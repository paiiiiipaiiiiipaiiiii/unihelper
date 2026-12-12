package com.unihelper.app.ui.profile;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.fragment.app.Fragment;

import com.unihelper.app.R;
import com.unihelper.app.data.local.AppDatabaseHelper;
import com.unihelper.app.data.model.User;
import com.unihelper.app.data.remote.ApiClient;
import com.unihelper.app.ui.admin.AdminActivity;
import com.unihelper.app.ui.auth.AuthActivity;
import com.google.android.material.materialswitch.MaterialSwitch;

import org.json.JSONObject;

public class ProfileFragment extends Fragment {

    private AppDatabaseHelper dbHelper;
    private ApiClient apiClient;
    private EditText etFullName, etUniversity, etFaculty, etGroup, etCourse;
    private TextView tvRole;
    private Button btnOpenAdmin;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_profile, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        dbHelper = AppDatabaseHelper.getInstance(requireContext());
        apiClient = new ApiClient(requireContext());

        tvRole = view.findViewById(R.id.tvProfileRole);
        etFullName = view.findViewById(R.id.etProfFullName);
        etUniversity = view.findViewById(R.id.etProfUniversity);
        etFaculty = view.findViewById(R.id.etProfFaculty);
        etGroup = view.findViewById(R.id.etProfGroup);
        etCourse = view.findViewById(R.id.etProfCourse);
        btnOpenAdmin = view.findViewById(R.id.btnOpenAdminPanel);

        fillUser(dbHelper.getSavedUser());

        MaterialSwitch switchTheme = view.findViewById(R.id.switchDarkTheme);
        switchTheme.setChecked(dbHelper.isDarkTheme());
        switchTheme.setOnCheckedChangeListener((buttonView, isChecked) -> {
            dbHelper.setDarkTheme(isChecked);
            AppCompatDelegate.setDefaultNightMode(
                    isChecked ? AppCompatDelegate.MODE_NIGHT_YES : AppCompatDelegate.MODE_NIGHT_NO
            );
        });

        view.findViewById(R.id.btnSaveProfile).setOnClickListener(v -> saveProfile());
        btnOpenAdmin.setOnClickListener(v -> startActivity(new Intent(requireContext(), AdminActivity.class)));
        view.findViewById(R.id.btnLogout).setOnClickListener(v -> logout());
    }

    private void fillUser(User u) {
        if (u == null) return;
        tvRole.setText("Профиль (" + (u.isAdmin() ? "Администратор" : "Студент") + ") • " + u.email);
        etFullName.setText(u.fullName);
        etUniversity.setText(u.university);
        etFaculty.setText(u.faculty);
        etGroup.setText(u.groupName);
        etCourse.setText(String.valueOf(u.course));
        btnOpenAdmin.setVisibility(u.isAdmin() ? View.VISIBLE : View.GONE);
    }

    private void saveProfile() {
        try {
            JSONObject body = new JSONObject();
            body.put("full_name", etFullName.getText().toString().trim());
            body.put("university", etUniversity.getText().toString().trim());
            body.put("faculty", etFaculty.getText().toString().trim());
            body.put("group_name", etGroup.getText().toString().trim());
            body.put("course", Integer.parseInt(etCourse.getText().toString().trim()));

            apiClient.putJson("/api/profile.php", body, new ApiClient.ApiCallback() {
                @Override
                public void onSuccess(JSONObject json) {
                    User updated = User.fromJson(json.optJSONObject("user"));
                    String token = dbHelper.getToken();
                    if (token != null) {
                        dbHelper.saveSession(token, updated);
                    }
                    fillUser(updated);
                    Toast.makeText(requireContext(), "Профиль обновлён!", Toast.LENGTH_SHORT).show();
                }

                @Override
                public void onError(String message) {
                    Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
                }
            });
        } catch (Exception e) {
            Toast.makeText(requireContext(), "Проверьте корректность курса.", Toast.LENGTH_SHORT).show();
        }
    }

    private void logout() {
        apiClient.postJson("/api/logout.php", new JSONObject(), new ApiClient.ApiCallback() {
            @Override public void onSuccess(JSONObject json) { finishLogout(); }
            @Override public void onError(String message) { finishLogout(); }
        });
    }

    private void finishLogout() {
        dbHelper.clearSession();
        Intent intent = new Intent(requireContext(), AuthActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
    }
}