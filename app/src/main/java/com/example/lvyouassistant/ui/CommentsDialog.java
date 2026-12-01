package com.example.lvyouassistant.ui;

import android.app.Dialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.DialogFragment;
import androidx.fragment.app.FragmentManager;

import com.example.lvyouassistant.MainActivity;
import com.example.lvyouassistant.R;
import com.example.lvyouassistant.data.Post;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

public final class CommentsDialog extends DialogFragment {
    private Post post;
    private LinearLayout list;

    static void open(FragmentManager manager, Post post, @Nullable String commentId) {
        if (manager.findFragmentByTag("comments") != null) return;
        Bundle args = new Bundle();
        args.putString("post", post.id);
        args.putString("comment", commentId);
        CommentsDialog dialog = new CommentsDialog();
        dialog.setArguments(args);
        dialog.show(manager, "comments");
    }

    private MainActivity host() { return (MainActivity) requireActivity(); }

    @NonNull @Override public Dialog onCreateDialog(@Nullable Bundle state) {
        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(requireContext());
        String id = requireArguments().getString("post");
        for (Post candidate : host().store().posts()) {
            if (candidate.id.equals(id)) {
                post = candidate;
                break;
            }
        }
        builder.setTitle(R.string.comments).setNegativeButton(R.string.close, null);
        if (post == null) return builder.setMessage(R.string.inbox_post_deleted).create();
        View form = LayoutInflater.from(builder.getContext()).inflate(R.layout.dialog_comments, null);
        list = form.findViewById(R.id.comment_list);
        EditText input = form.findViewById(R.id.comment_entry);
        ScrollView scroll = form.findViewById(R.id.comments_scroll);
        String target = requireArguments().getString("comment");
        if (target != null) {
            View content = form.findViewById(R.id.comment_post);
            content.setVisibility(View.VISIBLE);
            GuideDialogs.bindPostContent(host(), content, post);
        }
        renderComments();
        getChildFragmentManager().setFragmentResultListener(HikerProfileDialog.FOLLOW_CHANGED, this,
                (key, result) -> getParentFragmentManager().setFragmentResult(key, result));
        AlertDialog dialog = builder.setView(form).setPositiveButton(R.string.send, null).create();
        dialog.setOnShowListener(d -> {
            if (target != null && state == null) {
                View row = list.findViewWithTag(target);
                if (row != null) scroll.post(() -> scroll.scrollTo(0, list.getTop() + row.getTop()));
            }
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                String text = input.getText().toString().trim();
                if (text.isEmpty()) {
                    input.setError(getString(R.string.text_required));
                    return;
                }
                host().store().addComment(post, text);
                input.setText("");
                changed();
                scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN));
            });
        });
        return dialog;
    }

    private void changed() {
        renderComments();
        getParentFragmentManager().setFragmentResult(OwnPostDialog.CHANGED, new Bundle());
    }

    private void renderComments() {
        list.removeAllViews();
        for (Post.Comment comment : host().store().comments(post)) {
            View row = LayoutInflater.from(list.getContext()).inflate(R.layout.item_comment, list, false);
            row.setTag(comment.id);
            if (comment.id.equals(requireArguments().getString("comment"))) {
                row.setBackgroundColor(requireContext().getColor(R.color.green_pale));
            }
            String name = host().store().authorName(comment.author);
            ImageButton avatar = row.findViewById(R.id.comment_avatar);
            avatar.setImageResource(comment.author.avatar);
            avatar.setContentDescription(getString(R.string.view_hiker_profile, name));
            avatar.setOnClickListener(v -> HikerProfileDialog.open(this, comment.author));
            TextView author = row.findViewById(R.id.comment_author);
            author.setText(name);
            author.setOnClickListener(v -> HikerProfileDialog.open(this, comment.author));
            ((TextView) row.findViewById(R.id.comment_body)).setText(comment.text);
            if (comment.author == Post.Author.SELF) {
                View delete = row.findViewById(R.id.comment_delete);
                delete.setVisibility(View.VISIBLE);
                delete.setContentDescription(getString(R.string.delete_comment_description, comment.text));
                delete.setOnClickListener(v -> new MaterialAlertDialogBuilder(requireContext())
                        .setTitle(R.string.delete_comment_confirm).setMessage(comment.text)
                        .setNegativeButton(R.string.cancel, null)
                        .setPositiveButton(R.string.delete_comment_action, (dialog, which) -> {
                            host().store().deleteComment(post, comment);
                            changed();
                        }).show());
            }
            list.addView(row);
        }
        if (list.getChildCount() == 0) GuideDialogs.empty(list, R.string.no_comments);
    }
}
