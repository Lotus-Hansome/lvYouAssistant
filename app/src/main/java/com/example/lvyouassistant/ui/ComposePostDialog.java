package com.example.lvyouassistant.ui;

import android.app.Application;
import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.ContentResolver;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts.PickMultipleVisualMedia;
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.DialogFragment;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModelProvider;

import com.example.lvyouassistant.MainActivity;
import com.example.lvyouassistant.R;
import com.example.lvyouassistant.data.GuideStore;
import com.example.lvyouassistant.data.Post;
import com.example.lvyouassistant.data.Route;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class ComposePostDialog extends DialogFragment {
    static final String PUBLISHED = "post_published";
    private static final String TAG = "compose_post";
    private final ArrayList<Uri> selection = new ArrayList<>();
    private final ActivityResultLauncher<PickVisualMediaRequest> pickOne = registerForActivityResult(
            new PickVisualMedia(), uri -> {
                if (uri != null) addSelection(Collections.singletonList(uri));
            });
    private final ActivityResultLauncher<PickVisualMediaRequest> pickSeveral = registerForActivityResult(
            new PickMultipleVisualMedia(Post.MAX_PHOTOS), this::addSelection);
    private String draftText = "";
    private Route route;
    private View form;
    private Publisher publisher;
    private boolean delivered;
    private boolean restoredDraft;

    static void open(Fragment parent) {
        showEditor(parent, null);
    }

    static void edit(Fragment parent, Post post) {
        if (post.author == Post.Author.SELF) showEditor(parent, post);
    }

    private static void showEditor(Fragment parent, @Nullable Post post) {
        FragmentManager manager = parent.getChildFragmentManager();
        if (manager.findFragmentByTag(TAG) != null) return;
        ComposePostDialog dialog = new ComposePostDialog();
        Bundle args = new Bundle();
        String operation = UUID.randomUUID().toString();
        args.putString("post_id", post == null ? operation : post.id);
        args.putString("operation", operation);
        if (post != null) {
            args.putString("revision", post.revision);
            args.putString("text", post.text);
            if (post.route != null) args.putString("route", post.route.id);
            ArrayList<String> photos = new ArrayList<>();
            for (Post.Photo photo : post.photos) if (photo.uri != null) photos.add(photo.uri.toString());
            args.putStringArrayList("photos", photos);
        }
        dialog.setArguments(args);
        dialog.show(manager, TAG);
    }

    @Override public void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        publisher = new ViewModelProvider(this).get(Publisher.class);
        restoredDraft = state != null;
        Bundle draft = restoredDraft ? state : requireArguments();
        draftText = draft.getString("text", "");
        route = Route.find(draft.getString("route", ""));
        ArrayList<String> saved = draft.getStringArrayList("photos");
        if (saved != null) for (String source : saved) selection.add(Uri.parse(source));
        publisher.status.observe(this, this::showState);
    }

    @NonNull @Override public Dialog onCreateDialog(@Nullable Bundle state) {
        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(requireContext());
        form = LayoutInflater.from(builder.getContext()).inflate(R.layout.dialog_compose_post, null);
        EditText text = form.findViewById(R.id.entry_text);
        text.setText(draftText);
        form.findViewById(R.id.draft_album).setOnClickListener(v -> openPicker());
        form.findViewById(R.id.draft_route).setOnClickListener(v -> chooseRoute());
        renderPhotos();
        return builder.setTitle(editing() ? R.string.edit_post : R.string.publish_post).setView(form)
                .setNegativeButton(R.string.cancel, null).setPositiveButton(submitLabel(), null).create();
    }

    private boolean editing() { return requireArguments().containsKey("revision"); }

    private int submitLabel() { return editing() ? R.string.save : R.string.publish; }

    private String operation() {
        return requireArguments().getString("operation", requireArguments().getString("post_id"));
    }

    @Override public void onStart() {
        super.onStart();
        AlertDialog dialog = (AlertDialog) requireDialog();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> submit());
        if (restoredDraft) {
            restoredDraft = false;
            if (publisher.status.getValue() == Status.IDLE
                    && ((MainActivity) requireActivity()).store().hasSaved(requireArguments().getString("post_id"), operation())) {
                publisher.status.setValue(Status.SAVED);
            }
        }
        showState(publisher.status.getValue());
    }

    @Override public void onResume() {
        super.onResume();
        if (publisher.status.getValue() == Status.SAVED) showState(Status.SAVED);
    }

    private int photoCount() {
        return selection.size() + (route == null ? 0 : 1);
    }

    private void openPicker() {
        int remaining = Post.MAX_PHOTOS - photoCount();
        if (remaining <= 0) return;
        PickVisualMediaRequest.Builder request = new PickVisualMediaRequest.Builder()
                .setMediaType(PickVisualMedia.ImageOnly.INSTANCE);
        try {
            if (remaining == 1) pickOne.launch(request.build());
            else pickSeveral.launch(request.setMaxItems(remaining).setOrderedSelection(true).build());
        } catch (ActivityNotFoundException unavailable) {
            feedback(getString(R.string.photo_picker_unavailable));
        }
    }

    private void addSelection(List<Uri> picked) {
        if (picked.isEmpty()) return;
        boolean overflow = false;
        for (Uri uri : picked) {
            if (!ContentResolver.SCHEME_CONTENT.equals(uri.getScheme()) || selection.contains(uri)) continue;
            if (photoCount() == Post.MAX_PHOTOS) {
                overflow = true;
                break;
            }
            selection.add(uri);
        }
        if (form != null) {
            renderPhotos();
            feedback(overflow ? getString(R.string.photo_limit, Post.MAX_PHOTOS) : "");
        }
    }

    private void chooseRoute() {
        String[] options = new String[Route.ALL.size() + 1];
        options[0] = getString(R.string.no_photo);
        for (int i = 0; i < Route.ALL.size(); i++) options[i + 1] = getString(Route.ALL.get(i).name);
        new MaterialAlertDialogBuilder(requireContext()).setTitle(R.string.attach_route)
                .setSingleChoiceItems(options, Route.ALL.indexOf(route) + 1, (dialog, index) -> {
                    route = index == 0 ? null : Route.ALL.get(index - 1);
                    renderPhotos();
                    feedback("");
                    dialog.dismiss();
                }).setNegativeButton(R.string.cancel, null).show();
    }

    private void renderPhotos() {
        LinearLayout gallery = form.findViewById(R.id.draft_photos);
        gallery.removeAllViews();
        if (route != null) addThumbnail(gallery, new Post.Photo(route.photo));
        for (Uri uri : selection) addThumbnail(gallery, new Post.Photo(uri));
        gallery.setVisibility(photoCount() == 0 ? View.GONE : View.VISIBLE);
        ((TextView) form.findViewById(R.id.draft_photo_count)).setText(getString(R.string.draft_photo_count, photoCount(), Post.MAX_PHOTOS));
        enableControls(publisher.status.getValue() != Status.SAVING);
    }

    private void addThumbnail(LinearLayout gallery, Post.Photo photo) {
        int position = gallery.getChildCount() + 1;
        View tile = LayoutInflater.from(gallery.getContext()).inflate(R.layout.item_draft_photo, gallery, false);
        if (position > 1) {
            LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) tile.getLayoutParams();
            params.setMarginStart(getResources().getDimensionPixelSize(R.dimen.photo_gap));
        }
        String description = getString(R.string.draft_photo_position, position);
        ImageView image = tile.findViewById(R.id.draft_thumbnail);
        image.setContentDescription(description);
        PostPhotoLoader.show(image, photo, 384);
        image.setOnClickListener(v -> GuideDialogs.showPhoto((MainActivity) requireActivity(), photo, description));
        View remove = tile.findViewById(R.id.draft_remove);
        remove.setContentDescription(getString(R.string.remove_draft_photo, position));
        remove.setOnClickListener(v -> {
            if (photo.uri == null) route = null;
            else selection.remove(photo.uri);
            renderPhotos();
            feedback("");
        });
        gallery.addView(tile);
    }

    private void submit() {
        String text = ((EditText) form.findViewById(R.id.entry_text)).getText().toString().trim();
        if (text.isEmpty() && photoCount() == 0) {
            feedback(getString(R.string.post_content_required));
            return;
        }
        String id = requireArguments().getString("post_id");
        String revision = requireArguments().getString("revision");
        String token = operation();
        Route selectedRoute = route;
        List<Uri> photos = new ArrayList<>(selection);
        publisher.write(store -> {
            if (revision == null) store.publish(id, text, selectedRoute, photos);
            else store.editPost(id, revision, token, text, selectedRoute, photos);
        });
    }

    private void feedback(String message) {
        TextView label = form.findViewById(R.id.draft_feedback);
        label.setText(message);
        label.setVisibility(message.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private void enableControls(boolean enabled) {
        form.findViewById(R.id.entry_text).setEnabled(enabled);
        form.findViewById(R.id.draft_album).setEnabled(enabled && photoCount() < Post.MAX_PHOTOS);
        form.findViewById(R.id.draft_route).setEnabled(enabled && (route != null || photoCount() < Post.MAX_PHOTOS));
        LinearLayout gallery = form.findViewById(R.id.draft_photos);
        for (int i = 0; i < gallery.getChildCount(); i++) {
            gallery.getChildAt(i).findViewById(R.id.draft_remove).setEnabled(enabled);
            gallery.getChildAt(i).findViewById(R.id.draft_thumbnail).setEnabled(enabled);
        }
    }

    private void showState(Status state) {
        if (form == null || getDialog() == null) return;
        if (state == Status.SAVED) {
            if (isResumed() && !delivered && !getParentFragmentManager().isStateSaved()) {
                delivered = true;
                getParentFragmentManager().setFragmentResult(PUBLISHED, new Bundle());
                dismiss();
            }
            return;
        }
        boolean enabled = state != Status.SAVING;
        setCancelable(enabled);
        enableControls(enabled);
        AlertDialog dialog = (AlertDialog) getDialog();
        if (dialog.getButton(AlertDialog.BUTTON_POSITIVE) != null) {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(enabled);
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setText(enabled ? submitLabel() : R.string.saving_post);
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setEnabled(enabled);
        }
        if (state == Status.CHANGED) feedback(getString(R.string.post_changed));
        else if (state == Status.ERROR) feedback(getString(R.string.post_save_failed));
        else if (!enabled) feedback("");
    }

    @Override public void onSaveInstanceState(@NonNull Bundle out) {
        super.onSaveInstanceState(out);
        if (form != null) draftText = ((EditText) form.findViewById(R.id.entry_text)).getText().toString();
        out.putString("text", draftText);
        if (route != null) out.putString("route", route.id);
        ArrayList<String> sources = new ArrayList<>();
        for (Uri uri : selection) sources.add(uri.toString());
        out.putStringArrayList("photos", sources);
    }

    @Override public void onDestroyView() {
        super.onDestroyView();
        form = null;
    }

    enum Status { IDLE, SAVING, SAVED, CHANGED, ERROR }

    interface Change {
        void apply(GuideStore store) throws IOException;
    }

    public static final class Publisher extends AndroidViewModel {
        final MutableLiveData<Status> status = new MutableLiveData<>(Status.IDLE);
        private final ExecutorService worker = Executors.newSingleThreadExecutor();

        public Publisher(@NonNull Application app) { super(app); }

        void write(Change change) {
            if (status.getValue() == Status.SAVING || status.getValue() == Status.SAVED) return;
            status.setValue(Status.SAVING);
            worker.execute(() -> {
                try {
                    change.apply(new GuideStore(getApplication()));
                    status.postValue(Status.SAVED);
                } catch (GuideStore.StalePostException stale) {
                    status.postValue(Status.CHANGED);
                } catch (IOException | RuntimeException failure) {
                    status.postValue(Status.ERROR);
                }
            });
        }

        @Override protected void onCleared() { worker.shutdown(); }
    }
}
