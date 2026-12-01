package com.example.lvyouassistant.ui;

import android.content.res.ColorStateList;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.viewpager.widget.PagerAdapter;
import androidx.viewpager.widget.ViewPager;

import com.example.lvyouassistant.R;
import com.example.lvyouassistant.data.Route;

public final class HomeFragment extends GuideFragment {
    private static final Route[] SLIDES = {Route.WUGONG, Route.SUMMIT, Route.LAKE};
    private static final int[] HEADLINES = {R.string.hero_one, R.string.hero_two, R.string.hero_three};
    private final SharedPreferences.OnSharedPreferenceChangeListener messageListener =
            (prefs, key) -> refreshUnread();

    public HomeFragment() {
        super(R.layout.fragment_home);
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        super.onViewCreated(view, state);
        view.findViewById(R.id.home_bell).setOnClickListener(v -> {
            if (getChildFragmentManager().findFragmentByTag("message_center") == null) {
                new MessageCenterDialog().show(getChildFragmentManager(), "message_center");
            }
        });
        view.findViewById(R.id.home_weather).setOnClickListener(v ->
                GuideDialogs.message(requireContext(), R.string.weather_detail, R.string.weather_info));
        view.findViewById(R.id.home_more).setOnClickListener(v -> host().navigate(R.id.nav_routes));
        LinearLayout shortcuts = view.findViewById(R.id.home_shortcuts);
        shortcut(shortcuts, R.string.route_recommend, R.drawable.ic_pin, R.color.green, () -> host().navigate(R.id.nav_routes));
        shortcut(shortcuts, R.string.gear_list, R.drawable.ic_tent, R.color.orange, () -> host().navigate(R.id.nav_gear));
        shortcut(shortcuts, R.string.community_title, R.drawable.ic_users, R.color.blue, () -> host().navigate(R.id.nav_community));
        shortcut(shortcuts, R.string.sos, 0, R.color.red, () -> GuideDialogs.sos(host()));
        hero(view);
        Route route = Route.SUMMIT;
        View featured = view.findViewById(R.id.home_feature);
        ((ImageView) featured.findViewById(R.id.feature_photo)).setImageResource(route.photo);
        ((TextView) featured.findViewById(R.id.feature_name)).setText(route.name);
        GuideDialogs.bindBadges(featured, route);
        featured.setOnClickListener(v -> GuideDialogs.route(host(), route, this::refreshFavorite));
    }

    private void hero(View root) {
        ViewPager pager = root.findViewById(R.id.hero_pager);
        LinearLayout dots = root.findViewById(R.id.hero_dots);
        for (int i = 0; i < SLIDES.length; i++) getLayoutInflater().inflate(R.layout.item_dot, dots, true);
        pager.setAdapter(new PagerAdapter() {
            @Override public int getCount() { return SLIDES.length; }

            @Override public boolean isViewFromObject(@NonNull View view, @NonNull Object object) {
                return view == object;
            }

            @NonNull @Override public Object instantiateItem(@NonNull ViewGroup container, int position) {
                View slide = LayoutInflater.from(container.getContext()).inflate(R.layout.item_hero_slide, container, false);
                Route route = SLIDES[position];
                ((ImageView) slide.findViewById(R.id.hero_photo)).setImageResource(route.photo);
                ((TextView) slide.findViewById(R.id.hero_title)).setText(HEADLINES[position]);
                slide.setContentDescription(getString(route.name) + " · " + getString(R.string.slide_number, position + 1, getCount()));
                slide.setOnClickListener(v -> GuideDialogs.route(host(), route, HomeFragment.this::refreshFavorite));
                container.addView(slide);
                return slide;
            }

            @Override public void destroyItem(@NonNull ViewGroup container, int position, @NonNull Object object) {
                container.removeView((View) object);
            }
        });
        pager.addOnPageChangeListener(new ViewPager.SimpleOnPageChangeListener() {
            @Override public void onPageSelected(int position) { markDots(dots, position); }
        });
        markDots(dots, pager.getCurrentItem());
    }

    private void markDots(LinearLayout dots, int selected) {
        for (int i = 0; i < dots.getChildCount(); i++) {
            int color = i == selected ? R.color.white : R.color.dot_inactive;
            dots.getChildAt(i).setBackgroundTintList(ColorStateList.valueOf(requireContext().getColor(color)));
        }
    }

    private void shortcut(LinearLayout parent, int label, int icon, int color, Runnable click) {
        View item = getLayoutInflater().inflate(R.layout.item_shortcut, parent, false);
        ((TextView) item.findViewById(R.id.shortcut_label)).setText(label);
        item.findViewById(R.id.shortcut_tile).setBackgroundTintList(ColorStateList.valueOf(requireContext().getColor(color)));
        if (icon == 0) {
            item.findViewById(R.id.shortcut_icon).setVisibility(View.GONE);
            item.findViewById(R.id.shortcut_sos).setVisibility(View.VISIBLE);
        } else {
            ((ImageView) item.findViewById(R.id.shortcut_icon)).setImageResource(icon);
        }
        item.setOnClickListener(v -> click.run());
        parent.addView(item);
    }

    private void refreshFavorite() {
        if (getView() != null) GuideDialogs.favorite(requireView().findViewById(R.id.feature_favorite), store(), Route.SUMMIT);
    }

    private void refreshUnread() {
        if (getView() == null) return;
        int count = host().messages().unreadNotices() + host().messages().unreadMessages();
        TextView badge = requireView().findViewById(R.id.home_unread);
        badge.setText(String.valueOf(count));
        badge.setVisibility(count == 0 ? View.GONE : View.VISIBLE);
        requireView().findViewById(R.id.home_bell).setContentDescription(count == 0
                ? getString(R.string.notifications) : getString(R.string.inbox_unread_total, count));
    }

    @Override public void onStart() {
        super.onStart();
        host().messages().registerListener(messageListener);
        refreshUnread();
    }

    @Override public void onStop() {
        host().messages().unregisterListener(messageListener);
        super.onStop();
    }

    @Override public void onResume() {
        super.onResume();
        refreshFavorite();
    }
}
