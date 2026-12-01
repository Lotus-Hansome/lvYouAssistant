package com.example.lvyouassistant.ui;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.example.lvyouassistant.R;
import com.example.lvyouassistant.data.Route;

import java.util.Locale;

public final class RoutesFragment extends GuideFragment {
    private static final int[] TYPES = {R.string.all, R.string.hike, R.string.climb, R.string.camp, R.string.bike};
    private int selection;
    private boolean searching;
    private String query = "";

    public RoutesFragment() {
        super(R.layout.fragment_routes);
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        super.onViewCreated(view, state);
        if (state != null) {
            selection = state.getInt("filter");
            searching = state.getBoolean("searching");
            query = state.getString("query", "");
        }
        toolbar(view, R.string.routes, true, R.drawable.ic_search, R.string.search_route, this::toggleSearch);
        EditText input = view.findViewById(R.id.route_search);
        input.setVisibility(searching ? View.VISIBLE : View.GONE);
        input.setText(query);
        input.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void afterTextChanged(Editable s) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                query = s.toString();
                renderRoutes();
            }
        });
        input.setOnEditorActionListener((field, action, event) -> {
            if (action != EditorInfo.IME_ACTION_SEARCH) return false;
            keyboard().hide(WindowInsetsCompat.Type.ime());
            return true;
        });
        LinearLayout filters = view.findViewById(R.id.route_filters);
        for (int i = 0; i < TYPES.length; i++) {
            int index = i;
            View chip = getLayoutInflater().inflate(R.layout.item_filter, filters, false);
            ((TextView) chip.findViewById(R.id.filter_label)).setText(TYPES[i]);
            chip.setOnClickListener(v -> {
                selection = index;
                markFilters();
                renderRoutes();
                ((ScrollView) requireView().findViewById(R.id.route_scroll)).scrollTo(0, 0);
            });
            filters.addView(chip);
        }
        markFilters();
    }

    private void markFilters() {
        LinearLayout filters = requireView().findViewById(R.id.route_filters);
        for (int i = 0; i < filters.getChildCount(); i++) {
            View item = filters.getChildAt(i);
            TextView label = item.findViewById(R.id.filter_label);
            boolean active = i == selection;
            item.setSelected(active);
            label.setTextColor(requireContext().getColor(active ? R.color.white : R.color.ink));
            label.setBackgroundTintList(ColorStateList.valueOf(requireContext().getColor(active ? R.color.green_dark : R.color.white)));
        }
    }

    private WindowInsetsControllerCompat keyboard() {
        return WindowCompat.getInsetsController(host().getWindow(), requireView());
    }

    private void toggleSearch() {
        if (closeSearch()) return;
        searching = true;
        EditText input = requireView().findViewById(R.id.route_search);
        input.setVisibility(View.VISIBLE);
        input.requestFocus();
        keyboard().show(WindowInsetsCompat.Type.ime());
    }

    public boolean closeSearch() {
        if (!searching || getView() == null) return false;
        searching = false;
        EditText input = requireView().findViewById(R.id.route_search);
        keyboard().hide(WindowInsetsCompat.Type.ime());
        input.setText("");
        input.clearFocus();
        input.setVisibility(View.GONE);
        return true;
    }

    private void renderRoutes() {
        if (getView() == null) return;
        LinearLayout list = requireView().findViewById(R.id.route_list);
        list.removeAllViews();
        String needle = query.trim().toLowerCase(Locale.ROOT);
        for (Route route : Route.ALL) {
            if (selection != 0 && route.type != TYPES[selection]) continue;
            String searchable = getString(route.name) + getString(route.place);
            if (!searchable.toLowerCase(Locale.ROOT).contains(needle)) continue;
            View row = getLayoutInflater().inflate(R.layout.item_route, list, false);
            ((ImageView) row.findViewById(R.id.route_photo)).setImageResource(route.photo);
            ((TextView) row.findViewById(R.id.route_name)).setText(route.name);
            ((TextView) row.findViewById(R.id.route_distance)).setText(getString(R.string.distance_format, route.km));
            ((TextView) row.findViewById(R.id.route_duration)).setText(route.duration);
            GuideDialogs.bindBadges(row, route);
            GuideDialogs.favorite(row.findViewById(R.id.route_favorite), store(), route);
            row.setOnClickListener(v -> GuideDialogs.route(host(), route, this::renderRoutes));
            list.addView(row);
        }
        if (list.getChildCount() == 0) GuideDialogs.empty(list, R.string.no_routes);
    }

    @Override public void onResume() {
        super.onResume();
        renderRoutes();
    }

    @Override public void onSaveInstanceState(@NonNull Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("filter", selection);
        out.putBoolean("searching", searching);
        out.putString("query", query);
    }
}
