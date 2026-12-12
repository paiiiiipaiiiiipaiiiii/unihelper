package com.unihelper.app.ui.main;

import android.os.Bundle;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;

import com.unihelper.app.R;
import com.unihelper.app.ui.materials.MaterialsFragment;
import com.unihelper.app.ui.materials.SortMaterialsFragment;
import com.unihelper.app.ui.profile.ProfileFragment;
import com.unihelper.app.ui.reviews.ReviewsFragment;
import com.unihelper.app.ui.schedule.ScheduleFragment;
import com.google.android.material.bottomnavigation.BottomNavigationView;

public class MainActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        BottomNavigationView nav = findViewById(R.id.bottomNavigation);
        nav.setOnItemSelectedListener(item -> {
            Fragment selected;
            int id = item.getItemId();
            if (id == R.id.nav_materials) {
                selected = new MaterialsFragment();
            } else if (id == R.id.nav_sort) {
                selected = new SortMaterialsFragment();
            } else if (id == R.id.nav_reviews) {
                selected = new ReviewsFragment();
            } else if (id == R.id.nav_profile) {
                selected = new ProfileFragment();
            } else {
                selected = new ScheduleFragment();
            }
            getSupportFragmentManager().beginTransaction()
                    .replace(R.id.fragmentContainer, selected)
                    .commit();
            return true;
        });

        if (savedInstanceState == null) {
            nav.setSelectedItemId(R.id.nav_schedule);
        }
    }
}