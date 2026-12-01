package com.example.lvyouassistant.data;

import com.example.lvyouassistant.R;

public final class GearItem {
    public enum Group {
        CLOTHES(R.string.clothes, R.drawable.ic_shirt, R.color.blue, R.color.blue_pale, R.array.gear_clothes, 3),
        FOOD(R.string.food, R.drawable.ic_food, R.color.orange, R.color.orange_pale, R.array.gear_food, 2),
        MEDICINE(R.string.medicine, R.drawable.ic_medical, R.color.red, R.color.red_pale, R.array.gear_medicine, 1),
        TOOLS(R.string.tools, R.drawable.ic_tools, R.color.purple, R.color.purple_pale, R.array.gear_tools, 6);

        public final int label, icon, color, pale, names, initialReady;

        Group(int label, int icon, int color, int pale, int names, int initialReady) {
            this.label = label;
            this.icon = icon;
            this.color = color;
            this.pale = pale;
            this.names = names;
            this.initialReady = initialReady;
        }
    }

    public final String id, name;
    public final Group group;
    public final boolean ready;

    GearItem(String id, String name, Group group, boolean ready) {
        this.id = id;
        this.name = name;
        this.group = group;
        this.ready = ready;
    }
}
