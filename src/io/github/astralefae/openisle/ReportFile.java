package io.github.astralefae.openisle;
import android.content.*;
import android.database.*;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.*;

/** Отдаёт единственный файл, готовый отчёт, и только приложению, которое человек сам выбрал в «Поделиться». */
public class ReportFile extends ContentProvider {
    static final String NAME = "open-isle-report.txt";
    static File file(Context c) { return new File(c.getCacheDir(), NAME); }
    static Uri uri(Context c) { return Uri.parse("content://" + c.getPackageName() + ".report/" + NAME); }
    @Override public boolean onCreate() { return true; }
    @Override public String getType(Uri u) { return "text/plain"; }
    @Override public ParcelFileDescriptor openFile(Uri u, String mode) throws FileNotFoundException {
        if (!"r".equals(mode)) throw new FileNotFoundException("только чтение");
        return ParcelFileDescriptor.open(file(getContext()), ParcelFileDescriptor.MODE_READ_ONLY);
    }
    @Override public Cursor query(Uri u, String[] p, String s, String[] a, String o) {
        String[] cols = p == null ? new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE} : p; Object[] r = new Object[cols.length];
        for (int i = 0; i < cols.length; i++) r[i] = OpenableColumns.DISPLAY_NAME.equals(cols[i]) ? NAME : OpenableColumns.SIZE.equals(cols[i]) ? (Object) file(getContext()).length() : null;
        MatrixCursor c = new MatrixCursor(cols, 1); c.addRow(r); return c;
    }
    @Override public Uri insert(Uri u, ContentValues v) { throw new UnsupportedOperationException(); }
    @Override public int delete(Uri u, String s, String[] a) { throw new UnsupportedOperationException(); }
    @Override public int update(Uri u, ContentValues v, String s, String[] a) { throw new UnsupportedOperationException(); }
}
