package com.toolbox.dhizuku;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * 把 assets 里的安装包以 content:// 形式临时暴露给系统安装器，
 * 用于安装会话失败时的备用通道。
 */
public class ApkProvider extends ContentProvider {

    public static final String AUTHORITY = "com.toolbox.dhizuku.apk";

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        String name = uri.getLastPathSegment();
        if (name == null || name.contains("/") || name.contains("..")) {
            throw new FileNotFoundException(Text.T("非法文件名", "Illegal file name"));
        }
        File dir = new File(getContext().getCacheDir(), "apk");
        if (!dir.exists() && !dir.mkdirs()) {
            throw new FileNotFoundException(Text.T("无法创建缓存目录", "Cannot create the cache folder"));
        }
        File target = new File(dir, name);
        try {
            if (!target.exists() || target.length() == 0) {
                // 先写 .tmp 再改名：中途被杀也不会留下半截包，下次还能重来
                File tmp = new File(dir, name + ".tmp");
                tmp.delete();
                InputStream in = null;
                OutputStream os = null;
                try {
                    in = getContext().getAssets().open(name);
                    os = new FileOutputStream(tmp);
                    byte[] buf = new byte[65536];
                    int n;
                    while ((n = in.read(buf)) > 0) {
                        os.write(buf, 0, n);
                    }
                    os.flush();
                } finally {
                    try { if (os != null) os.close(); } catch (Throwable ignored) { }
                    try { if (in != null) in.close(); } catch (Throwable ignored) { }
                }
                if (tmp.length() == 0 || !tmp.renameTo(target)) {
                    tmp.delete();
                    throw new FileNotFoundException(Text.T("无法准备 ", "Cannot prepare ") + name);
                }
            }
            return ParcelFileDescriptor.open(target, ParcelFileDescriptor.MODE_READ_ONLY);
        } catch (Throwable t) {
            throw new FileNotFoundException(Text.T("无法提供 ", "Cannot serve ") + name + Text.T("：", ": ") + t);
        }
    }

    @Override
    public String getType(Uri uri) {
        return "application/vnd.android.package-archive";
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection,
                        String[] selectionArgs, String sortOrder) {
        return null;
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