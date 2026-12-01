package com.example.lvyouassistant.ui;

import android.app.Dialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.DialogFragment;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;

import com.example.lvyouassistant.MainActivity;
import com.example.lvyouassistant.R;
import com.example.lvyouassistant.data.GuideStore;
import com.example.lvyouassistant.data.Post;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.List;

public final class HikerProfileDialog extends DialogFragment {
    static final String FOLLOW_CHANGED = "hiker_follow_changed";
    private static final String ARG_AUTHOR = "author";
    private static final String TAG = "hiker_profile";

    static void open(Fragment parent, Post.Author author) {
        FragmentManager manager = parent.getChildFragmentManager();
        if (manager.findFragmentByTag(TAG) != null) return;
        Bundle args = new Bundle();
        args.putString(ARG_AUTHOR, author.name());
        HikerProfileDialog dialog = new HikerProfileDialog();
        dialog.setArguments(args);
        dialog.show(manager, TAG);
    }

    @NonNull @Override public Dialog onCreateDialog(@Nullable Bundle savedState) {
        MainActivity host = (MainActivity) requireActivity();
        GuideStore store = host.store();
        Post.Author author = Post.Author.valueOf(requireArguments().getString(ARG_AUTHOR));
        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(requireContext());
        LayoutInflater inflater = LayoutInflater.from(builder.getContext());
        View view = inflater.inflate(R.layout.dialog_hiker_profile, null);
        ((ImageView) view.findViewById(R.id.hiker_avatar)).setImageResource(author.avatar);
        ((TextView) view.findViewById(R.id.hiker_name)).setText(store.authorName(author));
        TextView bio = view.findViewById(R.id.hiker_bio);
        String description = store.authorBio(author);
        bio.setText(description);
        bio.setVisibility(description.isEmpty() ? View.GONE : View.VISIBLE);
        bindRelationship(view, store, author);
        View message = view.findViewById(R.id.hiker_message);
        if (author == Post.Author.SELF) message.setVisibility(View.GONE);
        else message.setOnClickListener(v -> ChatDialog.open(this, author));

        List<Post> posts = store.postsBy(author);
        ((TextView) view.findViewById(R.id.hiker_posts_title)).setText(getString(R.string.recent_hiker_posts, posts.size()));
        LinearLayout list = view.findViewById(R.id.hiker_posts);
        for (Post post : posts) {
            View content = inflater.inflate(R.layout.view_post_content, list, false);
            GuideDialogs.bindPostContent(host, content, post);
            list.addView(content);
        }
        if (posts.isEmpty()) GuideDialogs.empty(list, R.string.no_hiker_posts);
        return builder.setView(view).setPositiveButton(R.string.close, null).create();
    }

    private void bindRelationship(View view, GuideStore store, Post.Author author) {
        MaterialButton button = view.findViewById(R.id.hiker_follow);
        TextView status = view.findViewById(R.id.hiker_relationship);
        if (author == Post.Author.SELF) {
            button.setVisibility(View.GONE);
            status.setVisibility(View.GONE);
            return;
        }
        boolean followed = store.follows(author);
        boolean fan = GuideStore.DEMO_FANS.contains(author);
        button.setText(followed ? R.string.unfollow : R.string.following);
        int relation = R.string.followed;
        if (fan) relation = followed ? R.string.mutual_follow : R.string.follows_you;
        status.setText(relation);
        status.setVisibility(followed || fan ? View.VISIBLE : View.GONE);
        button.setOnClickListener(v -> {
            store.toggleFollow(author);
            bindRelationship(view, store, author);
            getParentFragmentManager().setFragmentResult(FOLLOW_CHANGED, new Bundle());
        });
    }
}
