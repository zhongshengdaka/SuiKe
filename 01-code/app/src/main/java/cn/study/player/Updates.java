package cn.study.player;

import android.content.*;
import android.net.Uri;
import android.provider.Settings;
import android.widget.*;
import java.io.*;
import java.net.*;
import java.util.concurrent.*;
import javax.net.ssl.HttpsURLConnection;
import static cn.study.player.Ui.*;

final class Updates {
    static final String REPO="zhongshengdaka/SuiKe";
    static final String RELEASES="https://github.com/"+REPO+"/releases/";
    static final String RAW="https://raw.githubusercontent.com/"+REPO+"/main/04-release/";
    private static final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final MainActivity owner;
    private final SharedPreferences prefs;
    private final int installed;
    private volatile int generation;
    private boolean busy,closed;
    private Sheet progress;
    private Release waiting;

    Updates(MainActivity a,SharedPreferences prefs){
        owner=a;this.prefs=prefs;
        try{installed=a.getPackageManager().getPackageInfo(a.getPackageName(),0).versionCode;}
        catch(android.content.pm.PackageManager.NameNotFoundException e){throw new IllegalStateException(e);}
        if(prefs.getInt("downloaded",0)<=installed)UpdateFile.file(a).delete();
    }
    void settings(){
        Sheet s=new Sheet(owner,"版本更新");
        s.note("口袋播放器  "+owner.version()+"  ·  终生打卡出品");
        Switch sw=new Switch(owner);sw.setText("自动检查更新");sw.setTextSize(16);
        sw.setMinHeight(dp(owner,48));sw.setTextColor(INK);sw.setChecked(prefs.getBoolean("updateAuto",false));
        sw.setOnCheckedChangeListener((v,on)->prefs.edit().putBoolean("updateAuto",on).apply());
        s.content.addView(sw,new LinearLayout.LayoutParams(-1,-2));
        s.note("开启后，打开应用时每天最多自动检查一次。仅连接 GitHub 获取版本信息，下载与安装均需你确认。");
        s.childRow("更新日志",()->{
            Sheet log=new Sheet(owner,"更新日志");
            log.note("1.5.3   设置改为独立页面，可从子菜单逐层返回。");
            log.note("1.5.3   全屏顶部新增返回箭头和标题栏，上一集、退出全屏移到底部。已看完的分集使用主题色圆底白勾。");
            log.note("1.5.2   修复暂停时切换全屏和小屏后画面缩小、偏移或被截断的问题。");
            log.note("1.5.1   四款配色统一移到设置中的「主题与外观」，播放页腾出更多空间显示课程。");
            log.note("1.5.0   图标控制条，四款主题配色，精简课程目录与播放状态。");
            log.note("1.4.0   可选更新提醒，下载校验与系统安装。");
            log.note("1.3.0   整课进度、晴空蓝、深色模式、实时搜索和隐私管理。");
            log.note("1.2   分集计次、独立重置与多关键词搜索。");
            log.show();
        });
        s.confirm("检查更新",false,()->check(true));s.show();
    }
    void resume(){
        if(waiting!=null){
            Release r=waiting;waiting=null;
            if(owner.getPackageManager().canRequestPackageInstalls())install(r);
            else message("尚未允许此来源安装应用，原版本可继续使用。");
        }else if(!busy && prefs.getBoolean("updateAuto",false)
                && Release.due(prefs.getLong("lastUpdateCheck",0),System.currentTimeMillis())){
            check(false);
        }
    }
    private void message(String text){Toast.makeText(owner,text,Toast.LENGTH_LONG).show();}
    private void progress(String text){
        progress=new Sheet(owner,text);
        progress.content.addView(new ProgressBar(owner));
        progress.setOnDismissListener(d->{if(busy){generation++;busy=false;}});
        progress.show();
    }
    private boolean finish(int id){
        if(generation!=id || closed || owner.isDestroyed() || owner.isFinishing())return false;
        busy=false;
        if(progress!=null){progress.setOnDismissListener(null);progress.dismiss();progress=null;}
        return true;
    }
    void check(boolean manual){
        if(busy){if(manual)message("正在检查或下载更新");return;}
        busy=true;int id=++generation;
        if(manual)progress("正在检查更新");
        prefs.edit().putLong("lastUpdateCheck",System.currentTimeMillis()).apply();
        worker.execute(()->{
            try{
                Release r=latest();
                owner.runOnUiThread(()->{
                    if(!finish(id))return;
                    if(!manual && (!prefs.getBoolean("updateAuto",false) || !owner.hasWindowFocus() ||
                            !r.prompt(installed,prefs.getInt("skipVersion",0),prefs.getLong("remindAt",0),System.currentTimeMillis())))return;
                    if(r.newer(installed))offer(r);
                    else if(manual)message("已是最新版本  "+owner.version());
                });
            }catch(Exception e){failure(id,manual,"无法检查更新");}
        });
    }
    private void offer(Release r){
        Sheet s=new Sheet(owner,"发现新版本  "+r.version);
        s.note(r.notes);
        s.note("来自 GitHub  ·  "+((r.size+1023)/1024)+" KB\n通过校验后将交由系统确认安装。");
        s.row("明天提醒",()->prefs.edit().putLong("remindAt",System.currentTimeMillis()+Release.DAY).apply());
        s.row("跳过此版本",()->prefs.edit().putInt("skipVersion",r.code).apply());
        s.confirm("下载更新",false,()->download(r));s.show();
    }
    private void failure(int id,boolean manual,String title){
        owner.runOnUiThread(()->{
            if(!finish(id) || !manual)return;
            Sheet s=new Sheet(owner,title);
            s.note("请检查网络与 GitHub 连接，或稍后重试。未安装任何文件，离线播放不受影响。");
            s.confirm("重新检查",false,()->check(true));s.show();
        });
    }
    private static InputStream open(String address)throws IOException{
        URL url=new URL(address);
        for(int redirects=0;redirects<=5;redirects++){
            String host=url.getHost();
            if(!"https".equals(url.getProtocol()) || !(host.equals("github.com") ||
                    host.equals("raw.githubusercontent.com") || host.equals("release-assets.githubusercontent.com")
                    || host.equals("objects.githubusercontent.com")))throw new IOException("Unexpected origin");
            HttpsURLConnection c=(HttpsURLConnection)url.openConnection();
            c.setConnectTimeout(9000);c.setReadTimeout(15000);
            c.setInstanceFollowRedirects(false);c.setUseCaches(false);
            c.setRequestProperty("User-Agent","PocketPlayer-Android");
            int code=c.getResponseCode();
            if(code==200)return c.getInputStream();
            String next=c.getHeaderField("Location");c.disconnect();
            if(code<300 || code>=400 || next==null)throw new IOException("HTTP "+code);
            url=new URL(url,next);
        }
        throw new IOException("Redirect limit");
    }
    static Release latest()throws IOException{
        for(String base:new String[]{RAW,RELEASES+"latest/download/"}){
            try(InputStream in=open(base+"update.properties")){
                ByteArrayOutputStream out=new ByteArrayOutputStream();
                byte[] buf=new byte[2048];int n;
                while((n=in.read(buf))!=-1){
                    if(out.size()+n>8192)throw new IOException("Invalid metadata");
                    out.write(buf,0,n);
                }
                return Release.parse(out.toString("UTF-8"));
            }catch(IOException|IllegalArgumentException unavailable){/* Try the other official endpoint. */}
        }
        throw new IOException("Release unavailable");
    }
    private void download(Release r){
        if(busy)return;
        busy=true;int id=++generation;
        progress("正在下载并校验");
        worker.execute(()->{
            File tmp=null;
            try{
                tmp=File.createTempFile("update-",".apk",owner.getCacheDir());
                boolean ok=false;
                for(String base:new String[]{RELEASES+"download/v"+r.version+"/",RAW}){
                    if(id!=generation)return;
                    try(InputStream in=open(base+r.file);OutputStream out=new FileOutputStream(tmp)){
                        r.copyVerified(in,out);ok=true;break;
                    }catch(IOException unavailable){/* The main branch also carries the signed APK. */}
                }
                if(!ok || !UpdateFile.valid(owner,tmp,r.code,r.version))throw new IOException("Untrusted APK");
                File verified=tmp;
                owner.runOnUiThread(()->{
                    if(!finish(id)){verified.delete();return;}
                    if(!verified.renameTo(UpdateFile.file(owner))){
                        verified.delete();message("无法保存更新包");return;
                    }
                    prefs.edit().putInt("downloaded",r.code).putString("downloadName",r.file).apply();
                    Sheet s=new Sheet(owner,"已验证  "+r.version);
                    s.note("文件完整，应用签名与当前版本一致。安装将中断播放，学习记录会保留。");
                    s.confirm("继续安装",false,()->install(r));s.show();
                });
                tmp=null;
            }catch(Exception ex){failure(id,true,"下载或校验失败");}
            finally{if(tmp!=null)tmp.delete();}
        });
    }
    private void install(Release r){
        try{
            if(!owner.getPackageManager().canRequestPackageInstalls()){
                Sheet s=new Sheet(owner,"允许安装更新");
                s.note("需要在系统中允许口袋播放器安装此来源的应用。返回后仍需通过系统安装确认。");
                s.confirm("打开系统设置",false,()->{
                    try{
                        waiting=r;
                        owner.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                Uri.parse("package:"+owner.getPackageName())));
                    }catch(RuntimeException e){waiting=null;message("请在系统设置中管理安装权限");}
                });s.show();return;
            }
            if(!r.newer(installed) || !UpdateFile.valid(owner,UpdateFile.file(owner),r.code,r.version)){
                message("更新包不可用，请重新检查");return;
            }
            if(owner.service!=null && owner.service.current()!=null)owner.service.pause();
            owner.startActivity(new Intent(Intent.ACTION_VIEW)
                    .setDataAndType(UpdateFile.URI,"application/vnd.android.package-archive")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
        }catch(RuntimeException e){message("无法打开系统安装程序");}
    }
    void clear(){generation++;waiting=null;busy=false;UpdateFile.file(owner).delete();}
    void close(){closed=true;generation++;if(progress!=null)progress.dismiss();}
}
