package com.unihelper.app.ui.auth;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.unihelper.app.R;
import com.unihelper.app.data.local.AppDatabaseHelper;
import com.unihelper.app.data.model.User;
import com.unihelper.app.data.remote.ApiClient;
import com.unihelper.app.ui.main.MainActivity;

import org.json.JSONObject;

public class AuthActivity extends AppCompatActivity {

    private boolean isRegisterMode = false;
    private LinearLayout layoutRegisterFields;
    private EditText etFullName, etUniversity, etFaculty, etGroup, etCourse, etEmail, etPassword;
    private Button btnSubmitAuth;
    private ProgressBar progressAuth;
    private ApiClient apiClient;
    private AppDatabaseHelper dbHelper;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        dbHelper = AppDatabaseHelper.getInstance(this);
        if (dbHelper.getToken() != null && dbHelper.getSavedUser() != null) {
            openMain();
            return;
        }

        setContentView(R.layout.activity_auth);
        apiClient = new ApiClient(this);

        layoutRegisterFields = findViewById(R.id.layoutRegisterFields);
        etFullName = findViewById(R.id.etFullName);
        etUniversity = findViewById(R.id.etUniversity);
        etFaculty = findViewById(R.id.etFaculty);
        etGroup = findViewById(R.id.etGroup);
        etCourse = findViewById(R.id.etCourse);
        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        btnSubmitAuth = findViewById(R.id.btnSubmitAuth);
        progressAuth = findViewById(R.id.progressAuth);

        findViewById(R.id.btnModeLogin).setOnClickListener(v -> setMode(false));
        findViewById(R.id.btnModeRegister).setOnClickListener(v -> setMode(true));
        btnSubmitAuth.setOnClickListener(v -> submit());
    }

    private void setMode(boolean register) {
        isRegisterMode = register;
        layoutRegisterFields.setVisibility(register ? View.VISIBLE : View.GONE);
        btnSubmitAuth.setText(register ? "Зарегистрироваться" : "Войти");
    }

    private void submit() {
        String email = etEmail.getText().toString().trim();
        String password = etPassword.getText().toString();

        try {
            JSONObject body = new JSONObject();
            body.put("email", email);
            body.put("password", password);

            String endpoint = "/api/login.php";
            if (isRegisterMode) {
                endpoint = "/api/register.php";
                body.put("full_name", etFullName.getText().toString().trim());
                body.put("university", etUniversity.getText().toString().trim());
                body.put("faculty", etFaculty.getText().toString().trim());
                body.put("group_name", etGroup.getText().toString().trim());
                int course = Integer.parseInt(etCourse.getText().toString().trim().isEmpty() ? "1" : etCourse.getText().toString().trim());
                body.put("course", course);
            }

            progressAuth.setVisibility(View.VISIBLE);
            btnSubmitAuth.setEnabled(false);

            apiClient.postJson(endpoint, body, new ApiClient.ApiCallback() {
                @Override
                public void onSuccess(JSONObject json) {
                    progressAuth.setVisibility(View.GONE);
                    btnSubmitAuth.setEnabled(true);
                    String token = json.optString("token", "");
                    User user = User.fromJson(json.optJSONObject("user"));
                    dbHelper.saveSession(token, user);
                    openMain();
                }

                @Override
                public void onError(String message) {
                    progressAuth.setVisibility(View.GONE);
                    btnSubmitAuth.setEnabled(true);
                    Toast.makeText(AuthActivity.this, message, Toast.LENGTH_LONG).show();
                }
            });
        } catch (Exception e) {
            Toast.makeText(this, "Проверьте введённые данные.", Toast.LENGTH_SHORT).show();
        }
    }

    private void openMain() {
        startActivity(new Intent(this, MainActivity.class));
        finish();
    }
}