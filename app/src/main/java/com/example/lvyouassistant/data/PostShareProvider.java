package com.example.lvyouassistant.data;

import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.webkit.MimeTypeMap;

import androidx.core.content.FileProvider;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.concurrent.TimeUnit;

public final class PostShareProvider extends FileProvider {
    public static Intent createIntent(Context context, Post post, String author) throws IOException {
        Intent share = new Intent(Intent.ACTION_SEND);
        if (!post.text.isEmpty()) share.putExtra(Intent.EXTRA_TEXT, author + "\n" + post.text);
        if (post.photos.isEmpty()) return share.setType("text/plain");

        File directory = new File(context.getCacheDir(), "shared_photos");
        if (!directory.mkdirs() && !directory.isDirectory()) throw new IOException("Cannot create share cache");
        long expiry = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(1);
        File[] cached = directory.listFiles();
        if (cached != null) {
            for (File file : cached) if (file.lastModified() < expiry) file.delete();
        }

        ArrayList<Uri> streams = new ArrayList<>();
        String type = null;
        for (Post.Photo photo : post.photos) {
            Uri uri = copyForShare(context, directory, photo);
            streams.add(uri);
            String imageType = context.getContentResolver().getType(uri);
            if (type == null) type = imageType;
            else if (!type.equals(imageType)) type = "image/*";
        }
        share.setType(type);
        if (streams.size() == 1) share.putExtra(Intent.EXTRA_STREAM, streams.get(0));
        else share.setAction(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, streams);

        ClipData clip = new ClipData(null, new String[]{type}, new ClipData.Item(streams.get(0)));
        for (int i = 1; i < streams.size(); i++) clip.addItem(new ClipData.Item(streams.get(i)));
        share.setClipData(clip);
        return share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
    }

    private static Uri copyForShare(Context context, File directory, Post.Photo photo) throws IOException {
        // Published album files from earlier versions have no extension. Read the actual image format.
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream input = openPhoto(context, photo)) {
            BitmapFactory.decodeStream(input, null, bounds);
        }
        String extension = MimeTypeMap.getSingleton().getExtensionFromMimeType(bounds.outMimeType);
        if (extension == null) throw new IOException("Unreadable photo");
        File copy = File.createTempFile("photo-", "." + extension, directory);
        try (InputStream input = openPhoto(context, photo); FileOutputStream output = new FileOutputStream(copy)) {
            byte[] buffer = new byte[8192];
            int count;
            while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
        } catch (IOException | RuntimeException failure) {
            copy.delete();
            throw failure;
        }
        return FileProvider.getUriForFile(context, context.getPackageName() + ".postphotos", copy);
    }

    private static InputStream openPhoto(Context context, Post.Photo photo) throws IOException {
        if (photo.uri == null) return context.getResources().openRawResource(photo.drawable);
        InputStream input = context.getContentResolver().openInputStream(photo.uri);
        if (input == null) throw new IOException("Cannot open photo");
        return input;
    }
}
