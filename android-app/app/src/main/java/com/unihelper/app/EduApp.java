package com.unihelper.app;

import android.app.Application;
import androidx.appcompat.app.AppCompatDelegate;
import com.unihelper.app.data.local.AppDatabaseHelper;

public class EduApp extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        boolean isDark = AppDatabaseHelper.getInstance(this).isDarkTheme();
        AppCompatDelegate.setDefaultNightMode(
                isDark ? AppCompatDelegate.MODE_NIGHT_YES : AppCompatDelegate.MODE_NIGHT_NO
        );
    }
}