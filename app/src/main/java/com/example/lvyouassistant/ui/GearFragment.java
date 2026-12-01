package com.example.lvyouassistant.ui;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.View;
import android.widget.CheckBox;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.lvyouassistant.R;
import com.example.lvyouassistant.data.GearItem;
import com.example.lvyouassistant.data.GearItem.Group;
import com.google.android.material.progressindicator.LinearProgressIndicator;

import java.util.ArrayList;
import java.util.List;

public final class GearFragment extends GuideFragment {
    private int filter;
    private boolean[] expanded = {true, false, false, false};

    public GearFragment() {
        super(R.layout.fragment_gear);
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        super.onViewCreated(view, state);
        if (state != null) {
            filter = state.getInt("filter");
            boolean[] restored = state.getBooleanArray("expanded");
            if (restored != null && restored.length == expanded.length) expanded = restored;
        }
        toolbar(view, R.string.gear_list, false, R.drawable.ic_plus, R.string.add_gear, this::addGear);
    }

    private void addGear() {
        Group[] groups = Group.values();
        String[] options = new String[groups.length];
        for (int i = 0; i < groups.length; i++) options[i] = getString(groups[i].label);
        GuideDialogs.entry(host(), R.string.add_gear, R.string.gear_hint, R.string.add, R.string.gear_category,
                options, Math.max(0, filter - 1), (text, index) -> {
                    if (!store().addGear(groups[index], text)) return R.string.duplicate_gear;
                    expanded[index] = true;
                    if (filter != 0) filter = index + 1;
                    render();
                    return 0;
                });
    }

    private void render() {
        LinearLayout filters = requireView().findViewById(R.id.gear_filters);
        filters.removeAllViews();
        filterTile(filters, 0, R.string.all, R.drawable.ic_mountain, R.color.green);
        for (Group group : Group.values()) {
            filterTile(filters, group.ordinal() + 1, group.label, group.icon, group.color);
        }
        List<GearItem> all = store().gear();
        LinearLayout groups = requireView().findViewById(R.id.gear_groups);
        groups.removeAllViews();
        for (Group group : Group.values()) {
            if (filter != 0 && filter != group.ordinal() + 1) continue;
            List<GearItem> items = new ArrayList<>();
            for (GearItem item : all) if (item.group == group) items.add(item);
            groupCard(groups, group, items);
        }
        counts(all);
    }

    private void filterTile(LinearLayout parent, int index, int name, int icon, int color) {
        View tile = getLayoutInflater().inflate(R.layout.item_gear_filter, parent, false);
        boolean active = filter == index;
        tile.setSelected(active);
        tile.setBackgroundTintList(tint(active ? R.color.green_dark : R.color.white));
        ImageView symbol = tile.findViewById(R.id.category_icon);
        symbol.setImageResource(icon);
        symbol.setImageTintList(tint(active ? R.color.white : color));
        TextView label = tile.findViewById(R.id.category_name);
        label.setText(name);
        label.setTextColor(requireContext().getColor(active ? R.color.white : R.color.ink));
        tile.setOnClickListener(v -> {
            filter = index;
            if (filter > 0) expanded[filter - 1] = true;
            render();
        });
        parent.addView(tile);
    }

    private void groupCard(LinearLayout parent, Group group, List<GearItem> items) {
        View card = getLayoutInflater().inflate(R.layout.item_gear_group, parent, false);
        card.setTag(group);
        ImageView image = card.findViewById(R.id.group_icon);
        image.setImageResource(group.icon);
        image.setBackgroundTintList(tint(group.pale));
        image.setImageTintList(tint(group.color));
        int index = group.ordinal();
        boolean open = expanded[index];
        card.findViewById(R.id.group_expand).setRotation(open ? 180 : 0);
        View header = card.findViewById(R.id.group_header);
        header.setSelected(open);
        header.setOnClickListener(v -> {
            expanded[index] = !expanded[index];
            render();
        });
        LinearLayout checks = card.findViewById(R.id.group_items);
        if (open) {
            for (GearItem item : items) {
                CheckBox check = (CheckBox) getLayoutInflater().inflate(R.layout.item_gear_check, checks, false);
                check.setText(item.name);
                check.setChecked(item.ready);
                check.setOnCheckedChangeListener((button, ready) -> {
                    store().setReady(item, ready);
                    counts(store().gear());
                });
                checks.addView(check);
            }
        }
        parent.addView(card);
    }

    private void counts(List<GearItem> all) {
        int[] ready = new int[Group.values().length];
        int[] total = new int[ready.length];
        int prepared = 0;
        for (GearItem item : all) {
            total[item.group.ordinal()]++;
            if (item.ready) {
                ready[item.group.ordinal()]++;
                prepared++;
            }
        }
        View root = requireView();
        LinearLayout groups = root.findViewById(R.id.gear_groups);
        for (int i = 0; i < groups.getChildCount(); i++) {
            View card = groups.getChildAt(i);
            Group group = (Group) card.getTag();
            ((TextView) card.findViewById(R.id.group_name)).setText(getString(R.string.category_progress,
                    getString(group.label), ready[group.ordinal()], total[group.ordinal()]));
        }
        int percent = all.isEmpty() ? 0 : Math.round(100f * prepared / all.size());
        ((TextView) root.findViewById(R.id.gear_count)).setText(getString(R.string.prepared, prepared, all.size()));
        ((TextView) root.findViewById(R.id.gear_percent)).setText(getString(R.string.percent, percent));
        ((LinearProgressIndicator) root.findViewById(R.id.gear_progress)).setProgressCompat(percent, false);
    }

    private ColorStateList tint(int color) {
        return ColorStateList.valueOf(requireContext().getColor(color));
    }

    @Override public void onResume() {
        super.onResume();
        render();
    }

    @Override public void onSaveInstanceState(@NonNull Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("filter", filter);
        out.putBooleanArray("expanded", expanded);
    }
}
