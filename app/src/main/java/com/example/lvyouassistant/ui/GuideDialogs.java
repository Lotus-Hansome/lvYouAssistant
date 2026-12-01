package com.example.lvyouassistant.ui;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import com.example.lvyouassistant.MainActivity;
import com.example.lvyouassistant.R;
import com.example.lvyouassistant.data.GuideStore;
import com.example.lvyouassistant.data.Post;
import com.example.lvyouassistant.data.PostImages;
import com.example.lvyouassistant.data.Route;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

final class GuideDialogs {
    private GuideDialogs() {}

    static void message(Context context, int title, int message) {
        new MaterialAlertDialogBuilder(context).setTitle(title).setMessage(message)
                .setPositiveButton(R.string.close, null).show();
    }

    static void empty(ViewGroup container, int message) {
        TextView text = (TextView) LayoutInflater.from(container.getContext())
                .inflate(R.layout.item_empty, container, false);
        text.setText(message);
        container.addView(text);
    }

    static String postSummary(Context context, Post post) {
        return post.text.isEmpty() ? context.getString(R.string.photo_post_summary, post.photos.size()) : post.text;
    }

    static void showPhoto(MainActivity host, Post.Photo photo, String description) {
        ImageView image = (ImageView) host.getLayoutInflater().inflate(R.layout.dialog_photo, null);
        image.setContentDescription(description);
        PostPhotoLoader.show(image, photo, PostImages.FULL_EDGE);
        new MaterialAlertDialogBuilder(host).setTitle(description).setView(image)
                .setPositiveButton(R.string.close, null).show();
    }

    static void bindPostContent(MainActivity host, View view, Post post) {
        TextView body = view.findViewById(R.id.post_body);
        body.setText(post.text);
        body.setVisibility(post.text.isEmpty() ? View.GONE : View.VISIBLE);
        LinearLayout gallery = view.findViewById(R.id.post_gallery);
        gallery.removeAllViews();
        int count = post.photos.size();
        gallery.setVisibility(count == 0 ? View.GONE : View.VISIBLE);
        int height = count == 1 ? R.dimen.panorama_height : R.dimen.post_gallery_height;
        gallery.getLayoutParams().height = host.getResources().getDimensionPixelSize(height);
        for (int i = 0; i < count; i++) {
            Post.Photo photo = post.photos.get(i);
            int label = photo.uri == null ? R.string.photo_position : R.string.album_photo_position;
            String description = host.getString(label, host.store().authorName(post.author), i + 1);
            ImageView tile = (ImageView) host.getLayoutInflater().inflate(R.layout.item_post_photo, gallery, false);
            if (i > 0) {
                LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) tile.getLayoutParams();
                params.setMarginStart(host.getResources().getDimensionPixelSize(R.dimen.photo_gap));
            }
            tile.setContentDescription(description);
            PostPhotoLoader.show(tile, photo, count == 1 ? 768 : 384);
            tile.setOnClickListener(v -> showPhoto(host, photo, description));
            gallery.addView(tile);
        }
    }

    static void bindBadges(View root, Route route) {
        Context context = root.getContext();
        ((TextView) root.findViewById(R.id.route_type)).setText(route.type);
        TextView level = root.findViewById(R.id.route_level);
        int background = R.color.orange;
        int foreground = R.color.ink;
        if (route.level == R.string.hard) {
            background = R.color.red_dark;
            foreground = R.color.white;
        } else if (route.level == R.string.easy) {
            background = R.color.blue_dark;
            foreground = R.color.white;
        }
        level.setText(route.level);
        level.setTextColor(context.getColor(foreground));
        level.setBackgroundTintList(ColorStateList.valueOf(context.getColor(background)));
    }

    static void favorite(ImageButton button, GuideStore store, Route route) {
        boolean saved = store.saved(route);
        Context context = button.getContext();
        button.setImageResource(saved ? R.drawable.ic_heart_filled : R.drawable.ic_heart);
        button.setImageTintList(ColorStateList.valueOf(context.getColor(saved ? R.color.red : R.color.white)));
        button.setContentDescription(context.getString(saved ? R.string.unsave_route : R.string.save_route)
                + " · " + context.getString(route.name));
        button.setOnClickListener(v -> {
            store.toggleSaved(route);
            favorite(button, store, route);
        });
    }

    static void route(MainActivity host, Route route, Runnable onChange) {
        View view = host.getLayoutInflater().inflate(R.layout.dialog_route, null);
        ((ImageView) view.findViewById(R.id.detail_photo)).setImageResource(route.photo);
        ((TextView) view.findViewById(R.id.detail_place)).setText(route.place);
        bindBadges(view, route);
        String distance = host.getString(R.string.distance_format, route.km);
        ((TextView) view.findViewById(R.id.detail_meta)).setText(host.getString(R.string.route_tags, distance, host.getString(route.duration)));
        ((TextView) view.findViewById(R.id.detail_intro)).setText(route.description);
        new MaterialAlertDialogBuilder(host).setTitle(route.name).setView(view)
                .setNegativeButton(R.string.close, null)
                .setPositiveButton(host.store().saved(route) ? R.string.unsave_route : R.string.save_route, (dialog, which) -> {
                    host.store().toggleSaved(route);
                    onChange.run();
                }).show();
    }

    interface Submission {
        int submit(String text, int position);
    }

    static void entry(MainActivity host, int title, int hint, int button, int categoryLabel,
                      String[] options, int selected, Submission submission) {
        View form = host.getLayoutInflater().inflate(R.layout.dialog_entry, null);
        EditText input = form.findViewById(R.id.entry_text);
        input.setHint(hint);
        Spinner spinner = form.findViewById(R.id.entry_category);
        spinner.setAdapter(new ArrayAdapter<>(host, android.R.layout.simple_spinner_dropdown_item, options));
        spinner.setSelection(selected);
        ((TextView) form.findViewById(R.id.entry_category_label)).setText(categoryLabel);
        AlertDialog dialog = new MaterialAlertDialogBuilder(host).setTitle(title).setView(form)
                .setNegativeButton(R.string.cancel, null).setPositiveButton(button, null).create();
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String text = input.getText().toString().trim();
            int error = text.isEmpty() ? R.string.text_required : submission.submit(text, spinner.getSelectedItemPosition());
            if (error == 0) dialog.dismiss();
            else input.setError(host.getString(error));
        }));
        dialog.show();
    }

    static void contact(MainActivity host) {
        View form = host.getLayoutInflater().inflate(R.layout.dialog_entry, null);
        EditText input = form.findViewById(R.id.entry_text);
        input.setInputType(InputType.TYPE_CLASS_PHONE);
        input.setHint(R.string.emergency_contact);
        input.setText(host.store().contact());
        input.setSelection(input.length());
        ((TextView) form.findViewById(R.id.entry_category_label)).setText(R.string.contact_help);
        form.findViewById(R.id.entry_category).setVisibility(View.GONE);
        AlertDialog dialog = new MaterialAlertDialogBuilder(host).setTitle(R.string.emergency_contact).setView(form)
                .setNegativeButton(R.string.cancel, null).setPositiveButton(R.string.save, null).create();
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            if (!host.store().setContact(input.getText().toString())) {
                input.setError(host.getString(R.string.invalid_phone));
                return;
            }
            dialog.dismiss();
        }));
        dialog.show();
    }

    static void sos(MainActivity host) {
        String saved = host.store().contact();
        String number = GuideStore.dialableContact(saved);
        String message = number.isEmpty()
                ? host.getString(saved.isEmpty() ? R.string.sos_empty : R.string.sos_invalid_contact)
                : host.getString(R.string.sos_number, number);
        new MaterialAlertDialogBuilder(host).setTitle(R.string.sos).setMessage(message)
                .setNeutralButton(R.string.set_contact, (d, w) -> contact(host))
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.dial, (d, w) -> {
                    try {
                        host.startActivity(new Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null)));
                    } catch (ActivityNotFoundException unavailable) {
                        Toast.makeText(host, R.string.no_dialer, Toast.LENGTH_SHORT).show();
                    }
                }).show();
    }
}
