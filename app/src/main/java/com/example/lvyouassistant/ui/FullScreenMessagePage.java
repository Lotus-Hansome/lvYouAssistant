package com.example.lvyouassistant.ui;

import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.TextView;

import androidx.annotation.LayoutRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.fragment.app.DialogFragment;

import com.example.lvyouassistant.R;

abstract class FullScreenMessagePage extends DialogFragment {
    FullScreenMessagePage(@LayoutRes int layout) {
        super(layout);
    }

    @Override public void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        setStyle(STYLE_NO_TITLE, R.style.Theme_LvYouAssistant_MessagePage);
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        super.onViewCreated(view, state);
        ViewCompat.setOnApplyWindowInsetsListener(view, (root, insets) -> {
            Insets safe = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout() | WindowInsetsCompat.Type.ime());
            root.setPadding(safe.left, safe.top, safe.right, safe.bottom);
            return WindowInsetsCompat.CONSUMED;
        });
    }

    @Override public void onStart() {
        super.onStart();
        Window window = requireDialog().getWindow();
        WindowCompat.setDecorFitsSystemWindows(window, false);
        window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            // Android 7 always draws white navigation buttons.
            window.setNavigationBarColor(Color.BLACK);
        }
        WindowInsetsControllerCompat bars = WindowCompat.getInsetsController(window, requireView());
        bars.setAppearanceLightStatusBars(true);
        bars.setAppearanceLightNavigationBars(true);
        ViewCompat.requestApplyInsets(requireView());
    }

    final void bindHeader(View root, CharSequence title) {
        ((TextView) root.findViewById(R.id.toolbar_title)).setText(title);
        View back = root.findViewById(R.id.toolbar_back);
        back.setContentDescription(getString(R.string.back_previous));
        back.setOnClickListener(v -> dismiss());
        root.findViewById(R.id.toolbar_action).setVisibility(View.GONE);
    }
}
