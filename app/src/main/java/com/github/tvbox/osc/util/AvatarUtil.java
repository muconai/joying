package com.github.tvbox.osc.util;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Rect;
import android.net.Uri;
import android.widget.ImageView;

import com.github.tvbox.osc.R;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

/**
 * 聚映：本地自定义头像（存 files/jy_avatar.jpg，无需登录）
 */
public class AvatarUtil {

    public static File avatarFile(Context ctx) {
        return new File(ctx.getFilesDir(), "jy_avatar.jpg");
    }

    public static boolean hasAvatar(Context ctx) {
        File f = avatarFile(ctx);
        return f.exists() && f.length() > 0;
    }

    /** 把选中的图片压缩保存为方形头像，返回是否成功 */
    public static boolean save(Context ctx, Uri uri) {
        try {
            InputStream is = ctx.getContentResolver().openInputStream(uri);
            if (is == null) return false;
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inJustDecodeBounds = true;
            BitmapFactory.decodeStream(is, null, opts);
            is.close();
            int sample = 1;
            int min = Math.min(opts.outWidth, opts.outHeight);
            while (min / sample > 512) sample *= 2;
            opts.inJustDecodeBounds = false;
            opts.inSampleSize = sample;
            is = ctx.getContentResolver().openInputStream(uri);
            Bitmap bm = BitmapFactory.decodeStream(is, null, opts);
            if (is != null) is.close();
            if (bm == null) return false;
            // 居中裁成正方形
            int w = bm.getWidth(), h = bm.getHeight();
            int side = Math.min(w, h);
            Bitmap square = Bitmap.createBitmap(bm, (w - side) / 2, (h - side) / 2, side, side);
            if (square != bm) bm.recycle();
            File out = avatarFile(ctx);
            FileOutputStream fos = new FileOutputStream(out);
            square.compress(Bitmap.CompressFormat.JPEG, 90, fos);
            fos.flush();
            fos.close();
            square.recycle();
            return true;
        } catch (Throwable th) {
            th.printStackTrace();
            return false;
        }
    }


    /** 保存外部已裁剪好的方形头像（512×512 左右） */
    public static boolean saveBitmap(Context ctx, Bitmap bm) {
        if (bm == null) return false;
        FileOutputStream fos = null;
        try {
            File out = avatarFile(ctx);
            fos = new FileOutputStream(out);
            bm.compress(Bitmap.CompressFormat.JPEG, 92, fos);
            fos.flush();
            return out.length() > 0;
        } catch (Throwable th) {
            th.printStackTrace();
            return false;
        } finally {
            try {
                if (fos != null) fos.close();
            } catch (Throwable ignored) {
            }
        }
    }

    public static void clear(Context ctx) {
        File f = avatarFile(ctx);
        if (f.exists()) f.delete();
    }

    /** 圆形头像 Bitmap；没有自定义头像时返回 null */
    public static Bitmap loadCircle(Context ctx, int size) {
        File f = avatarFile(ctx);
        if (!f.exists()) return null;
        try {
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(f.getAbsolutePath(), opts);
            int sample = 1;
            int min = Math.min(opts.outWidth, opts.outHeight);
            while (min / sample > size * 2) sample *= 2;
            opts.inJustDecodeBounds = false;
            opts.inSampleSize = sample;
            Bitmap src = BitmapFactory.decodeFile(f.getAbsolutePath(), opts);
            if (src == null) return null;
            Bitmap out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(out);
            Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            Rect dst = new Rect(0, 0, size, size);
            canvas.drawCircle(size / 2f, size / 2f, size / 2f, paint);
            paint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_IN));
            canvas.drawBitmap(src, null, dst, paint);
            src.recycle();
            return out;
        } catch (Throwable th) {
            th.printStackTrace();
            return null;
        }
    }

    /** 绑定到 ImageView：有自定义头像则显示圆形图，否则显示默认图 */
    public static void bind(Context ctx, ImageView iv, int sizePx) {
        if (iv == null) return;
        Bitmap bm = loadCircle(ctx, sizePx);
        if (bm != null) {
            iv.setImageBitmap(bm);
            iv.setPadding(0, 0, 0, 0);
            iv.setBackground(null);
        } else {
            iv.setImageResource(R.drawable.jy_avatar_default);
            iv.setBackground(null);
        }
    }
}
