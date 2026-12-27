package com.example.imagegallery;

import android.content.ContentResolver;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.BitmapFactory;
import android.net.Uri;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public final class UserPhotoRepository {

    private static final String PREFS_NAME = "user_photos_prefs";
    private static final String KEY_ADDED_PHOTOS = "added_photos_json";
    private static final String KEY_FILE_NAME = "fileName";
    private static final String KEY_HASH = "sha256";
    private static final String PHOTOS_DIR_NAME = "user_photos";
    private static final int BUFFER_SIZE = 8192;

    private final Context appContext;
    private final SharedPreferences prefs;
    private final File photosDir;

    public static final class ImportResult {
        public final int addedCount;
        public final int duplicateCount;
        public final int failedCount;

        ImportResult(int addedCount, int duplicateCount, int failedCount) {
            this.addedCount = addedCount;
            this.duplicateCount = duplicateCount;
            this.failedCount = failedCount;
        }
    }

    private static final class StoredPhotoEntry {
        final String fileName;
        final String sha256;

        StoredPhotoEntry(String fileName, String sha256) {
            this.fileName = fileName;
            this.sha256 = sha256;
        }
    }

    public UserPhotoRepository(Context context) {
        this.appContext = context.getApplicationContext();
        this.prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        this.photosDir = new File(appContext.getFilesDir(), PHOTOS_DIR_NAME);
    }

    public synchronized List<GalleryItem> loadUserPhotos() {
        List<StoredPhotoEntry> entries = readEntries();
        List<StoredPhotoEntry> validEntries = new ArrayList<>();
        List<GalleryItem> items = new ArrayList<>();
        boolean modified = false;

        for (StoredPhotoEntry entry : entries) {
            File file = new File(photosDir, entry.fileName);
            if (file.exists() && file.isFile() && file.length() > 0) {
                validEntries.add(entry);
                items.add(GalleryItem.fromFile(file.getAbsolutePath()));
            } else {
                modified = true;
            }
        }

        if (modified) {
            writeEntries(validEntries);
        }

        return items;
    }

    public synchronized ImportResult importPhotos(List<Uri> uris) {
        if (uris == null || uris.isEmpty()) {
            return new ImportResult(0, 0, 0);
        }

        if (!photosDir.exists() && !photosDir.mkdirs()) {
            return new ImportResult(0, 0, uris.size());
        }

        List<StoredPhotoEntry> existing = readEntries();
        Set<String> knownHashes = new HashSet<>();
        for (StoredPhotoEntry entry : existing) {
            if (!entry.sha256.isEmpty()) {
                knownHashes.add(entry.sha256);
            }
        }

        List<StoredPhotoEntry> newlyAdded = new ArrayList<>();
        int duplicateCount = 0;
        int failedCount = 0;
        ContentResolver resolver = appContext.getContentResolver();

        for (Uri uri : uris) {
            if (uri == null) {
                failedCount++;
                continue;
            }

            File tempFile = new File(photosDir, "tmp_" + UUID.randomUUID() + ".img");
            try {
                String hash = copyAndHashUri(resolver, uri, tempFile);
                if (hash == null || !isValidImageFile(tempFile)) {
                    deleteQuietly(tempFile);
                    failedCount++;
                    continue;
                }

                if (knownHashes.contains(hash)) {
                    deleteQuietly(tempFile);
                    duplicateCount++;
                    continue;
                }

                String finalName = "photo_" + UUID.randomUUID() + ".img";
                File finalFile = new File(photosDir, finalName);
                if (!tempFile.renameTo(finalFile)) {
                    deleteQuietly(tempFile);
                    failedCount++;
                    continue;
                }

                knownHashes.add(hash);
                newlyAdded.add(new StoredPhotoEntry(finalName, hash));
            } catch (IOException | SecurityException e) {
                deleteQuietly(tempFile);
                failedCount++;
            }
        }

        if (!newlyAdded.isEmpty()) {
            List<StoredPhotoEntry> updated = new ArrayList<>(newlyAdded.size() + existing.size());
            updated.addAll(newlyAdded);
            updated.addAll(existing);
            writeEntries(updated);
        }

        return new ImportResult(newlyAdded.size(), duplicateCount, failedCount);
    }

    public synchronized boolean deleteUserPhoto(String filePath) {
        if (filePath == null || filePath.isEmpty()) {
            return false;
        }

        File targetFile = new File(filePath);
        String targetName = targetFile.getName();

        List<StoredPhotoEntry> existing = readEntries();
        List<StoredPhotoEntry> remaining = new ArrayList<>(existing.size());
        boolean found = false;

        for (StoredPhotoEntry entry : existing) {
            if (entry.fileName.equals(targetName)) {
                found = true;
            } else {
                remaining.add(entry);
            }
        }

        if (found) {
            writeEntries(remaining);
        }

        boolean deletedFile = deleteFileIfInsidePhotosDir(targetFile);
        return found || deletedFile;
    }

    private boolean deleteFileIfInsidePhotosDir(File file) {
        try {
            String dirCanonical = photosDir.getCanonicalPath();
            String fileCanonical = file.getCanonicalPath();
            if (fileCanonical.startsWith(dirCanonical + File.separator) && file.exists()) {
                return file.delete();
            }
        } catch (IOException ignored) {
            // Ignore canonical path failure
        }
        return false;
    }

    private String copyAndHashUri(ContentResolver resolver, Uri uri, File destination)
            throws IOException {
        MessageDigest digest;
        try {
            digest = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            digest = null;
        }

        try (InputStream in = resolver.openInputStream(uri)) {
            if (in == null) {
                return null;
            }
            try (FileOutputStream out = new FileOutputStream(destination)) {
                byte[] buffer = new byte[BUFFER_SIZE];
                int read;
                long totalBytes = 0;
                while ((read = in.read(buffer)) != -1) {
                    out.write(buffer, 0, read);
                    if (digest != null) {
                        digest.update(buffer, 0, read);
                    }
                    totalBytes += read;
                }
                if (totalBytes == 0) {
                    return null;
                }
            }
        }

        if (digest == null) {
            return String.valueOf(destination.length());
        }

        byte[] hashBytes = digest.digest();
        StringBuilder sb = new StringBuilder(hashBytes.length * 2);
        for (byte b : hashBytes) {
            sb.append(Character.forDigit((b >> 4) & 0xF, 16));
            sb.append(Character.forDigit(b & 0xF, 16));
        }
        return sb.toString();
    }

    private boolean isValidImageFile(File file) {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(file.getAbsolutePath(), options);
        return options.outWidth > 0 && options.outHeight > 0;
    }

    private List<StoredPhotoEntry> readEntries() {
        List<StoredPhotoEntry> entries = new ArrayList<>();
        String raw = prefs.getString(KEY_ADDED_PHOTOS, null);
        if (raw == null || raw.isEmpty()) {
            return entries;
        }
        try {
            JSONArray array = new JSONArray(raw);
            for (int i = 0; i < array.length(); i++) {
                JSONObject obj = array.optJSONObject(i);
                if (obj == null) continue;
                String fileName = obj.optString(KEY_FILE_NAME, "");
                String hash = obj.optString(KEY_HASH, "");
                if (!fileName.isEmpty()) {
                    entries.add(new StoredPhotoEntry(fileName, hash));
                }
            }
        } catch (JSONException ignored) {
            // Return empty list if preferences data is malformed
        }
        return entries;
    }

    private void writeEntries(List<StoredPhotoEntry> entries) {
        JSONArray array = new JSONArray();
        for (StoredPhotoEntry entry : entries) {
            JSONObject obj = new JSONObject();
            try {
                obj.put(KEY_FILE_NAME, entry.fileName);
                obj.put(KEY_HASH, entry.sha256);
                array.put(obj);
            } catch (JSONException ignored) {
                // Skip invalid entry
            }
        }
        prefs.edit().putString(KEY_ADDED_PHOTOS, array.toString()).apply();
    }

    private static void deleteQuietly(File file) {
        if (file != null && file.exists()) {
            //noinspection ResultOfMethodCallIgnored
            file.delete();
        }
    }
}
