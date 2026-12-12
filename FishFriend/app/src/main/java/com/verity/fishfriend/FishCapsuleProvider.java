package com.verity.fishfriend;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;

import java.io.File;
import java.io.FileNotFoundException;

public final class FishCapsuleProvider extends ContentProvider {
    @Override public boolean onCreate() {
        return true;
    }

    private File getCapsuleFile() throws FileNotFoundException {
        if (getContext() == null) throw new FileNotFoundException("No context");
        File dir = new File(getContext().getCacheDir(), "shared");
        File file = new File(dir, "fish-friend.html");
        if (!file.isFile()) throw new FileNotFoundException("Fish capsule has not been generated");
        return file;
    }

    @Override public String getType(Uri uri) {
        return "text/html";
    }

    @Override public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        if (!"r".equals(mode)) throw new FileNotFoundException("Read-only content");
        return ParcelFileDescriptor.open(getCapsuleFile(), ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override public Cursor query(Uri uri, String[] projection, String selection,
                                  String[] selectionArgs, String sortOrder) {
        String[] columns = new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE};
        MatrixCursor cursor = new MatrixCursor(columns);
        try {
            File file = getCapsuleFile();
            cursor.addRow(new Object[]{"Fish-Friend.html", file.length()});
        } catch (FileNotFoundException ignored) {
            cursor.addRow(new Object[]{"Fish-Friend.html", 0L});
        }
        return cursor;
    }

    @Override public Uri insert(Uri uri, ContentValues values) {
        throw new UnsupportedOperationException("Read-only provider");
    }

    @Override public int delete(Uri uri, String selection, String[] selectionArgs) {
        throw new UnsupportedOperationException("Read-only provider");
    }

    @Override public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) {
        throw new UnsupportedOperationException("Read-only provider");
    }
}
