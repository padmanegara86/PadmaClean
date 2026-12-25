package id.padmanegara.padmaclean;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;

import java.io.File;
import java.io.FileNotFoundException;

/**
 * Provider kecil khusus berbagi gambar QRIS donasi dari cache aplikasi.
 * exported=false + grantUriPermissions: hanya aplikasi penerima share
 * yang diberi izin baca sementara. Tanpa AndroidX FileProvider.
 */
public class QrProvider extends ContentProvider {

    static final String AUTHORITY = "id.padmanegara.padmaclean.qr";
    static final String FILE_NAME = "qris-padmanegara-studio.jpg";

    @Override
    public boolean onCreate() {
        return true;
    }

    private File qrFile(Uri uri) {
        if (getContext() == null) return null;
        if (!FILE_NAME.equals(uri.getLastPathSegment())) return null;
        return new File(getContext().getCacheDir(), FILE_NAME);
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode)
            throws FileNotFoundException {
        File f = qrFile(uri);
        if (f == null || !f.exists()) throw new FileNotFoundException(uri.toString());
        return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override
    public String getType(Uri uri) {
        return "image/jpeg";
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection,
                        String[] selectionArgs, String sortOrder) {
        File f = qrFile(uri);
        MatrixCursor c = new MatrixCursor(
                new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE});
        if (f != null && f.exists()) c.addRow(new Object[]{FILE_NAME, f.length()});
        return c;
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        throw new UnsupportedOperationException();
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        return 0;
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection,
                      String[] selectionArgs) {
        return 0;
    }
}
