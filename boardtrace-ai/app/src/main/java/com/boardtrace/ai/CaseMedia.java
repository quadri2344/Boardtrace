package com.boardtrace.ai;

import android.content.Context;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.net.Uri;
import android.provider.OpenableColumns;
import android.webkit.MimeTypeMap;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.UUID;

final class CaseMedia {
    static File directory(Context c) { return new File(c.getFilesDir(), "case-media"); }
    static Bitmap image(File file) {
        BitmapFactory.Options bounds=new BitmapFactory.Options();
        bounds.inJustDecodeBounds=true;BitmapFactory.decodeFile(file.getAbsolutePath(),bounds);
        if(bounds.outWidth<=0 || bounds.outHeight<=0)return null;
        int sample=1;while(bounds.outWidth/sample>1600 || bounds.outHeight/sample>1600)sample*=2;
        BitmapFactory.Options options=new BitmapFactory.Options();options.inSampleSize=sample;
        Bitmap bitmap=BitmapFactory.decodeFile(file.getAbsolutePath(),options);
        if(bitmap==null)return null;
        try {
            ExifInterface exif=new ExifInterface(file.getAbsolutePath());
            int orientation=exif.getAttributeInt(ExifInterface.TAG_ORIENTATION,ExifInterface.ORIENTATION_NORMAL);
            int degrees=orientation==ExifInterface.ORIENTATION_ROTATE_90?90:
                orientation==ExifInterface.ORIENTATION_ROTATE_180?180:
                orientation==ExifInterface.ORIENTATION_ROTATE_270?270:0;
            if(degrees!=0) {
                Matrix matrix=new Matrix();matrix.postRotate(degrees);
                Bitmap rotated=Bitmap.createBitmap(bitmap,0,0,bitmap.getWidth(),bitmap.getHeight(),matrix,true);
                if(rotated!=bitmap)bitmap.recycle();bitmap=rotated;
            }
        } catch(IOException ignored) {}
        return bitmap;
    }
    static File file(Context c, JSONObject m) {
        String id=m.optString("file","");
        if(!id.matches("[a-f0-9-]+\\.[a-z0-9]+")) return null;
        return new File(directory(c),id);
    }
    static JSONObject copy(Context c, Uri uri) throws IOException {
        String mime=c.getContentResolver().getType(uri);
        if(mime==null || !(mime.startsWith("image/") || mime.startsWith("video/")))
            throw new IOException("Choose an image or video.");
        String name="Attachment";
        try(Cursor cursor=c.getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)) {
            if(cursor!=null && cursor.moveToFirst() && cursor.getString(0)!=null) name=cursor.getString(0);
        } catch(Exception ignored) {}
        File dir=directory(c);
        if(!dir.exists() && !dir.mkdirs()) throw new IOException("Could not create attachment folder.");
        String ext=MimeTypeMap.getSingleton().getExtensionFromMimeType(mime);
        if(ext==null || !ext.matches("[a-z0-9]+")) ext=mime.startsWith("video/")?"mp4":"jpg";
        File target=new File(dir,UUID.randomUUID().toString()+"."+ext);
        try(InputStream in=c.getContentResolver().openInputStream(uri); FileOutputStream out=new FileOutputStream(target)) {
            if(in==null) throw new IOException("Could not open attachment.");
            byte[] buf=new byte[65536]; int n;
            while((n=in.read(buf))!=-1) {
                if(Thread.currentThread().isInterrupted()) throw new IOException("Copy cancelled.");
                out.write(buf,0,n);
            }
        } catch(Exception e) {
            target.delete();
            if(e instanceof IOException) throw (IOException)e;
            throw new IOException("Could not copy attachment.",e);
        }
        JSONObject m=new JSONObject();
        BenchStore.set(m,"file",target.getName()); BenchStore.set(m,"name",name);
        BenchStore.set(m,"mime",mime); BenchStore.set(m,"size",target.length());
        return m;
    }
    static void delete(Context c, JSONObject m) {
        File f=file(c,m); if(f!=null) f.delete();
    }
    static void deleteAll(Context c, JSONArray a) {
        for(int i=0;i<a.length();i++) { JSONObject m=a.optJSONObject(i); if(m!=null)delete(c,m); }
    }
}
