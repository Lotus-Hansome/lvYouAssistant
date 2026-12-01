package com.example.lvyouassistant.ui;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;

import com.example.lvyouassistant.MainActivity;
import com.example.lvyouassistant.R;
import com.example.lvyouassistant.data.MessageStore;
import com.example.lvyouassistant.data.Post;

import java.text.DateFormat;
import java.util.Date;

public final class ChatDialog extends FullScreenMessagePage {
    private static final String TAG = "private_chat";
    private Post.Author peer;

    public ChatDialog() {
        super(R.layout.dialog_chat);
    }

    public static void open(Fragment parent, Post.Author peer) {
        FragmentManager manager = parent.getChildFragmentManager();
        if (peer == Post.Author.SELF || manager.findFragmentByTag(TAG) != null) return;
        Bundle args = new Bundle();
        args.putString("peer", peer.name());
        ChatDialog dialog = new ChatDialog();
        dialog.setArguments(args);
        dialog.show(manager, TAG);
    }

    @Override public void onViewCreated(@NonNull View root, @Nullable Bundle state) {
        super.onViewCreated(root, state);
        MainActivity host = (MainActivity) requireActivity();
        MessageStore store = host.messages();
        peer = Post.Author.valueOf(requireArguments().getString("peer"));
        String name = host.store().authorName(peer);
        bindHeader(root, getString(R.string.chat_title, name));
        View header = root.findViewById(R.id.chat_header);
        View hint = root.findViewById(R.id.chat_simulation_hint);
        int headerHeight = getResources().getDimensionPixelSize(R.dimen.toolbar_height);
        // A landscape keyboard can leave room for only the composer and one message.
        root.findViewById(R.id.chat_content).addOnLayoutChangeListener((view, l, t, r, b, oldL, oldT, oldR, oldB) -> {
            int visibility = b - t < 2 * headerHeight ? View.GONE : View.VISIBLE;
            header.setVisibility(visibility);
            hint.setVisibility(visibility);
        });
        LayoutInflater inflater = LayoutInflater.from(root.getContext());
        ListView history = root.findViewById(R.id.chat_history);
        history.setEmptyView(root.findViewById(R.id.chat_empty));
        DateFormat timestamp = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT);
        ArrayAdapter<MessageStore.Message> adapter = new ArrayAdapter<MessageStore.Message>(
                root.getContext(), R.layout.item_chat_message, store.messages(peer)) {
            @NonNull @Override public View getView(int position, @Nullable View recycled, @NonNull ViewGroup parent) {
                LinearLayout row = recycled != null ? (LinearLayout) recycled
                        : (LinearLayout) inflater.inflate(R.layout.item_chat_message, parent, false);
                MessageStore.Message message = getItem(position);
                row.setGravity(message.outgoing ? Gravity.END : Gravity.START);
                TextView meta = row.findViewById(R.id.chat_message_meta);
                meta.setText(getString(R.string.chat_message_meta, message.outgoing ? getString(R.string.chat_self) : name,
                        timestamp.format(new Date(message.time))));
                TextView body = row.findViewById(R.id.chat_message_body);
                int color = message.outgoing ? R.color.green_pale : R.color.blue_pale;
                body.setBackgroundTintList(ColorStateList.valueOf(host.getColor(color)));
                body.setText(message.text);
                return row;
            }
        };
        history.setAdapter(adapter);
        if (state == null && !adapter.isEmpty()) {
            history.setSelection(adapter.getCount() - 1);
        }
        EditText input = root.findViewById(R.id.chat_input);
        root.findViewById(R.id.chat_send).setOnClickListener(v -> {
            String text = input.getText().toString().trim();
            if (text.matches("[\\s\\p{Z}]*")) {
                input.requestFocus();
                input.setError(getString(R.string.text_required));
                return;
            }
            store.send(peer, text);
            store.readConversation(peer);
            input.setText("");
            adapter.setNotifyOnChange(false);
            adapter.clear();
            adapter.addAll(store.messages(peer));
            adapter.notifyDataSetChanged();
            history.setSelection(adapter.getCount() - 1);
        });
    }

    @Override public void onResume() {
        super.onResume();
        ((MainActivity) requireActivity()).messages().readConversation(peer);
    }
}
