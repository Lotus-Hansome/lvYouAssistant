package com.example.lvyouassistant.data;

import android.content.Context;
import android.content.SharedPreferences;

import com.example.lvyouassistant.R;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.TimeUnit;

public final class MessageStore {
    public enum Kind { LIKE, COMMENT, FOLLOW }

    public static final class Notice {
        public final String id, postId, commentId, preview;
        public final Post.Author actor;
        public final Kind kind;
        public final long time;
        public final boolean unread;

        private Notice(JSONObject entry, boolean unread) {
            id = entry.optString("id");
            actor = Post.Author.valueOf(entry.optString("actor"));
            kind = Kind.valueOf(entry.optString("kind"));
            postId = entry.optString("postId", null);
            commentId = entry.optString("commentId", null);
            preview = entry.optString("preview");
            time = entry.optLong("time");
            this.unread = unread;
        }
    }

    public static final class Message {
        public final String text;
        public final long time;
        public final boolean outgoing;

        private Message(JSONObject entry) {
            text = entry.optString("text");
            time = entry.optLong("time");
            outgoing = entry.optBoolean("outgoing");
        }
    }

    private final Context context;
    private final SharedPreferences prefs;

    public MessageStore(Context context, GuideStore guide) {
        this.context = context.getApplicationContext();
        prefs = this.context.getSharedPreferences("guide_messages", Context.MODE_PRIVATE);
        synchronized (prefs) {
            if (!prefs.contains("notices")) initialize(guide);
        }
    }

    private void initialize(GuideStore guide) {
        long now = System.currentTimeMillis();
        long minute = TimeUnit.MINUTES.toMillis(1);
        JSONArray notices = new JSONArray();
        Post lake = guide.ownPost("lake");
        try {
            if (lake != null) {
                String preview = lake.text.isEmpty()
                        ? context.getString(R.string.photo_post_summary, lake.photos.size()) : lake.text;
                notices.put(notice("lake-like", Kind.LIKE, Post.Author.WALKER, lake.id, null, preview, now - 15 * minute));
                for (Post.Comment comment : guide.comments(lake)) {
                    if (comment.author == Post.Author.DEER) {
                        notices.put(notice("lake-comment", Kind.COMMENT, comment.author, lake.id,
                                comment.id, comment.text, now - 40 * minute));
                        break;
                    }
                }
            }
            notices.put(notice("deer-follow", Kind.FOLLOW, Post.Author.DEER, null, null,
                    guide.authorBio(Post.Author.DEER), now - 90 * minute));
            long greetingTime = now - 30 * minute;
            JSONArray greeting = new JSONArray().put(message(context.getString(R.string.sample_chat_greeting),
                    greetingTime, false));
            prefs.edit().putString("notices", notices.toString())
                    .putString("chat." + Post.Author.WALKER, greeting.toString())
                    .putLong("latest." + Post.Author.WALKER, greetingTime)
                    .putInt("unread." + Post.Author.WALKER, 1).apply();
        } catch (JSONException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    private static JSONObject notice(String id, Kind kind, Post.Author actor, String postId,
                                     String commentId, String preview, long time) throws JSONException {
        return new JSONObject().put("id", id).put("kind", kind.name()).put("actor", actor.name())
                .put("postId", postId).put("commentId", commentId).put("preview", preview).put("time", time);
    }

    private static JSONObject message(String text, long time, boolean outgoing) throws JSONException {
        return new JSONObject().put("text", text).put("time", time).put("outgoing", outgoing);
    }

    private JSONArray entries(String key) {
        try {
            return new JSONArray(prefs.getString(key, "[]"));
        } catch (JSONException malformed) {
            return new JSONArray();
        }
    }

    public List<Notice> notices() {
        List<Notice> result = new ArrayList<>();
        JSONArray entries = entries("notices");
        for (int i = 0; i < entries.length(); i++) {
            JSONObject entry = entries.optJSONObject(i);
            if (entry != null) {
                result.add(new Notice(entry, !prefs.getBoolean("read." + entry.optString("id"), false)));
            }
        }
        return result;
    }

    public int unreadNotices() {
        int count = 0;
        for (Notice notice : notices()) if (notice.unread) count++;
        return count;
    }

    public void readNotice(String id) {
        prefs.edit().putBoolean("read." + id, true).apply();
    }

    public List<Post.Author> conversations() {
        List<Post.Author> peers = new ArrayList<>();
        for (Post.Author peer : Post.Author.values()) {
            if (peer != Post.Author.SELF && prefs.contains("latest." + peer)) peers.add(peer);
        }
        peers.sort(Comparator.comparingLong((Post.Author peer) -> prefs.getLong("latest." + peer, 0)).reversed());
        return peers;
    }

    public List<Message> messages(Post.Author peer) {
        List<Message> result = new ArrayList<>();
        JSONArray entries = entries("chat." + peer);
        for (int i = 0; i < entries.length(); i++) {
            JSONObject entry = entries.optJSONObject(i);
            if (entry != null) result.add(new Message(entry));
        }
        return result;
    }

    public int unreadMessages() {
        int count = 0;
        for (Post.Author peer : Post.Author.values()) count += unreadMessages(peer);
        return count;
    }

    public int unreadMessages(Post.Author peer) {
        return prefs.getInt("unread." + peer, 0);
    }

    public void readConversation(Post.Author peer) {
        synchronized (prefs) {
            if (unreadMessages(peer) > 0) prefs.edit().putInt("unread." + peer, 0).apply();
        }
    }

    public void send(Post.Author peer, String text) {
        if (peer == null || peer == Post.Author.SELF || text == null || text.trim().isEmpty()) return;
        synchronized (prefs) {
            String chatKey = "chat." + peer;
            JSONArray chat = entries(chatKey);
            long now = System.currentTimeMillis();
            for (Post.Author author : Post.Author.values()) {
                now = Math.max(now, prefs.getLong("latest." + author, 0) + 1);
            }
            int reply = peer == Post.Author.WALKER ? R.string.sample_chat_walker_reply : R.string.sample_chat_deer_reply;
            try {
                chat.put(message(text.trim(), now, true));
                chat.put(message(context.getString(reply), now + 1, false));
            } catch (JSONException impossible) {
                throw new IllegalStateException(impossible);
            }
            prefs.edit().putString(chatKey, chat.toString()).putLong("latest." + peer, now + 1)
                    .putInt("unread." + peer, unreadMessages(peer) + 1).apply();
        }
    }

    public void registerListener(SharedPreferences.OnSharedPreferenceChangeListener listener) {
        prefs.registerOnSharedPreferenceChangeListener(listener);
    }

    public void unregisterListener(SharedPreferences.OnSharedPreferenceChangeListener listener) {
        prefs.unregisterOnSharedPreferenceChangeListener(listener);
    }
}
