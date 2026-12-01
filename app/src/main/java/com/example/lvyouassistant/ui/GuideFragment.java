package com.example.lvyouassistant.ui;

import android.content.res.ColorStateList;
import android.view.View;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.fragment.app.Fragment;

import com.example.lvyouassistant.MainActivity;
import com.example.lvyouassistant.R;
import com.example.lvyouassistant.data.GuideStore;

abstract class GuideFragment extends Fragment {
    GuideFragment(int layout) {
        super(layout);
    }

    final MainActivity host() {
        return (MainActivity) requireActivity();
    }

    final GuideStore store() {
        return host().store();
    }

    final void toolbar(View root, int title, boolean back, int icon, int actionLabel, Runnable onAction) {
        ((TextView) root.findViewById(R.id.toolbar_title)).setText(title);
        View previous = root.findViewById(R.id.toolbar_back);
        previous.setVisibility(back ? View.VISIBLE : View.GONE);
        previous.setOnClickListener(v -> host().navigate(R.id.nav_home));
        ImageButton action = root.findViewById(R.id.toolbar_action);
        action.setImageResource(icon);
        action.setContentDescription(getString(actionLabel));
        if (icon == R.drawable.ic_plus) {
            action.setImageTintList(ColorStateList.valueOf(requireContext().getColor(R.color.green_dark)));
        }
        action.setOnClickListener(v -> onAction.run());
    }
}
