package com.example.lvyouassistant.data;

import android.net.Uri;

import com.example.lvyouassistant.R;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class Post {
    public static final int MAX_PHOTOS = 3;

    public static final class Photo {
        public final int drawable;
        public final Uri uri;

        public Photo(int drawable) {
            this.drawable = drawable;
            this.uri = null;
        }

        public Photo(Uri uri) {
            this.drawable = 0;
            this.uri = uri;
        }
    }

    public enum Author {
        WALKER(R.string.walker, R.drawable.avatar_walker, R.string.walker_bio),
        DEER(R.string.deer, R.drawable.avatar_deer, R.string.deer_bio),
        SELF(R.string.default_name, R.drawable.photo_sunset, R.string.default_bio);

        public final int label, avatar, bio;

        Author(int label, int avatar, int bio) {
            this.label = label;
            this.avatar = avatar;
            this.bio = bio;
        }
    }

    public final String id, text, revision;
    public final Author author;
    public final Route route;
    public final long created;
    public final int baseLikes;
    public final List<Photo> photos;

    Post(String id, Author author, String text, long created, int baseLikes, int... drawables) {
        this(id, author, text, created, baseLikes, bundledPhotos(drawables), null, id);
    }

    private static List<Photo> bundledPhotos(int[] drawables) {
        List<Photo> photos = new ArrayList<>();
        for (int drawable : drawables) photos.add(new Photo(drawable));
        return photos;
    }

    Post(String id, Author author, String text, long created, int baseLikes,
         List<Photo> photos, Route route, String revision) {
        this.id = id;
        this.author = author;
        this.text = text;
        this.created = created;
        this.baseLikes = baseLikes;
        this.photos = Collections.unmodifiableList(new ArrayList<>(photos));
        this.route = route;
        this.revision = revision;
    }

    public static final class Comment {
        public final String id;
        public final Author author;
        public final String text;

        Comment(String id, Author author, String text) {
            this.id = id;
            this.author = author;
            this.text = text;
        }
    }
}
