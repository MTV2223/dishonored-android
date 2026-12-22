package ch.plum.dishonoredrecomp;

import android.content.ContentResolver;
import android.net.Uri;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/** Backs up the save folder to a zip chosen by the user, and restores it. */
final class SaveBackup {
    private SaveBackup() { }

    static int zip(ContentResolver cr, Uri dst, File dir) throws IOException {
        OutputStream os = cr.openOutputStream(dst, "wt");
        if (os == null) throw new IOException("cannot open destination");
        int n;
        try (ZipOutputStream zo = new ZipOutputStream(new BufferedOutputStream(os))) {
            n = add(zo, dir, "");
        }
        if (n == 0) throw new IOException("no saves found");
        return n;
    }

    private static int add(ZipOutputStream zo, File dir, String prefix) throws IOException {
        File[] kids = dir.listFiles();
        if (kids == null) return 0;
        int n = 0;
        byte[] buf = new byte[16384];
        for (File k : kids) {
            if (k.isDirectory()) { n += add(zo, k, prefix + k.getName() + "/"); continue; }
            if (k.getName().startsWith(".")) continue;
            zo.putNextEntry(new ZipEntry(prefix + k.getName()));
            try (InputStream in = new FileInputStream(k)) {
                int r;
                while ((r = in.read(buf)) > 0) zo.write(buf, 0, r);
            }
            zo.closeEntry();
            n++;
        }
        return n;
    }

    static int unzip(ContentResolver cr, Uri src, File dir) throws IOException {
        InputStream is = cr.openInputStream(src);
        if (is == null) throw new IOException("cannot open archive");
        dir.mkdirs();
        String root = dir.getCanonicalPath() + File.separator;
        int n = 0;
        byte[] buf = new byte[16384];
        try (ZipInputStream zi = new ZipInputStream(new BufferedInputStream(is))) {
            ZipEntry e;
            while ((e = zi.getNextEntry()) != null) {
                File out = new File(dir, e.getName());
                if (!out.getCanonicalPath().startsWith(root)) continue;   // ignore path traversal
                if (e.isDirectory()) { out.mkdirs(); continue; }
                File parent = out.getParentFile();
                if (parent != null) parent.mkdirs();
                try (OutputStream os = new FileOutputStream(out)) {
                    int r;
                    while ((r = zi.read(buf)) > 0) os.write(buf, 0, r);
                }
                n++;
            }
        }
        if (n == 0) throw new IOException("no files in archive");
        return n;
    }
}
