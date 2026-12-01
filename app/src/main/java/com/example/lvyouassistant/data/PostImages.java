package com.example.lvyouassistant.data;

import android.content.ContentResolver;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.ImageDecoder;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.Build;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.UUID;

public final class PostImages {
    public static final int FULL_EDGE = 1600;

    private PostImages() {}

    private static File directory(Context context, String postId) {
        String id = UUID.fromString(postId).toString();
        return new File(new File(context.getFilesDir(), "post_images"), id);
    }

    static Uri storedUri(Context context, String postId, int index) {
        return Uri.fromFile(new File(directory(context, postId), String.valueOf(index)));
    }

    static void save(Context context, String postId, List<Uri> selection, List<Uri> previous) throws IOException {
        if (selection.isEmpty()) return;
        File destination = directory(context, postId);
        File staging = new File(context.getCacheDir(), "post-" + postId);
        if (!staging.mkdirs() && !staging.isDirectory()) throw new IOException("Cannot stage photos");
        try {
            for (int i = 0; i < selection.size(); i++) {
                Uri source = selection.get(i);
                File target = new File(staging, String.valueOf(i));
                if (previous.contains(source)) {
                    // These files were already resized and encoded when the post was saved.
                    try (FileInputStream in = new FileInputStream(source.getPath());
                         FileOutputStream out = new FileOutputStream(target)) {
                        byte[] buffer = new byte[8192];
                        int read;
                        while ((read = in.read(buffer)) != -1) out.write(buffer, 0, read);
                    }
                    continue;
                }
                if (!ContentResolver.SCHEME_CONTENT.equals(source.getScheme())) throw new IOException("Invalid photo source");
                Bitmap bitmap = decode(context, source, FULL_EDGE);
                try (FileOutputStream stream = new FileOutputStream(target)) {
                    Bitmap.CompressFormat format = bitmap.hasAlpha() ? Bitmap.CompressFormat.PNG : Bitmap.CompressFormat.JPEG;
                    if (!bitmap.compress(format, 88, stream)) throw new IOException("Cannot encode photo");
                } finally {
                    bitmap.recycle();
                }
            }
            File parent = destination.getParentFile();
            if (!parent.isDirectory() && !parent.mkdirs()) throw new IOException("Cannot create photo directory");
            if (!staging.renameTo(destination)) throw new IOException("Cannot keep photos");
        } finally {
            discardDirectory(staging);
        }
    }

    static void discard(Context context, String postId) {
        discardDirectory(directory(context, postId));
        discardDirectory(new File(context.getCacheDir(), "post-" + postId));
    }

    private static void discardDirectory(File directory) {
        File[] files = directory.listFiles();
        if (files == null) return;
        for (File file : files) file.delete();
        directory.delete();
    }

    public static Bitmap decode(Context context, Uri uri, int edge) throws IOException {
        ContentResolver resolver = context.getContentResolver();
        if (Build.VERSION.SDK_INT >= 28) {
            return ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri), (decoder, info, source) -> {
                int width = info.getSize().getWidth();
                int height = info.getSize().getHeight();
                float scale = Math.min(1f, (float) edge / Math.max(width, height));
                decoder.setTargetSize(Math.max(1, Math.round(width * scale)), Math.max(1, Math.round(height * scale)));
                decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
            });
        }
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        try (InputStream stream = resolver.openInputStream(uri)) {
            BitmapFactory.decodeStream(stream, null, options);
        }
        int longest = Math.max(options.outWidth, options.outHeight);
        if (options.outWidth <= 0 || options.outHeight <= 0) throw new IOException("Unreadable photo");
        options.inSampleSize = 1;
        while (longest / options.inSampleSize >= edge * 2) options.inSampleSize *= 2;
        options.inJustDecodeBounds = false;
        Bitmap bitmap;
        try (InputStream stream = resolver.openInputStream(uri)) {
            bitmap = BitmapFactory.decodeStream(stream, null, options);
        }
        if (bitmap == null) throw new IOException("Cannot decode photo");
        Matrix transform = orientation(resolver, uri);
        float scale = Math.min(1f, (float) edge / Math.max(bitmap.getWidth(), bitmap.getHeight()));
        transform.postScale(scale, scale);
        if (transform.isIdentity()) return bitmap;
        Bitmap result = Bitmap.createBitmap(bitmap, 0, 0, bitmap.getWidth(), bitmap.getHeight(), transform, true);
        if (result != bitmap) bitmap.recycle();
        return result;
    }

    private static Matrix orientation(ContentResolver resolver, Uri uri) {
        Matrix transform = new Matrix();
        try (InputStream stream = resolver.openInputStream(uri)) {
            if (stream == null) return transform;
            int value = new ExifInterface(stream).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
            switch (value) {
                case ExifInterface.ORIENTATION_FLIP_HORIZONTAL: transform.setScale(-1, 1); break;
                case ExifInterface.ORIENTATION_ROTATE_180: transform.setRotate(180); break;
                case ExifInterface.ORIENTATION_FLIP_VERTICAL: transform.setScale(1, -1); break;
                case ExifInterface.ORIENTATION_TRANSPOSE: transform.setRotate(90); transform.postScale(-1, 1); break;
                case ExifInterface.ORIENTATION_ROTATE_90: transform.setRotate(90); break;
                case ExifInterface.ORIENTATION_TRANSVERSE: transform.setRotate(-90); transform.postScale(-1, 1); break;
                case ExifInterface.ORIENTATION_ROTATE_270: transform.setRotate(-90); break;
                default: break;
            }
        } catch (IOException ignored) {
            // Formats without EXIF are already in display orientation.
        }
        return transform;
    }
}
