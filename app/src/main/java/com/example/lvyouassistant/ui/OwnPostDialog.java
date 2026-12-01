package com.example.lvyouassistant.ui;

import android.app.Dialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.DialogFragment;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.example.lvyouassistant.MainActivity;
import com.example.lvyouassistant.R;
import com.example.lvyouassistant.data.Post;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

public final class OwnPostDialog extends DialogFragment {
    static final String CHANGED = "own_post_changed";
    private View content;
    private Post post;
    private ComposePostDialog.Publisher writer;
    private boolean closing;

    static void open(Fragment parent, Post post) {
        if (post.author != Post.Author.SELF) return;
        Bundle args = new Bundle();
        args.putString("id", post.id);
        OwnPostDialog dialog = new OwnPostDialog();
        dialog.setArguments(args);
        dialog.show(parent.getChildFragmentManager(), "own_post");
    }

    private MainActivity host() { return (MainActivity) requireActivity(); }

    @Override public void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        writer = new ViewModelProvider(this).get(ComposePostDialog.Publisher.class);
        writer.status.observe(this, status -> {
            if (status == ComposePostDialog.Status.SAVED) closeRemoved();
            if (status == ComposePostDialog.Status.ERROR || status == ComposePostDialog.Status.CHANGED) {
                int error = status == ComposePostDialog.Status.CHANGED ? R.string.post_changed : R.string.delete_post_failed;
                Toast.makeText(requireContext(), error, Toast.LENGTH_SHORT).show();
                refresh();
            }
            enableActions(status != ComposePostDialog.Status.SAVING);
        });
        getChildFragmentManager().setFragmentResultListener(ComposePostDialog.PUBLISHED, this, (key, result) -> {
            refresh();
            getParentFragmentManager().setFragmentResult(CHANGED, new Bundle());
        });
    }

    @NonNull @Override public Dialog onCreateDialog(@Nullable Bundle state) {
        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(requireContext());
        content = LayoutInflater.from(builder.getContext()).inflate(R.layout.dialog_post_detail, null);
        content.findViewById(R.id.edit_post).setOnClickListener(v -> ComposePostDialog.edit(this, post));
        content.findViewById(R.id.detail_share).setOnClickListener(v -> CommunityFragment.sharePost(host(), post));
        content.findViewById(R.id.delete_post).setOnClickListener(v -> {
            Post selected = post;
            new MaterialAlertDialogBuilder(requireContext()).setTitle(R.string.delete_post_title)
                    .setMessage(R.string.delete_post_detail)
                    .setNegativeButton(R.string.cancel, null)
                    .setPositiveButton(R.string.delete_post, (d, which) -> writer.write(store -> store.deletePost(selected)))
                    .show();
        });
        refresh();
        return builder.setTitle(host().store().name()).setView(content)
                .setNeutralButton(R.string.comments, (d, which) ->
                        CommentsDialog.open(getParentFragmentManager(), post, null))
                .setPositiveButton(R.string.close, null).create();
    }

    private void refresh() {
        post = host().store().ownPost(requireArguments().getString("id"));
        if (post == null) closeRemoved();
        else if (content != null) GuideDialogs.bindPostContent(host(), content, post);
    }

    private void enableActions(boolean enabled) {
        setCancelable(enabled);
        if (content == null) return;
        content.findViewById(R.id.edit_post).setEnabled(enabled && post != null);
        content.findViewById(R.id.delete_post).setEnabled(enabled && post != null);
        content.findViewById(R.id.detail_share).setEnabled(enabled && post != null);
        AlertDialog dialog = (AlertDialog) getDialog();
        if (dialog != null && dialog.getButton(AlertDialog.BUTTON_POSITIVE) != null) {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(enabled);
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setEnabled(enabled && post != null);
        }
    }

    private void closeRemoved() {
        if (!isResumed() || closing || getParentFragmentManager().isStateSaved()) return;
        closing = true;
        getParentFragmentManager().setFragmentResult(CHANGED, new Bundle());
        dismiss();
    }

    @Override public void onResume() {
        super.onResume();
        if (post == null || writer.status.getValue() == ComposePostDialog.Status.SAVED) closeRemoved();
        else enableActions(writer.status.getValue() != ComposePostDialog.Status.SAVING);
    }

    @Override public void onDestroyView() {
        content = null;
        super.onDestroyView();
    }
}
