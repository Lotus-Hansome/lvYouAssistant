package com.example.lvyouassistant.data;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.telephony.PhoneNumberUtils;

import com.example.lvyouassistant.R;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

public final class GuideStore {
    private static final Object POST_WRITES = new Object();
    private static final Set<String> INITIAL_SAVED = new HashSet<>(Arrays.asList("lugu", "camp"));
    private static final Set<String> INITIAL_FOLLOWING = Collections.singleton(Post.Author.WALKER.name());
    public static final List<Post.Author> DEMO_FANS =
            Collections.unmodifiableList(Arrays.asList(Post.Author.WALKER, Post.Author.DEER));

    private final Context context;
    private final SharedPreferences prefs;
    private final long firstVisit;

    public GuideStore(Context context) {
        this.context = context.getApplicationContext();
        prefs = this.context.getSharedPreferences("outdoor_guide", Context.MODE_PRIVATE);
        firstVisit = prefs.getLong("first_visit", System.currentTimeMillis());
        if (!prefs.contains("first_visit")) prefs.edit().putLong("first_visit", firstVisit).apply();
        initializeSamplePost();
    }

    private void initializeSamplePost() {
        if (prefs.getBoolean("lake_initialized", false)) return;
        synchronized (POST_WRITES) {
            if (prefs.getBoolean("lake_initialized", false)) return;
            JSONArray entries = list("posts");
            try {
                entries.put(new JSONObject().put("id", "lake").put("route", Route.LAKE.id)
                        .put("text", context.getString(R.string.sample_post_lake))
                        .put("time", firstVisit - TimeUnit.DAYS.toMillis(3)).put("baseLikes", 19));
            } catch (JSONException impossible) {
                throw new IllegalStateException(impossible);
            }
            prefs.edit().putString("posts", entries.toString()).putBoolean("lake_initialized", true).apply();
        }
    }

    public boolean saved(Route route) {
        return prefs.getStringSet("saved_routes", INITIAL_SAVED).contains(route.id);
    }

    public void toggleSaved(Route route) {
        toggleSet("saved_routes", INITIAL_SAVED, route.id);
    }

    public List<Route> savedRoutes() {
        List<Route> saved = new ArrayList<>();
        for (Route route : Route.ALL) if (saved(route)) saved.add(route);
        return saved;
    }

    public boolean likes(Post post) {
        return prefs.getBoolean("likes." + post.id, false);
    }

    public void toggleLike(Post post) {
        synchronized (prefs) {
            if (postExists(post)) prefs.edit().putBoolean("likes." + post.id, !likes(post)).apply();
        }
    }

    private boolean postExists(Post post) {
        return post.author != Post.Author.SELF || indexOfPost(list("posts"), post.id) >= 0;
    }

    public boolean follows(Post.Author author) {
        return prefs.getStringSet("following", INITIAL_FOLLOWING).contains(author.name());
    }

    public void toggleFollow(Post.Author author) {
        if (author != Post.Author.SELF) toggleSet("following", INITIAL_FOLLOWING, author.name());
    }

    private void toggleSet(String key, Set<String> initial, String value) {
        Set<String> next = new HashSet<>(prefs.getStringSet(key, initial));
        if (!next.remove(value)) next.add(value);
        prefs.edit().putStringSet(key, next).apply();
    }

    public List<Post.Author> following() {
        List<Post.Author> authors = new ArrayList<>();
        for (Post.Author author : Post.Author.values()) if (follows(author)) authors.add(author);
        return authors;
    }

    public String authorName(Post.Author author) {
        return author == Post.Author.SELF ? name() : context.getString(author.label);
    }

    public String authorBio(Post.Author author) {
        return author == Post.Author.SELF ? bio() : context.getString(author.bio);
    }

    public List<Post> postsBy(Post.Author author) {
        List<Post> result = posts();
        result.removeIf(post -> post.author != author);
        result.sort(Comparator.comparingLong((Post post) -> post.created).reversed());
        return result;
    }

    public List<Post> posts() {
        List<Post> result = new ArrayList<>();
        result.add(new Post("ridge", Post.Author.WALKER, context.getString(R.string.sample_post_ridge),
                firstVisit - TimeUnit.HOURS.toMillis(2), 126,
                R.drawable.photo_ridge, R.drawable.photo_clouds, R.drawable.photo_sunset));
        result.add(new Post("summit", Post.Author.DEER, context.getString(R.string.sample_post_summit),
                firstVisit - TimeUnit.DAYS.toMillis(1), 98, R.drawable.photo_summit));
        JSONArray entries = list("posts");
        for (int i = 0; i < entries.length(); i++) {
            JSONObject entry = entries.optJSONObject(i);
            if (entry != null) result.add(readPost(entry));
        }
        return result;
    }

    private Post readPost(JSONObject entry) {
        String id = entry.optString("id");
        Route route = Route.find(entry.optString("route"));
        List<Post.Photo> photos = new ArrayList<>();
        if (route != null) photos.add(new Post.Photo(route.photo));
        for (Uri uri : filePhotos(entry)) photos.add(new Post.Photo(uri));
        return new Post(id, Post.Author.SELF, entry.optString("text"), entry.optLong("time"),
                entry.optInt("baseLikes"), photos, route, entry.optString("revision", id));
    }

    private List<Uri> filePhotos(JSONObject entry) {
        List<Uri> photos = new ArrayList<>();
        int limit = Route.find(entry.optString("route")) == null ? Post.MAX_PHOTOS : Post.MAX_PHOTOS - 1;
        int count = Math.min(entry.optInt("photoCount"), limit);
        String mediaId = entry.optString("mediaId", entry.optString("id"));
        for (int i = 0; i < count; i++) photos.add(PostImages.storedUri(context, mediaId, i));
        return photos;
    }

    private static int indexOfPost(JSONArray entries, String id) {
        for (int i = 0; i < entries.length(); i++) {
            JSONObject post = entries.optJSONObject(i);
            if (post != null && post.optString("id").equals(id)) return i;
        }
        return -1;
    }

    public Post ownPost(String id) {
        JSONArray entries = list("posts");
        JSONObject entry = entries.optJSONObject(indexOfPost(entries, id));
        return entry == null ? null : readPost(entry);
    }

    public boolean hasSaved(String id, String operationId) {
        JSONArray entries = list("posts");
        JSONObject entry = entries.optJSONObject(indexOfPost(entries, id));
        return entry != null && (id.equals(operationId) || entry.optString("revision", id).equals(operationId));
    }

    public static final class StalePostException extends IOException {}

    public void editPost(String id, String expectedRevision, String operationId, String text,
                         Route route, List<Uri> selection) throws IOException {
        if (expectedRevision == null) throw new StalePostException();
        savePost(id, expectedRevision, operationId, text, route, selection);
    }

    public void publish(String id, String text, Route route, List<Uri> selection) throws IOException {
        savePost(id, null, id, text, route, selection);
    }

    private void savePost(String id, String expectedRevision, String operationId, String text,
                          Route route, List<Uri> selection) throws IOException {
        int photoCount = selection.size() + (route == null ? 0 : 1);
        if (photoCount > Post.MAX_PHOTOS || (text.trim().isEmpty() && photoCount == 0)) {
            throw new IllegalArgumentException("Invalid post content");
        }
        synchronized (POST_WRITES) {
            JSONArray entries = list("posts");
            int index = indexOfPost(entries, id);
            JSONObject post = entries.optJSONObject(index);
            if (post != null && (expectedRevision == null || operationId.equals(post.optString("revision", id)))) return;
            if (expectedRevision != null && (post == null || !expectedRevision.equals(post.optString("revision", id)))) {
                throw new StalePostException();
            }
            List<Uri> previous = post == null ? Collections.emptyList() : filePhotos(post);
            String oldMedia = previous.isEmpty() ? null : post.optString("mediaId", id);
            boolean replacePhotos = !selection.equals(previous);
            String mediaId = oldMedia;
            if (replacePhotos) mediaId = selection.isEmpty() ? null : operationId;
            boolean writePhotos = replacePhotos && !selection.isEmpty();
            try {
                if (writePhotos) {
                    // Only remove leftovers from a previous attempt with the same draft.
                    PostImages.discard(context, operationId);
                    PostImages.save(context, operationId, selection, previous);
                }
                if (post == null) {
                    post = new JSONObject().put("id", id).put("time", System.currentTimeMillis());
                    entries.put(post);
                }
                post.put("text", text).put("route", route == null ? null : route.id)
                        .put("revision", operationId).put("photoCount", selection.size()).put("mediaId", mediaId);
                storePosts(entries);
            } catch (IOException failure) {
                if (writePhotos) PostImages.discard(context, operationId);
                throw failure;
            } catch (JSONException impossible) {
                throw new IllegalStateException(impossible);
            }
            if (replacePhotos && oldMedia != null) PostImages.discard(context, oldMedia);
        }
    }

    public void deletePost(Post post) throws IOException {
        synchronized (POST_WRITES) {
            JSONArray entries = list("posts");
            int index = indexOfPost(entries, post.id);
            JSONObject current = entries.optJSONObject(index);
            if (post.author != Post.Author.SELF || current == null
                    || !post.revision.equals(current.optString("revision", post.id))) throw new StalePostException();
            entries.remove(index);
            synchronized (prefs) {
                storePosts(entries);
                prefs.edit().remove("likes." + post.id).remove("comments." + post.id).apply();
            }
            if (current.optInt("photoCount") > 0) PostImages.discard(context, current.optString("mediaId", post.id));
        }
    }

    private void storePosts(JSONArray entries) throws IOException {
        String previous = prefs.getString("posts", "[]");
        if (!prefs.edit().putString("posts", entries.toString()).commit()) {
            prefs.edit().putString("posts", previous).apply();
            throw new IOException("Cannot save posts");
        }
    }

    public List<Post.Comment> comments(Post post) {
        List<Post.Comment> result = new ArrayList<>();
        if ("ridge".equals(post.id)) {
            result.add(new Post.Comment("ridge-reply", Post.Author.DEER, context.getString(R.string.reply_ridge)));
        } else if ("summit".equals(post.id)) {
            result.add(new Post.Comment("summit-reply", Post.Author.WALKER, context.getString(R.string.reply_summit)));
        } else if ("lake".equals(post.id)) {
            result.add(new Post.Comment("lake-reply", Post.Author.DEER, context.getString(R.string.reply_lake)));
        }
        JSONArray entries = ownCommentEntries("comments." + post.id);
        for (int i = 0; i < entries.length(); i++) {
            JSONObject entry = entries.optJSONObject(i);
            if (entry != null) {
                result.add(new Post.Comment(entry.optString("id"), Post.Author.SELF, entry.optString("text")));
            }
        }
        return result;
    }

    private JSONArray ownCommentEntries(String key) {
        synchronized (prefs) {
            JSONArray stored = list(key);
            JSONArray entries = new JSONArray();
            boolean upgraded = false;
            for (int i = 0; i < stored.length(); i++) {
                Object value = stored.opt(i);
                // Older versions stored only the text, including separate copies of identical replies.
                if (value instanceof String) {
                    value = entry((String) value);
                    upgraded = true;
                }
                entries.put(value);
            }
            if (upgraded) prefs.edit().putString(key, entries.toString()).apply();
            return entries;
        }
    }

    public void addComment(Post post, String text) {
        synchronized (prefs) {
            if (postExists(post)) append("comments." + post.id, entry(text));
        }
    }

    public void deleteComment(Post post, Post.Comment comment) {
        if (comment.author != Post.Author.SELF) return;
        String key = "comments." + post.id;
        synchronized (prefs) {
            JSONArray entries = list(key);
            for (int i = 0; i < entries.length(); i++) {
                JSONObject entry = entries.optJSONObject(i);
                if (entry != null && comment.id.equals(entry.optString("id"))) {
                    entries.remove(i);
                    prefs.edit().putString(key, entries.toString()).apply();
                    return;
                }
            }
        }
    }

    public List<GearItem> gear() {
        List<GearItem> result = new ArrayList<>();
        for (GearItem.Group group : GearItem.Group.values()) {
            String[] names = context.getResources().getStringArray(group.names);
            for (int i = 0; i < names.length; i++) {
                String id = group.name() + "." + i;
                result.add(new GearItem(id, names[i], group, prefs.getBoolean("ready." + id, i < group.initialReady)));
            }
        }
        JSONArray entries = list("extra_gear");
        for (int i = 0; i < entries.length(); i++) {
            JSONObject entry = entries.optJSONObject(i);
            if (entry == null) continue;
            for (GearItem.Group group : GearItem.Group.values()) {
                if (group.name().equals(entry.optString("group"))) {
                    String id = entry.optString("id");
                    result.add(new GearItem(id, entry.optString("text"), group, prefs.getBoolean("ready." + id, false)));
                    break;
                }
            }
        }
        return result;
    }

    public boolean addGear(GearItem.Group group, String name) {
        for (GearItem item : gear()) if (item.group == group && item.name.equalsIgnoreCase(name)) return false;
        JSONObject entry = entry(name);
        try {
            entry.put("group", group.name());
        } catch (JSONException impossible) {
            throw new IllegalStateException(impossible);
        }
        append("extra_gear", entry);
        return true;
    }

    public void setReady(GearItem item, boolean ready) {
        prefs.edit().putBoolean("ready." + item.id, ready).apply();
    }

    public String name() {
        return prefs.getString("name", context.getString(R.string.default_name));
    }

    public String bio() {
        return prefs.getString("bio", context.getString(R.string.default_bio));
    }

    public String personalPhone() {
        return prefs.getString("personal_phone", "");
    }

    public void updateProfile(String name, String bio, String personalPhone) {
        prefs.edit()
                .putString("name", name)
                .putString("bio", bio)
                .putString("personal_phone", personalPhone)
                .apply();
    }

    public String contact() {
        return prefs.getString("contact", "");
    }

    public static String dialableContact(String input) {
        String number = input.trim().replaceAll("[ ()-]", "");
        if (number.matches("1[3-9][0-9]{9}|0(10|2[0-9]|[3-9][0-9]{2})[0-9]{7,8}")) {
            return number;
        }
        if (number.startsWith("00")) number = "+" + number.substring(2);
        if (!number.matches("\\+[1-9][0-9]{6,14}")) return "";
        String international = PhoneNumberUtils.formatNumberToE164(number, "CN");
        return international == null ? "" : international;
    }

    public boolean setContact(String input) {
        String number = dialableContact(input);
        if (number.isEmpty() && !input.trim().isEmpty()) return false;
        prefs.edit().putString("contact", number).apply();
        return true;
    }

    private JSONArray list(String key) {
        try {
            return new JSONArray(prefs.getString(key, "[]"));
        } catch (JSONException malformed) {
            return new JSONArray();
        }
    }

    private void append(String key, Object value) {
        JSONArray items = list(key);
        items.put(value);
        prefs.edit().putString(key, items.toString()).apply();
    }

    private JSONObject entry(String text) {
        JSONObject entry = new JSONObject();
        try {
            entry.put("id", UUID.randomUUID().toString());
            entry.put("text", text);
            return entry;
        } catch (JSONException impossible) {
            throw new IllegalStateException(impossible);
        }
    }
}
