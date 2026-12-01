package com.example.lvyouassistant.ui;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.lvyouassistant.MainActivity;
import com.example.lvyouassistant.R;
import com.example.lvyouassistant.data.Post;
import com.example.lvyouassistant.data.PostShareProvider;
import com.google.android.material.tabs.TabLayout;

import java.io.IOException;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.TimeUnit;

public final class CommunityFragment extends GuideFragment {
    private static final int RECOMMENDED = 0, LATEST = 1, FOLLOWING = 2, MY_POSTS = 3;
    private static final int[] TABS = {R.string.recommend, R.string.latest, R.string.following, R.string.my_posts};
    private int selected;

    public CommunityFragment() {
        super(R.layout.fragment_community);
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        super.onViewCreated(view, state);
        getChildFragmentManager().setFragmentResultListener(HikerProfileDialog.FOLLOW_CHANGED,
                getViewLifecycleOwner(), (key, result) -> render());
        getChildFragmentManager().setFragmentResultListener(OwnPostDialog.CHANGED,
                getViewLifecycleOwner(), (key, result) -> render());
        selected = state == null ? RECOMMENDED : state.getInt("feed");
        toolbar(view, R.string.community_title, true, R.drawable.ic_plus, R.string.publish_post, () -> ComposePostDialog.open(this));
        ImageButton action = view.findViewById(R.id.toolbar_action);
        action.setBackgroundResource(R.drawable.bg_add_post);
        action.setImageTintList(ColorStateList.valueOf(requireContext().getColor(R.color.white)));
        TabLayout tabs = view.findViewById(R.id.feed_tabs);
        for (int i = 0; i < TABS.length; i++) tabs.addTab(tabs.newTab().setText(TABS[i]), i == selected);
        tabs.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override public void onTabSelected(TabLayout.Tab tab) {
                selected = tab.getPosition();
                render();
                ((ScrollView) view.findViewById(R.id.feed_scroll)).scrollTo(0, 0);
            }
            @Override public void onTabUnselected(TabLayout.Tab tab) {}
            @Override public void onTabReselected(TabLayout.Tab tab) {}
        });
        getChildFragmentManager().setFragmentResultListener(ComposePostDialog.PUBLISHED, getViewLifecycleOwner(), (key, result) -> {
            if (selected == LATEST || selected == MY_POSTS) {
                render();
                ((ScrollView) view.findViewById(R.id.feed_scroll)).scrollTo(0, 0);
            } else {
                tabs.selectTab(tabs.getTabAt(LATEST));
            }
        });
    }

    private List<Post> visiblePosts() {
        if (selected == MY_POSTS) return store().postsBy(Post.Author.SELF);
        List<Post> posts = store().posts();
        if (selected == FOLLOWING) posts.removeIf(post -> !store().follows(post.author));
        if (selected == RECOMMENDED) posts.sort(Comparator.comparingInt((Post post) -> post.baseLikes).reversed());
        else posts.sort(Comparator.comparingLong((Post post) -> post.created).reversed());
        return posts;
    }

    private void render() {
        if (getView() == null) return;
        LinearLayout list = requireView().findViewById(R.id.feed_list);
        list.removeAllViews();
        for (Post post : visiblePosts()) {
            View row = getLayoutInflater().inflate(R.layout.item_post, list, false);
            ((ImageView) row.findViewById(R.id.post_avatar)).setImageResource(post.author.avatar);
            String authorName = store().authorName(post.author);
            ((TextView) row.findViewById(R.id.post_author)).setText(authorName);
            View identity = row.findViewById(R.id.post_identity);
            identity.setContentDescription(getString(R.string.view_hiker_profile, authorName));
            identity.setOnClickListener(v -> HikerProfileDialog.open(this, post.author));
            ((TextView) row.findViewById(R.id.post_time)).setText(relativeTime(post.created));
            TextView follow = row.findViewById(R.id.post_follow);
            if (post.author == Post.Author.SELF) {
                follow.setVisibility(View.GONE);
                View manage = row.findViewById(R.id.post_manage);
                manage.setVisibility(View.VISIBLE);
                manage.setOnClickListener(v -> OwnPostDialog.open(this, post));
            }
            else {
                follow.setText(store().follows(post.author) ? R.string.followed : R.string.following);
                follow.setOnClickListener(v -> {
                    store().toggleFollow(post.author);
                    render();
                });
            }
            GuideDialogs.bindPostContent(host(), row, post);
            TextView like = row.findViewById(R.id.post_like);
            bindLike(like, post);
            like.setOnClickListener(v -> {
                store().toggleLike(post);
                bindLike(like, post);
            });
            TextView replies = row.findViewById(R.id.post_comments);
            bindComments(replies, post);
            replies.setOnClickListener(v -> CommentsDialog.open(getChildFragmentManager(), post, null));
            row.findViewById(R.id.post_share).setOnClickListener(v -> sharePost(host(), post));
            list.addView(row);
        }
        if (list.getChildCount() == 0) {
            GuideDialogs.empty(list, selected == MY_POSTS ? R.string.community_own_empty : R.string.follow_empty);
        }
    }

    static void sharePost(MainActivity host, Post post) {
        String author = host.store().authorName(post.author);
        new Thread(() -> {
            try {
                Intent share = PostShareProvider.createIntent(host, post, author);
                host.runOnUiThread(() -> {
                    if (!host.isFinishing() && !host.isDestroyed()) {
                        host.startActivity(Intent.createChooser(share, host.getString(R.string.share)));
                    }
                });
            } catch (IOException | RuntimeException unreadable) {
                host.runOnUiThread(() -> Toast.makeText(host, R.string.photo_unavailable, Toast.LENGTH_SHORT).show());
            }
        }, "share-post").start();
    }

    private void bindLike(TextView view, Post post) {
        boolean liked = store().likes(post);
        int value = post.baseLikes + (liked ? 1 : 0);
        view.setText(String.valueOf(value));
        view.setCompoundDrawablesRelativeWithIntrinsicBounds(liked ? R.drawable.ic_heart_filled : R.drawable.ic_heart, 0, 0, 0);
        view.setContentDescription(getString(R.string.like_count, getString(liked ? R.string.unlike : R.string.like), value));
    }

    private void bindComments(TextView view, Post post) {
        int value = store().comments(post).size();
        view.setText(String.valueOf(value));
        view.setContentDescription(getString(R.string.comment_count, value));
    }

    private String relativeTime(long timestamp) {
        long minutes = Math.max(0, TimeUnit.MILLISECONDS.toMinutes(System.currentTimeMillis() - timestamp));
        if (minutes == 0) return getString(R.string.time_now);
        if (minutes < 60) return getString(R.string.time_mins, minutes);
        long hours = minutes / 60;
        if (hours < 24) return getString(R.string.time_hours, hours);
        return hours < 48 ? getString(R.string.yesterday) : getString(R.string.time_days, hours / 24);
    }

    @Override public void onResume() {
        super.onResume();
        render();
    }

    @Override public void onSaveInstanceState(@NonNull Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("feed", selected);
    }
}
