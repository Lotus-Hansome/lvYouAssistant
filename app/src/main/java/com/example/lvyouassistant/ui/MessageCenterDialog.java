package com.example.lvyouassistant.ui;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.lvyouassistant.MainActivity;
import com.example.lvyouassistant.R;
import com.example.lvyouassistant.data.MessageStore;
import com.example.lvyouassistant.data.Post;
import com.google.android.material.tabs.TabLayout;

import java.text.DateFormat;
import java.util.Date;
import java.util.List;

public final class MessageCenterDialog extends FullScreenMessagePage {
    private TabLayout tabs;
    private LinearLayout rows;
    private boolean showingChats;
    private final SharedPreferences.OnSharedPreferenceChangeListener listener = (prefs, key) -> render();
    private final DateFormat date = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT);

    public MessageCenterDialog() {
        super(R.layout.fragment_message_center);
    }

    private MainActivity host() { return (MainActivity) requireActivity(); }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        super.onViewCreated(view, state);
        bindHeader(view, getString(R.string.notifications));
        showingChats = state != null && state.getBoolean("chats");
        rows = view.findViewById(R.id.tab_rows);
        tabs = view.findViewById(R.id.list_tabs);
        tabs.addTab(tabs.newTab(), !showingChats);
        tabs.addTab(tabs.newTab(), showingChats);
        tabs.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override public void onTabSelected(TabLayout.Tab tab) {
                showingChats = tab.getPosition() == 1;
                render();
                ((View) rows.getParent()).scrollTo(0, 0);
            }
            @Override public void onTabUnselected(TabLayout.Tab tab) {}
            @Override public void onTabReselected(TabLayout.Tab tab) {}
        });
    }

    private void render() {
        MessageStore store = host().messages();
        setTabTitle(0, R.string.inbox_interactions, store.unreadNotices());
        setTabTitle(1, R.string.inbox_chats, store.unreadMessages());
        rows.removeAllViews();
        if (showingChats) {
            for (Post.Author peer : store.conversations()) {
                List<MessageStore.Message> history = store.messages(peer);
                MessageStore.Message last = history.get(history.size() - 1);
                addRow(peer, host().store().authorName(peer), last.text, last.time,
                        store.unreadMessages(peer), () -> ChatDialog.open(this, peer));
            }
        } else {
            for (MessageStore.Notice notice : store.notices()) {
                int title = R.string.inbox_followed;
                if (notice.kind == MessageStore.Kind.LIKE) title = R.string.inbox_liked;
                if (notice.kind == MessageStore.Kind.COMMENT) title = R.string.inbox_commented;
                addRow(notice.actor, getString(title, host().store().authorName(notice.actor)),
                        notice.preview, notice.time, notice.unread ? 1 : 0, () -> openNotice(notice));
            }
        }
        if (rows.getChildCount() == 0) {
            GuideDialogs.empty(rows, showingChats ? R.string.inbox_no_chats : R.string.inbox_no_interactions);
        }
    }

    private void setTabTitle(int index, int label, int count) {
        String name = getString(label);
        tabs.getTabAt(index).setText(count == 0 ? name : getString(R.string.inbox_tab_count, name, count));
    }

    private void addRow(Post.Author author, String title, String preview, long time, int unread, Runnable open) {
        View row = LayoutInflater.from(rows.getContext()).inflate(R.layout.item_inbox, rows, false);
        ((ImageView) row.findViewById(R.id.inbox_avatar)).setImageResource(author.avatar);
        ((TextView) row.findViewById(R.id.inbox_title)).setText(title);
        TextView body = row.findViewById(R.id.inbox_preview);
        body.setText(preview);
        body.setVisibility(preview.isEmpty() ? View.GONE : View.VISIBLE);
        ((TextView) row.findViewById(R.id.inbox_time)).setText(date.format(new Date(time)));
        TextView badge = row.findViewById(R.id.inbox_badge);
        badge.setVisibility(unread == 0 ? View.GONE : View.VISIBLE);
        badge.setText(showingChats ? String.valueOf(unread) : getString(R.string.inbox_unread));
        badge.setContentDescription(getString(R.string.inbox_unread_count, unread));
        row.setOnClickListener(v -> open.run());
        rows.addView(row);
    }

    private void openNotice(MessageStore.Notice notice) {
        if (notice.kind == MessageStore.Kind.FOLLOW) {
            HikerProfileDialog.open(this, notice.actor);
        } else {
            Post post = host().store().ownPost(notice.postId);
            if (post == null) {
                GuideDialogs.message(requireContext(), R.string.notifications, R.string.inbox_post_deleted);
            } else if (notice.kind == MessageStore.Kind.COMMENT) {
                CommentsDialog.open(getChildFragmentManager(), post, notice.commentId);
            } else {
                OwnPostDialog.open(this, post);
            }
        }
        host().messages().readNotice(notice.id);
    }

    @Override public void onStart() {
        super.onStart();
        host().messages().registerListener(listener);
        render();
    }

    @Override public void onStop() {
        host().messages().unregisterListener(listener);
        super.onStop();
    }

    @Override public void onSaveInstanceState(@NonNull Bundle out) {
        super.onSaveInstanceState(out);
        out.putBoolean("chats", showingChats);
    }
}
