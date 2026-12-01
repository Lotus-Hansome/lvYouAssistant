package com.example.lvyouassistant.ui;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.telephony.PhoneNumberUtils;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;

import com.example.lvyouassistant.R;
import com.example.lvyouassistant.data.GuideStore;
import com.example.lvyouassistant.data.Post;
import com.example.lvyouassistant.data.Route;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.List;

public final class ProfileFragment extends GuideFragment {
    public ProfileFragment() {
        super(R.layout.fragment_profile);
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        super.onViewCreated(view, state);
        getChildFragmentManager().setFragmentResultListener(HikerProfileDialog.FOLLOW_CHANGED,
                getViewLifecycleOwner(), (key, result) -> render());
        getChildFragmentManager().setFragmentResultListener(OwnPostDialog.CHANGED,
                getViewLifecycleOwner(), (key, result) -> render());
        view.findViewById(R.id.profile_identity).setOnClickListener(v -> editProfile(false));
        LinearLayout menu = view.findViewById(R.id.profile_menu);
        row(menu, R.string.my_favorites, R.drawable.ic_star, R.color.orange_dark, R.color.yellow_pale, this::favorites);
        row(menu, R.string.my_posts, R.drawable.ic_post, R.color.orange_dark, R.color.orange_pale, this::myPosts);
        row(menu, R.string.personal, R.drawable.ic_user, R.color.blue_dark, R.color.blue_pale, () -> editProfile(false));
        row(menu, R.string.security, R.drawable.ic_shield, R.color.purple, R.color.purple_pale, this::accountSecurity);
        row(menu, R.string.about, R.drawable.ic_info, R.color.blue_dark, R.color.blue_pale,
                () -> GuideDialogs.message(requireContext(), R.string.about, R.string.about_body));
    }

    private void render() {
        if (getView() == null) return;
        View view = requireView();
        ((TextView) view.findViewById(R.id.profile_name)).setText(store().name());
        TextView bio = view.findViewById(R.id.profile_bio);
        bio.setText(store().bio());
        bio.setVisibility(store().bio().isEmpty() ? View.GONE : View.VISIBLE);
        ((TextView) view.findViewById(R.id.profile_phone)).setText(personalPhoneSummary());
        LinearLayout stats = view.findViewById(R.id.profile_stats);
        stats.removeAllViews();
        stat(stats, R.string.saved_routes, String.valueOf(store().savedRoutes().size()), R.drawable.ic_mountain, R.color.green, this::favorites);
        stat(stats, R.string.my_posts, String.valueOf(store().postsBy(Post.Author.SELF).size()), R.drawable.ic_plane, R.color.blue, this::myPosts);
        stat(stats, R.string.follow_fans, getString(R.string.follow_stat, store().following().size(),
                GuideStore.DEMO_FANS.size()), R.drawable.ic_users, R.color.orange, this::social);
    }

    private void row(LinearLayout menu, int name, int icon, int color, int pale, Runnable action) {
        View view = getLayoutInflater().inflate(R.layout.item_profile_row, menu, false);
        ImageView image = view.findViewById(R.id.menu_icon);
        image.setImageResource(icon);
        image.setImageTintList(ColorStateList.valueOf(requireContext().getColor(color)));
        image.setBackgroundTintList(ColorStateList.valueOf(requireContext().getColor(pale)));
        ((TextView) view.findViewById(R.id.menu_title)).setText(name);
        view.setOnClickListener(v -> action.run());
        menu.addView(view);
    }

    private void stat(LinearLayout stats, int label, String value, int icon, int color, Runnable action) {
        View view = getLayoutInflater().inflate(R.layout.item_stat, stats, false);
        ImageView image = view.findViewById(R.id.stat_icon);
        image.setImageResource(icon);
        image.setImageTintList(ColorStateList.valueOf(requireContext().getColor(color)));
        ((TextView) view.findViewById(R.id.stat_value)).setText(value);
        ((TextView) view.findViewById(R.id.stat_label)).setText(label);
        view.setOnClickListener(v -> action.run());
        stats.addView(view);
    }

    private void favorites() {
        List<Route> saved = store().savedRoutes();
        if (saved.isEmpty()) {
            GuideDialogs.message(requireContext(), R.string.my_favorites, R.string.no_favorites);
            return;
        }
        String[] names = new String[saved.size()];
        for (int i = 0; i < saved.size(); i++) names[i] = getString(saved.get(i).name);
        new MaterialAlertDialogBuilder(requireContext()).setTitle(R.string.my_favorites)
                .setItems(names, (d, i) -> GuideDialogs.route(host(), saved.get(i), this::render))
                .setNegativeButton(R.string.close, null).show();
    }

    private void myPosts() {
        List<Post> own = store().postsBy(Post.Author.SELF);
        if (own.isEmpty()) {
            GuideDialogs.message(requireContext(), R.string.my_posts, R.string.no_own_posts);
            return;
        }
        ArrayAdapter<Post> previews = new ArrayAdapter<Post>(requireContext(), R.layout.item_my_post, own) {
            @NonNull @Override public View getView(int position, @Nullable View recycled, @NonNull ViewGroup parent) {
                View row = recycled != null ? recycled : getLayoutInflater().inflate(R.layout.item_my_post, parent, false);
                Post post = own.get(position);
                ImageView cover = row.findViewById(R.id.my_post_thumbnail);
                if (post.photos.isEmpty()) {
                    cover.setTag(null);
                    cover.setScaleType(ImageView.ScaleType.CENTER);
                    cover.setImageResource(R.drawable.ic_post);
                } else {
                    cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
                    PostPhotoLoader.show(cover, post.photos.get(0), 192);
                }
                ((TextView) row.findViewById(R.id.my_post_summary)).setText(GuideDialogs.postSummary(requireContext(), post));
                ((TextView) row.findViewById(R.id.my_post_date)).setText(
                        java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT, java.text.DateFormat.SHORT)
                                .format(new java.util.Date(post.created)));
                return row;
            }
        };
        new MaterialAlertDialogBuilder(requireContext()).setTitle(R.string.my_posts)
                .setAdapter(previews, (d, i) -> OwnPostDialog.open(this, own.get(i)))
                .setNegativeButton(R.string.close, null).show();
    }

    private void social() {
        new ConnectionsDialog().show(getChildFragmentManager(), "connections");
    }

    private String personalPhoneSummary() {
        String number = store().personalPhone();
        if (number.isEmpty()) return getString(R.string.personal_phone_empty);
        String ending = number.substring(Math.max(0, number.length() - 4));
        return getString(R.string.personal_phone_ending, ending);
    }

    private void accountSecurity() {
        String[] options = {personalPhoneSummary(), getString(R.string.emergency_contact)};
        new MaterialAlertDialogBuilder(requireContext()).setTitle(R.string.security)
                .setItems(options, (dialog, index) -> {
                    if (index == 0) editProfile(true);
                    else GuideDialogs.contact(host());
                })
                .setNegativeButton(R.string.close, null).show();
    }

    @Nullable
    private static String normalizePersonalPhone(String input) {
        String number = input.trim();
        if (number.isEmpty()) return "";
        String international = PhoneNumberUtils.formatNumberToE164(number, "CN");
        if (international == null || !international.startsWith("+86")) return international;
        String national = international.substring(3);
        return national.matches("1[0-9]{10}") ? national : null;
    }

    private void editProfile(boolean focusPhone) {
        View form = getLayoutInflater().inflate(R.layout.dialog_profile, null);
        EditText name = form.findViewById(R.id.edit_name);
        EditText phone = form.findViewById(R.id.edit_personal_phone);
        EditText bio = form.findViewById(R.id.edit_bio);
        name.setText(store().name());
        phone.setText(store().personalPhone());
        bio.setText(store().bio());
        if (focusPhone) {
            phone.requestFocus();
            phone.setSelection(phone.length());
        }
        AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext()).setTitle(R.string.personal).setView(form)
                .setNegativeButton(R.string.cancel, null).setPositiveButton(R.string.save, null).create();
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String value = name.getText().toString().trim();
            if (value.isEmpty()) {
                name.setError(getString(R.string.name_required));
                return;
            }
            String number = normalizePersonalPhone(phone.getText().toString());
            if (number == null) {
                phone.requestFocus();
                phone.setError(getString(R.string.invalid_personal_phone));
                return;
            }
            store().updateProfile(value, bio.getText().toString().trim(), number);
            render();
            dialog.dismiss();
        }));
        dialog.show();
    }

    @Override public void onResume() {
        super.onResume();
        render();
    }
}
