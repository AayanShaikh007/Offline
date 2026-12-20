package com.ayaanshaikh.offline;

import android.content.ContentResolver;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.provider.OpenableColumns;
import java.io.*;
import java.security.MessageDigest;
import java.util.Base64;

final class LocalAudio {
    static boolean add(ContentResolver resolver, Uri uri, OfflineStore store) throws Exception {
        if (!ContentResolver.SCHEME_CONTENT.equals(uri.getScheme())) throw new IOException("Invalid document");
        store.ensureAudioDir();
        File tmp = File.createTempFile("import-", ".tmp", store.file("."));
        try {
            var digest = MessageDigest.getInstance("SHA-256");
            try (var in = resolver.openInputStream(uri); var out = new FileOutputStream(tmp)) {
                if (in == null) throw new IOException("Unavailable");
                byte[] bytes = new byte[65536];
                int n;
                while ((n = in.read(bytes)) != -1) {
                    if (tmp.length() + n > 512L * 1024 * 1024 || tmp.getUsableSpace() < 32L * 1024 * 1024)
                        throw new IOException("Insufficient space or oversized track");
                    digest.update(bytes, 0, n);
                    out.write(bytes, 0, n);
                }
            }
            String key = "local-" + Base64.getUrlEncoder().withoutPadding().encodeToString(digest.digest());
            String filename = key + ".audio";
            if (store.hasAudio(key)) return false;
            String title, artist;
            var metadata = new MediaMetadataRetriever();
            try {
                metadata.setDataSource(tmp.getAbsolutePath());
                if (!"yes".equals(metadata.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO)))
                    throw new IOException("No audio");
                title = metadata.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE);
                artist = metadata.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST);
            } finally {
                metadata.release();
            }
            if (title == null || title.isBlank()) {
                title = "Untitled";
                try (var cursor = resolver.query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
                    if (cursor != null && cursor.moveToFirst() && !cursor.isNull(0)) title = cursor.getString(0);
                }
            }
            if (!tmp.renameTo(store.file(filename))) throw new IOException("Cannot save audio");
            store.saved(new OfflineStore.Song("", key, title, artist == null ? "On device" : artist,
                    0, key, "saved", 0, 0, true, filename), key, filename);
            return true;
        } finally {
            tmp.delete();
        }
    }
}
