package cn.study.player;

import java.io.*;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;

final class Release {
    static final long DAY=86400000L;
    final String version,notes,sha,file;
    final int code,size;
    private Release(Properties p){
        version=p.getProperty("version","");
        notes=p.getProperty("notes","");
        sha=p.getProperty("sha256","");
        code=Integer.parseInt(p.getProperty("code",""));
        size=Integer.parseInt(p.getProperty("size",""));
        if(!version.matches("[0-9]{1,5}\\.[0-9]{1,5}\\.[0-9]{1,5}") ||
                !sha.matches("[a-fA-F0-9]{64}") || code<1 || size<1 || size>32*1024*1024 ||
                notes.length()>1500)throw new IllegalArgumentException("Invalid release");
        file="KouDai"+version.substring(0,version.lastIndexOf('.'))+".apk";
        if(!file.equals(p.getProperty("file",file)))throw new IllegalArgumentException("Invalid APK name");
    }
    static Release parse(String text){
        Properties p=new Properties();
        try{p.load(new StringReader(text));}catch(IOException e){throw new IllegalArgumentException(e);}
        return new Release(p);
    }
    static boolean due(long last,long now){return last<=0 || last>now || now-last>=DAY;}
    boolean newer(int installed){return code>installed;}
    boolean prompt(int installed,int skipped,long remindAt,long now){
        return newer(installed) && code!=skipped && now>=remindAt;
    }
    void copyVerified(InputStream source,OutputStream target)throws IOException{
        MessageDigest digest;
        try{digest=MessageDigest.getInstance("SHA-256");}
        catch(NoSuchAlgorithmException e){throw new IOException(e);}
        byte[] buffer=new byte[16384];
        int total=0,n;
        while((n=source.read(buffer))!=-1){
            total+=n;
            if(total>size)throw new IOException("Oversized APK");
            digest.update(buffer,0,n);target.write(buffer,0,n);
        }
        StringBuilder actual=new StringBuilder();
        for(byte b:digest.digest())actual.append(String.format(Locale.ROOT,"%02x",b&255));
        if(total!=size || !sha.equalsIgnoreCase(actual.toString()))throw new IOException("Invalid APK");
    }
}
