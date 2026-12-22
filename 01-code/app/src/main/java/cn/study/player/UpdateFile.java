package cn.study.player;

import android.content.*;
import android.content.pm.*;
import android.database.*;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.*;
import java.util.Arrays;

/** Exposes only a read-only, validated APK under a temporary URI grant. */
public final class UpdateFile extends ContentProvider {
    static final Uri URI=Uri.parse("content://cn.study.player.update/update.apk");
    static File file(Context c){return new File(c.getCacheDir(),"update.apk");}
    static boolean valid(Context c,File file,int code,String version){
        PackageManager pm=c.getPackageManager();
        try{
            PackageInfo current=pm.getPackageInfo(c.getPackageName(),PackageManager.GET_SIGNATURES);
            PackageInfo next=pm.getPackageArchiveInfo(file.getAbsolutePath(),PackageManager.GET_SIGNATURES);
            return next!=null && next.packageName.equals(current.packageName)
                    && next.versionCode==code && version.equals(next.versionName)
                    && current.signatures!=null && current.signatures.length>0
                    && Arrays.equals(current.signatures,next.signatures);
        }catch(PackageManager.NameNotFoundException|RuntimeException ex){return false;}
    }
    public boolean onCreate(){return true;}
    public String getType(Uri uri){return URI.equals(uri)?"application/vnd.android.package-archive":null;}
    public ParcelFileDescriptor openFile(Uri uri,String mode)throws FileNotFoundException{
        if(!URI.equals(uri) || !"r".equals(mode))throw new FileNotFoundException();
        return ParcelFileDescriptor.open(file(getContext()),ParcelFileDescriptor.MODE_READ_ONLY);
    }
    public Cursor query(Uri uri,String[] projection,String selection,String[] args,String order){
        if(!URI.equals(uri))return null;
        String[] cols=projection==null?new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE}:projection;
        MatrixCursor result=new MatrixCursor(cols);
        MatrixCursor.RowBuilder row=result.newRow();
        for(String col:cols){
            if(OpenableColumns.DISPLAY_NAME.equals(col))
                row.add(getContext().getSharedPreferences("options",0).getString("downloadName","update.apk"));
            else if(OpenableColumns.SIZE.equals(col))row.add(file(getContext()).length());
            else row.add(null);
        }
        return result;
    }
    public Uri insert(Uri uri,ContentValues v){throw new UnsupportedOperationException();}
    public int delete(Uri uri,String s,String[] a){throw new UnsupportedOperationException();}
    public int update(Uri uri,ContentValues v,String s,String[] a){throw new UnsupportedOperationException();}
}
