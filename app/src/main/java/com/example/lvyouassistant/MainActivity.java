package com.example.lvyouassistant;

import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentTransaction;
import androidx.lifecycle.Lifecycle;

import com.example.lvyouassistant.data.GuideStore;
import com.example.lvyouassistant.data.MessageStore;
import com.example.lvyouassistant.ui.CommunityFragment;
import com.example.lvyouassistant.ui.GearFragment;
import com.example.lvyouassistant.ui.HomeFragment;
import com.example.lvyouassistant.ui.ProfileFragment;
import com.example.lvyouassistant.ui.RoutesFragment;
import com.google.android.material.bottomnavigation.BottomNavigationView;

public final class MainActivity extends AppCompatActivity {
    private GuideStore store;
    private MessageStore messages;
    private BottomNavigationView navigation;
    private int currentTab;
    private final OnBackPressedCallback backToHome = new OnBackPressedCallback(false) {
        @Override public void handleOnBackPressed() {
            Fragment current = getSupportFragmentManager().getPrimaryNavigationFragment();
            if (current instanceof RoutesFragment && ((RoutesFragment) current).closeSearch()) return;
            navigate(R.id.nav_home);
        }
    };

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        store = new GuideStore(this);
        messages = new MessageStore(this, store);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        View root = findViewById(R.id.main);
        View statusSpace = findViewById(R.id.status_bar_space);
        WindowCompat.getInsetsController(getWindow(), root).setAppearanceLightStatusBars(true);
        WindowCompat.getInsetsController(getWindow(), root).setAppearanceLightNavigationBars(true);
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
            Insets safe = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout() | WindowInsetsCompat.Type.ime());
            ViewGroup.LayoutParams space = statusSpace.getLayoutParams();
            if (space.height != safe.top) {
                space.height = safe.top;
                statusSpace.setLayoutParams(space);
            }
            view.setPadding(safe.left, 0, safe.right, safe.bottom);
            return WindowInsetsCompat.CONSUMED;
        });

        navigation = findViewById(R.id.bottom_navigation);
        navigation.setOnItemSelectedListener(item -> {
            showTab(item.getItemId());
            return true;
        });
        getOnBackPressedDispatcher().addCallback(this, backToHome);
        int initial = savedInstanceState == null ? R.id.nav_home : savedInstanceState.getInt("tab", R.id.nav_home);
        navigation.setSelectedItemId(initial);
        if (currentTab == 0) showTab(initial);
    }

    public GuideStore store() {
        return store;
    }

    public MessageStore messages() {
        return messages;
    }

    public void navigate(int tab) {
        navigation.setSelectedItemId(tab);
    }

    private void showTab(int tab) {
        if (currentTab == tab) return;
        FragmentManager manager = getSupportFragmentManager();
        String tag = getResources().getResourceEntryName(tab);
        Fragment visible = manager.findFragmentByTag(tag);
        FragmentTransaction change = manager.beginTransaction().setReorderingAllowed(true);
        for (Fragment other : manager.getFragments()) {
            if (other != visible && other.isAdded() && !other.isHidden()) {
                change.hide(other).setMaxLifecycle(other, Lifecycle.State.STARTED);
            }
        }
        if (visible == null) {
            visible = createPage(tab);
            change.add(R.id.page_container, visible, tag);
        } else {
            change.show(visible);
        }
        change.setMaxLifecycle(visible, Lifecycle.State.RESUMED)
                .setPrimaryNavigationFragment(visible).commitNow();
        currentTab = tab;
        backToHome.setEnabled(tab != R.id.nav_home);
        int backdrop = tab == R.id.nav_profile ? R.color.profile_sky : tab == R.id.nav_home ? R.color.page : R.color.white;
        findViewById(R.id.status_bar_space).setBackgroundColor(getColor(backdrop));
    }

    private Fragment createPage(int tab) {
        if (tab == R.id.nav_routes) return new RoutesFragment();
        if (tab == R.id.nav_community) return new CommunityFragment();
        if (tab == R.id.nav_gear) return new GearFragment();
        if (tab == R.id.nav_profile) return new ProfileFragment();
        return new HomeFragment();
    }

    @Override protected void onSaveInstanceState(@NonNull Bundle outState) {
        outState.putInt("tab", currentTab);
        super.onSaveInstanceState(outState);
    }
}
