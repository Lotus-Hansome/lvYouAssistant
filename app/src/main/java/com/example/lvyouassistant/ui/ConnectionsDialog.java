package com.example.lvyouassistant.ui;

import android.app.Dialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.DialogFragment;

import com.example.lvyouassistant.MainActivity;
import com.example.lvyouassistant.R;
import com.example.lvyouassistant.data.GuideStore;
import com.example.lvyouassistant.data.Post;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.tabs.TabLayout;

import java.util.List;

public final class ConnectionsDialog extends DialogFragment {
    private boolean showingFans;

    @NonNull @Override public Dialog onCreateDialog(@Nullable Bundle savedState) {
        showingFans = savedState != null && savedState.getBoolean("fans");
        GuideStore store = ((MainActivity) requireActivity()).store();
        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(requireContext());
        View view = LayoutInflater.from(builder.getContext()).inflate(R.layout.dialog_tabbed_list, null);
        LinearLayout list = view.findViewById(R.id.tab_rows);
        TabLayout tabs = view.findViewById(R.id.list_tabs);
        tabs.addTab(tabs.newTab().setText(R.string.following), !showingFans);
        tabs.addTab(tabs.newTab().setText(R.string.fan_section), showingFans);
        tabs.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override public void onTabSelected(TabLayout.Tab tab) {
                showingFans = tab.getPosition() == 1;
                renderPeople(list, store);
            }

            @Override public void onTabUnselected(TabLayout.Tab tab) {}
            @Override public void onTabReselected(TabLayout.Tab tab) {}
        });
        renderPeople(list, store);
        getChildFragmentManager().setFragmentResultListener(HikerProfileDialog.FOLLOW_CHANGED, this,
                (key, result) -> {
                    renderPeople(list, store);
                    getParentFragmentManager().setFragmentResult(key, result);
                });
        return builder.setTitle(R.string.follow_fans).setView(view)
                .setPositiveButton(R.string.close, null).create();
    }

    private void renderPeople(LinearLayout list, GuideStore store) {
        list.removeAllViews();
        List<Post.Author> people = showingFans ? GuideStore.DEMO_FANS : store.following();
        for (Post.Author author : people) {
            View row = LayoutInflater.from(list.getContext()).inflate(R.layout.item_hiker, list, false);
            String name = store.authorName(author);
            ((ImageView) row.findViewById(R.id.hiker_avatar)).setImageResource(author.avatar);
            ((TextView) row.findViewById(R.id.hiker_name)).setText(name);
            ((TextView) row.findViewById(R.id.hiker_bio)).setText(store.authorBio(author));
            row.setContentDescription(getString(R.string.view_hiker_profile, name));
            row.setOnClickListener(v -> HikerProfileDialog.open(this, author));
            list.addView(row);
        }
        if (people.isEmpty()) GuideDialogs.empty(list, showingFans ? R.string.no_fans : R.string.no_follows);
    }

    @Override public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean("fans", showingFans);
    }
}
