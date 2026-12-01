package com.example.lvyouassistant.data;

import com.example.lvyouassistant.R;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public final class Route {
    public final String id;
    public final int name, place, type, level, duration, description, photo;
    public final String km;

    private Route(String id, int name, int place, int type, int level, String km,
                  int duration, int description, int photo) {
        this.id = id;
        this.name = name;
        this.place = place;
        this.type = type;
        this.level = level;
        this.km = km;
        this.duration = duration;
        this.description = description;
        this.photo = photo;
    }

    public static final Route YADING = new Route("yading", R.string.yading_name, R.string.yading_place,
            R.string.hike, R.string.moderate, "28.5", R.string.days_23, R.string.yading_intro, R.drawable.photo_valley);
    public static final Route WUGONG = new Route("wugong", R.string.wugong_name, R.string.wugong_place,
            R.string.hike, R.string.moderate, "22.0", R.string.days_12, R.string.wugong_intro, R.drawable.photo_ridge);
    public static final Route SUMMIT = new Route("siguniang", R.string.siguniang_name, R.string.siguniang_place,
            R.string.climb, R.string.hard, "12.6", R.string.hours_68, R.string.siguniang_intro, R.drawable.photo_summit);
    public static final Route LAKE = new Route("lugu", R.string.lugu_name, R.string.lugu_place,
            R.string.hike, R.string.easy, "50.0", R.string.days_23, R.string.lugu_intro, R.drawable.photo_lake);
    private static final Route CAMP = new Route("camp", R.string.camp_name, R.string.camp_place,
            R.string.camp, R.string.moderate, "10.8", R.string.days_12, R.string.camp_intro, R.drawable.photo_sunset);
    private static final Route CYCLE = new Route("cycle", R.string.cycle_name, R.string.cycle_place,
            R.string.bike, R.string.easy, "32.0", R.string.hours_34, R.string.cycle_intro, R.drawable.photo_lake);
    public static final List<Route> ALL = Collections.unmodifiableList(Arrays.asList(YADING, WUGONG, SUMMIT, LAKE, CAMP, CYCLE));

    public static Route find(String id) {
        for (Route route : ALL) {
            if (route.id.equals(id)) return route;
        }
        return null;
    }
}
