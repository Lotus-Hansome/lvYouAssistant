package com.example.lvyouassistant.ui;

import android.content.ContentResolver;
import android.content.Context;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.widget.ImageView;
import android.widget.Toast;

import com.example.lvyouassistant.R;
import com.example.lvyouassistant.data.Post;
import com.example.lvyouassistant.data.PostImages;

import java.io.IOException;
import java.lang.ref.WeakReference;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

final class PostPhotoLoader {
    private static final Executor READERS = Executors.newFixedThreadPool(2);
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final LruCache<String, Bitmap> THUMBNAILS = new LruCache<String, Bitmap>(6 * 1024 * 1024) {
        @Override protected int sizeOf(String key, Bitmap value) { return value.getAllocationByteCount(); }
    };

    private PostPhotoLoader() {}

    static void show(ImageView view, Post.Photo photo, int edge) {
        if (photo.uri == null) {
            view.setTag(null);
            view.setImageResource(photo.drawable);
            return;
        }
        Uri uri = photo.uri;
        String key = edge + ":" + uri;
        view.setTag(key);
        Bitmap cached = THUMBNAILS.get(key);
        if (cached != null) {
            view.setImageBitmap(cached);
            return;
        }
        view.setImageResource(R.drawable.ic_photo);
        Context context = view.getContext().getApplicationContext();
        WeakReference<ImageView> target = new WeakReference<>(view);
        READERS.execute(() -> {
            Bitmap image;
            try {
                image = PostImages.decode(context, uri, edge);
                if (edge < PostImages.FULL_EDGE && ContentResolver.SCHEME_FILE.equals(uri.getScheme())) {
                    THUMBNAILS.put(key, image);
                }
            } catch (IOException | RuntimeException unreadable) {
                MAIN.post(() -> {
                    ImageView current = target.get();
                    if (current != null && key.equals(current.getTag())) {
                        current.setContentDescription(context.getString(R.string.photo_unavailable));
                        if (edge == PostImages.FULL_EDGE && current.isShown()) {
                            Toast.makeText(context, R.string.photo_unavailable, Toast.LENGTH_SHORT).show();
                        }
                    }
                });
                return;
            }
            MAIN.post(() -> {
                ImageView current = target.get();
                if (current != null && key.equals(current.getTag())) current.setImageBitmap(image);
            });
        });
    }
}
