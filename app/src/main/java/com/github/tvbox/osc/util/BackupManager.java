package com.github.tvbox.osc.util;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;

import com.github.tvbox.osc.R;
import com.github.tvbox.osc.base.App;
import com.github.tvbox.osc.data.AppDataManager;

import com.orhanobut.hawk.Hawk;

import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * 聚映：本地配置备份 / 恢复
 *
 * 备份内容：昵称（存在 Hawk2 里）、头像图片、收藏与历史（Room 数据库）、订阅源地址、全部设置项。
 * 存储位置：应用私有目录 files/jy_backup/jy_config.zip，只保留最新 1 份（再次保存直接覆盖）；
 * 另有「保存配置到文件」，通过系统文件选择器把同一份配置导出到用户指定的位置。
 */
public class BackupManager {

    private static final String TAG_DIR = "jy_backup";
    private static final String FILE_ONE = "jy_config.zip";

    public static File dir(Context ctx) {
        File d = new File(ctx.getFilesDir(), TAG_DIR);
        if (!d.exists()) d.mkdirs();
        return d;
    }

    public static List<File> list(Context ctx) {
        List<File> out = new ArrayList<>();
        File d = dir(ctx);
        File[] fs = d.listFiles();
        if (fs == null) return out;
        for (File f : fs) {
            if (f.isFile() && f.getName().endsWith(".zip") && f.length() > 0) out.add(f);
        }
        Collections.sort(out, new Comparator<File>() {
            @Override
            public int compare(File a, File b) {
                return Long.compare(b.lastModified(), a.lastModified());
            }
        });
        return out;
    }

    /** 本机唯一那份配置（可能不存在） */
    public static File one(Context ctx) {
        File f = new File(dir(ctx), FILE_ONE);
        return (f.exists() && f.length() > 0) ? f : null;
    }

    /** 导出到文件时的建议文件名 */
    public static String suggestName() {
        return "聚映配置-" + stamp(System.currentTimeMillis(), "yyyy-MM-dd-HHmm") + ".zip";
    }

    public static long newestTime(Context ctx) {
        List<File> ls = list(ctx);
        return ls.isEmpty() ? 0L : ls.get(0).lastModified();
    }

    public static String stamp(long time, String pattern) {
        return new SimpleDateFormat(pattern, Locale.CHINA).format(new Date(time));
    }

    /** 备份当前全部配置，固定覆盖同一份文件（只保留最新） */
    public static File backupNow(Context ctx) {
        File tmp = new File(ctx.getCacheDir(), "jy_bk_tmp");
        try {
            deleteRecursive(tmp);
            tmp.mkdirs();
            File dbFile = new File(tmp, "db");
            boolean dbOk = false;
            try {
                dbOk = AppDataManager.backup(dbFile);
            } catch (Throwable ignored) {
            }
            // 头像
            File avatar = AvatarUtil.avatarFile(ctx);
            if (avatar.exists() && avatar.length() > 0) {
                FileUtils.copyFile(avatar, new File(tmp, "jy_avatar.jpg"));
            }
            // 全部设置 + 订阅源（Hawk2）+ 加密 key
            JSONObject hawk = new JSONObject();
            SharedPreferences sp = App.getInstance().getSharedPreferences("Hawk2", Context.MODE_PRIVATE);
            for (String key : sp.getAll().keySet()) {
                hawk.put(key, sp.getString(key, ""));
            }
            SharedPreferences keySp = App.getInstance().getSharedPreferences("crypto.KEY_256", Context.MODE_PRIVATE);
            for (String key : keySp.getAll().keySet()) {
                hawk.put(key, keySp.getString(key, ""));
            }
            File hawkFile = new File(tmp, "hawk.json");
            FileUtils.writeSimple(hawk.toString().getBytes("UTF-8"), hawkFile);

            // 摘要
            JSONObject meta = new JSONObject();
            meta.put("time", System.currentTimeMillis());
            meta.put("auto", false);
            meta.put("nick", Hawk.get(HawkConfig.USER_NICK, "本地用户"));
            meta.put("version", versionName(ctx));
            try {
                meta.put("cfgCount", sp.getAll().size());
            } catch (Throwable ignored) {
            }
            try {
                meta.put("fav", com.github.tvbox.osc.cache.RoomDataManger.getAllVodCollect().size());
            } catch (Throwable ignored) {
            }
            try {
                meta.put("his", com.github.tvbox.osc.cache.RoomDataManger.getAllVodRecord(1000).size());
            } catch (Throwable ignored) {
            }
            try {
                meta.put("src", com.github.tvbox.osc.api.ApiConfig.get().getSourceBeanList().size());
            } catch (Throwable ignored) {
            }
            try {
                meta.put("api", Hawk.get(HawkConfig.API_URL, ""));
            } catch (Throwable ignored) {
            }
            FileUtils.writeSimple(meta.toString().getBytes("UTF-8"), new File(tmp, "meta.json"));
            if (!dbOk) {
                // 没有数据库也允许备份设置与头像
            }

            File out = new File(dir(ctx), FILE_ONE);
            File tmpZip = new File(dir(ctx), FILE_ONE + ".tmp");
            zip(tmp, tmpZip);
            deleteRecursive(tmp);
            try {
                if (out.exists()) out.delete();
                if (!tmpZip.renameTo(out)) {
                    FileUtils.copyFile(tmpZip, out);
                    tmpZip.delete();
                }
            } catch (Throwable th) {
                th.printStackTrace();
            }
            return out;
        } catch (Throwable th) {
            th.printStackTrace();
            deleteRecursive(tmp);
            return null;
        }
    }

    private static String versionName(Context ctx) {
        try {
            return ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0).versionName;
        } catch (Throwable th) {
            return "";
        }
    }

    public static JSONObject readMeta(File zip) {
        JSONObject out = new JSONObject();
        ZipInputStream zis = null;
        try {
            zis = new ZipInputStream(new FileInputStream(zip));
            ZipEntry e;
            while ((e = zis.getNextEntry()) != null) {
                if ("meta.json".equals(e.getName())) {
                    byte[] buf = readAll(zis);
                    out = new JSONObject(new String(buf, "UTF-8"));
                    break;
                }
            }
        } catch (Throwable ignored) {
        } finally {
            close(zis);
        }
        return out;
    }

    /** 恢复：直接覆盖当前数据（本机只保留这一份配置，不再额外留撤销点） */
    public static boolean restore(Context ctx, File zip) {
        File tmp = new File(ctx.getCacheDir(), "jy_rs_tmp");
        try {
            deleteRecursive(tmp);
            tmp.mkdirs();
            unzip(zip, tmp);
            File db = new File(tmp, "db");
            if (db.exists()) {
                try {
                    AppDataManager.restore(db);
                } catch (Throwable th) {
                    th.printStackTrace();
                }
            }
            File hawkFile = new File(tmp, "hawk.json");
            if (hawkFile.exists()) {
                byte[] data = FileUtils.readSimple(hawkFile);
                if (data != null) {
                    JSONObject json = new JSONObject(new String(data, "UTF-8"));
                    Iterator<String> it = json.keys();
                    SharedPreferences hawkSp = App.getInstance().getSharedPreferences("Hawk2", Context.MODE_PRIVATE);
                    SharedPreferences keySp = App.getInstance().getSharedPreferences("crypto.KEY_256", Context.MODE_PRIVATE);
                    while (it.hasNext()) {
                        String key = it.next();
                        String value = json.optString(key, "");
                        if ("cipher_key".equals(key)) keySp.edit().putString(key, value).commit();
                        else hawkSp.edit().putString(key, value).commit();
                    }
                }
            }
            File avatarTmp = new File(tmp, "jy_avatar.jpg");
            File avatarDst = AvatarUtil.avatarFile(ctx);
            if (avatarTmp.exists() && avatarTmp.length() > 0) {
                FileUtils.copyFile(avatarTmp, avatarDst);
            } else {
                AvatarUtil.clear(ctx);
            }
            deleteRecursive(tmp);
            return true;
        } catch (Throwable th) {
            th.printStackTrace();
            deleteRecursive(tmp);
            return false;
        }
    }

    public static void restart(Context ctx) {
        try {
            android.content.Intent i = ctx.getPackageManager().getLaunchIntentForPackage(ctx.getPackageName());
            if (i != null) {
                i.addFlags(android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP | android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK);
                ctx.startActivity(i);
            }
        } catch (Throwable ignored) {
        }
        try {
            AppManager.getInstance().finishAllActivity();
        } catch (Throwable ignored) {
        }
        android.os.Process.killProcess(android.os.Process.myPid());
    }

    /** 从系统文件选择器选中的 zip 复制到缓存，作为可读的临时备份 */
    public static File importFromUri(Context ctx, Uri uri) {
        File out = new File(ctx.getCacheDir(), "jy_import.zip");
        InputStream is = null;
        OutputStream os = null;
        try {
            is = ctx.getContentResolver().openInputStream(uri);
            if (is == null) return null;
            os = new FileOutputStream(out);
            byte[] buf = new byte[8192];
            int n;
            while ((n = is.read(buf)) > 0) os.write(buf, 0, n);
            os.flush();
            return out.length() > 0 ? out : null;
        } catch (Throwable th) {
            th.printStackTrace();
            return null;
        } finally {
            close(is);
            close(os);
        }
    }

    public static void exportTo(Context ctx, File zip, Uri target) throws IOException {
        InputStream is = new FileInputStream(zip);
        OutputStream os = ctx.getContentResolver().openOutputStream(target);
        if (os == null) {
            close(is);
            throw new IOException("open target failed");
        }
        byte[] buf = new byte[8192];
        int n;
        while ((n = is.read(buf)) > 0) os.write(buf, 0, n);
        os.flush();
        close(is);
        close(os);
    }

    public static void delete(File f) {
        try {
            if (f != null && f.exists()) f.delete();
        } catch (Throwable ignored) {
        }
    }

    public static String sizeText(File f) {
        long kb = Math.max(1, f.length() / 1024);
        if (kb < 1024) return kb + "KB";
        return String.format(Locale.CHINA, "%.1fMB", kb / 1024f);
    }

    private static void zip(File srcDir, File out) throws IOException {
        ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(out));
        try {
            zipDir(zos, srcDir, "");
        } finally {
            close(zos);
        }
    }

    private static void zipDir(ZipOutputStream zos, File dir, String base) throws IOException {
        File[] fs = dir.listFiles();
        if (fs == null) return;
        for (File f : fs) {
            if (f.isDirectory()) {
                zipDir(zos, f, base + f.getName() + "/");
            } else {
                ZipEntry e = new ZipEntry(base + f.getName());
                zos.putNextEntry(e);
                FileInputStream is = new FileInputStream(f);
                byte[] buf = new byte[8192];
                int n;
                while ((n = is.read(buf)) > 0) zos.write(buf, 0, n);
                close(is);
                zos.closeEntry();
            }
        }
    }

    private static void unzip(File zip, File dest) throws IOException {
        ZipInputStream zis = new ZipInputStream(new FileInputStream(zip));
        try {
            ZipEntry e;
            String root = dest.getCanonicalPath();
            while ((e = zis.getNextEntry()) != null) {
                File f = new File(dest, e.getName());
                if (!f.getCanonicalPath().startsWith(root)) continue; // zip slip 防护
                if (e.isDirectory()) {
                    f.mkdirs();
                } else {
                    File parent = f.getParentFile();
                    if (parent != null && !parent.exists()) parent.mkdirs();
                    FileOutputStream os = new FileOutputStream(f);
                    byte[] buf = new byte[8192];
                    int n;
                    while ((n = zis.read(buf)) > 0) os.write(buf, 0, n);
                    os.flush();
                    close(os);
                }
                zis.closeEntry();
            }
        } finally {
            close(zis);
        }
    }

    private static byte[] readAll(InputStream is) throws IOException {
        byte[] buf = new byte[8192];
        java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
        int n;
        while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
        return bos.toByteArray();
    }

    private static void close(java.io.Closeable c) {
        try {
            if (c != null) c.close();
        } catch (Throwable ignored) {
        }
    }

    private static void deleteRecursive(File f) {
        if (f == null || !f.exists()) return;
        if (f.isDirectory()) {
            File[] fs = f.listFiles();
            if (fs != null) for (File c : fs) deleteRecursive(c);
        }
        f.delete();
    }
}
