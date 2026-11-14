package com.virtixstudio.nastapaint;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.util.List;

/** Donne à Android le droit de lire une page PNG de l'application pour la partager. */
public class ShareProvider extends ContentProvider {

    @Override
    public boolean onCreate() {
        return true;
    }

    private File resolve(Uri uri) throws FileNotFoundException {
        Context ctx = getContext();
        List<String> seg = uri.getPathSegments();
        if (ctx == null || seg.size() != 3) {
            throw new FileNotFoundException("Chemin invalide");
        }
        File root = new File(ctx.getFilesDir(), "projects");
        File f = new File(new File(new File(root, seg.get(0)), seg.get(1)), seg.get(2));
        try {
            String rootPath = root.getCanonicalPath() + File.separator;
            String filePath = f.getCanonicalPath();
            if (!filePath.startsWith(rootPath) || !filePath.endsWith(".png")) {
                throw new FileNotFoundException("Accès refusé");
            }
        } catch (IOException e) {
            throw new FileNotFoundException("Chemin illisible");
        }
        if (!f.isFile()) {
            throw new FileNotFoundException("Fichier absent");
        }
        return f;
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        return ParcelFileDescriptor.open(resolve(uri), ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection,
                        String[] selectionArgs, String sortOrder) {
        File f;
        try {
            f = resolve(uri);
        } catch (FileNotFoundException e) {
            return null;
        }
        String[] cols = projection != null
                ? projection
                : new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE};
        MatrixCursor c = new MatrixCursor(cols);
        Object[] row = new Object[cols.length];
        String name = uri.getPathSegments().get(1) + "_" + f.getName();
        for (int i = 0; i < cols.length; i++) {
            if (OpenableColumns.DISPLAY_NAME.equals(cols[i])) {
                row[i] = name;
            } else if (OpenableColumns.SIZE.equals(cols[i])) {
                row[i] = f.length();
            }
        }
        c.addRow(row);
        return c;
    }

    @Override
    public String getType(Uri uri) {
        return "image/png";
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        return null;
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        return 0;
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) {
        return 0;
    }
}
