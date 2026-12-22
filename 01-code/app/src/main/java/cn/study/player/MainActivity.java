package cn.study.player;

import android.app.*;
import android.content.*;
import android.content.pm.ActivityInfo;
import android.content.res.Configuration;
import android.graphics.*;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import static cn.study.player.Library.*;
import static cn.study.player.Ui.*;

public final class MainActivity extends Activity {
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Set<String> collapsed=new HashSet<>();
    private final ArrayList<Node> visible=new ArrayList<>();
    private final Map<String,Watch> history=new HashMap<>();
    private Map<String,Set<String>> tags=new HashMap<>();
    private String filter="",query="";
    private Map<String,String> roots=new LinkedHashMap<>();
    private List<Node> tree=new ArrayList<>(),queue=new ArrayList<>();
    private String root="",busy="",lastId="";
    private Store db;
    private SharedPreferences prefs;
    private Updates updates;
    private LinearLayout page,top,tab,home,banner;
    private ScrollView homeScroll;
    private ListView list;
    private FrameLayout playlist,screens;
    private SettingsPage settingsPage;
    private int returnHomeY;
    private TextView summary,resume,filterButton,bannerTitle,bannerStatus;
    private View courseBar;
    private TextView coursePercent,courseTitle,searchIcon;
    private TextView multiButton,moreButton;
    private LinearLayout courseHeader,batchActions;
    private final Set<String> checkedIds=new HashSet<>();
    private boolean selecting;
    private EditText searchBox;
    private boolean searching;
    private int savedIndex,savedOffset;
    private final Runnable match=this::applySearch;

    private PlayerPanel panel;
    private boolean flat,initial,foreground;
    boolean full;
    Playback service;
    private final ServiceConnection connection=new ServiceConnection(){
        public void onServiceConnected(ComponentName name,IBinder binder){
            service=((Playback.Link)binder).service();
            service.changed=MainActivity.this::onPlayback;
            if(panel.video.getHolder().getSurface().isValid())service.attach(panel.video.getHolder());
            if(initial){
                if(service.current()!=null)open(service.root,true);
                else if(prefs.getBoolean("resume",true))restore();
            }
            initial=false;
            onPlayback();
        }
        public void onServiceDisconnected(ComponentName name){service=null;onPlayback();}
    };
    private final Runnable tick=new Runnable(){
        public void run(){
            if(service!=null && service.current()!=null){
                if(active())panel.progress();else updateBanner();
            }
            handler.postDelayed(this,1000);
        }
    };
    public void onCreate(Bundle state){
        super.onCreate(state);
        palette(this);
        db=Store.get(this);prefs=getSharedPreferences("options",0);
        updates=new Updates(this,prefs);
        applySystemTheme();
        initial=state==null;
        page=box(this,true);page.setGravity(Gravity.TOP);page.setBackgroundColor(BG);
        page.setOnApplyWindowInsetsListener((v,i)->{
            if(full)v.setPadding(0,0,0,0);
            else {
                int bottom=i.getSystemWindowInsetBottom();
                if(Build.VERSION.SDK_INT>=30 && searching){
                    int keyboard=i.getInsets(WindowInsets.Type.ime()).bottom;
                    bottom=Math.max(bottom,keyboard);
                    if(active())panel.setVisibility(keyboard>0?View.GONE:View.VISIBLE);
                }
                v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),
                    i.getSystemWindowInsetRight(),bottom);
            }
            return i;
        });
        if(Build.VERSION.SDK_INT>=30)getWindow().setDecorFitsSystemWindows(false);
        top=box(this,false);pad(top,6,3);page.addView(top,new LinearLayout.LayoutParams(-1,dp(this,54)));
        setupBanner();
        panel=new PlayerPanel(this);panel.setVisibility(View.GONE);page.addView(panel,new LinearLayout.LayoutParams(-1,0));
        tab=box(this,false);page.addView(tab);
        homeScroll=new ScrollView(this);home=box(this,true);home.setGravity(Gravity.TOP);pad(home,17,8);
        homeScroll.addView(home);page.addView(homeScroll,new LinearLayout.LayoutParams(-1,0,1));
        list=new ListView(this);list.setDivider(null);list.setAdapter(rows);
        list.setPadding(dp(this,10),0,dp(this,14),dp(this,36));list.setClipToPadding(false);
        list.setOnItemClickListener((p,v,i,id)->{
            Node item=visible.get(i);
            if(selecting && !item.folder)toggleSelection(item);
            else if(item.folder){
                if(!collapsed.add(item.path))collapsed.remove(item.path);
                rebuild();
            }else if(active() && service.current().id.equals(item.id) && service.isQueue(queue))service.toggle();
            else start(queue.indexOf(item));
        });
        list.setOnItemLongClickListener((p,v,i,id)->{
            Node item=visible.get(i);
            if(selecting)toggleSelection(item);
            else if(item.folder)reset(item.path,item.name);
            else{
                Sheet dialog=new Sheet(this,item.name);
                Watch w=history.get(item.id);
                boolean done=w!=null && w.done;
                dialog.note(item.path+"\n\n"+details(w));
                dialog.row(done?"取消已看完":"标为已看完",()->markDone(Collections.singletonList(item),!done));
                dialog.row("编辑标签",()->editTags(item));
                dialog.row("多选",()->beginSelection(item));
                dialog.confirm("播放",false,()->start(queue.indexOf(item)));
                dialog.show();
            }
            return true;
        });
        playlist=new FrameLayout(this);
        playlist.addView(list,new FrameLayout.LayoutParams(-1,-1));
        playlist.addView(new PlaylistRail(this,list),new FrameLayout.LayoutParams(dp(this,24),-1,Gravity.END));
        page.addView(playlist,new LinearLayout.LayoutParams(-1,0,1));
        screens=new FrameLayout(this);
        screens.addView(page);
        setContentView(screens);
        roots=db.roots();
        String saved=state==null?"":state.getString("root","");
        if(roots.containsKey(saved))open(saved,true);else library();
        if(state!=null && state.containsKey("settingsScroll")){
            settings(state.getInt("settingsScroll"));
            if(root.isEmpty())returnHomeY=state.getInt("homeScroll");
            else list.setSelectionFromTop(state.getInt("listIndex"),state.getInt("listTop"));
        }
        bindService(new Intent(this,Playback.class),connection,BIND_AUTO_CREATE);
    }
    public void onNewIntent(Intent i){
        super.onNewIntent(i);
        if("show".equals(i.getAction()) && service!=null && service.current()!=null){
            closeSettings();open(service.root,false);
        }
    }
    public void onSaveInstanceState(Bundle b){
        super.onSaveInstanceState(b);b.putString("root",root);
        if(settingsPage!=null){
            b.putInt("settingsScroll",settingsPage.scroll.getScrollY());
            b.putInt("homeScroll",returnHomeY);
            b.putInt("listIndex",list.getFirstVisiblePosition());
            b.putInt("listTop",list.getChildCount()>0?list.getChildAt(0).getTop():0);
        }
    }
    public void onStart(){super.onStart();foreground=true;handler.post(tick);onPlayback();}
    @Override public void onResume(){
        super.onResume();
        updates.resume();
    }
    public void onStop(){
        foreground=false;handler.removeCallbacks(tick);
        panel.endHold();
        if(service!=null && !isChangingConfigurations() && !prefs.getBoolean("background",true))service.pause();
        super.onStop();
    }
    public void onDestroy(){
        updates.close();
        handler.removeCallbacksAndMessages(null);
        if(service!=null){service.changed=null;service.attach(null);}
        unbindService(connection);super.onDestroy();
    }
    private void restore(){
        String key=prefs.getString("recentRoot","");
        if(!roots.containsKey(key))return;
        open(key,true);
        String id=prefs.getString("recentId","");
        for(int i=0;i<queue.size();i++){
            Watch w=history.get(id);
            if(queue.get(i).id.equals(id) && w!=null && w.last>0 && (!w.done || w.start()>0)){
                start(i);break;
            }
        }
    }
    private TextView title(String s){
        TextView t=label(this,s,21,INK,true);single(t);pad(t,6,0);weight(top,t);return t;
    }
    private void setupBanner(){
        banner=box(this,false);pad(banner,15,10);shape(banner,DEEP,15);
        banner.setVisibility(View.GONE);
        banner.setContentDescription("返回播放列表");banner.setFocusable(true);
        banner.setOnClickListener(v->{
            if(service==null || service.current()==null)return;
            open(service.root,false);locate();
        });
        LinearLayout info=box(this,true);
        bannerStatus=label(this,"",12,BRIGHT,true);single(bannerStatus);
        bannerTitle=label(this,"",15,WHITE,true);single(bannerTitle);
        info.addView(bannerStatus);info.addView(space(3));info.addView(bannerTitle);
        weight(banner,info);
        banner.addView(label(this,"   播放列表  ›",14,WHITE,true));
        LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-1,-2);
        params.setMargins(dp(this,16),0,dp(this,16),dp(this,10));
        page.addView(banner,params);
    }
    private void updateBanner(){
        if(service==null || service.current()==null || active() || full){
            banner.setVisibility(View.GONE);return;
        }
        String state=service.ended?"已播完":service.wantsPlay?"正在播放":"已暂停";
        long remaining=service.sleepRemaining();
        bannerStatus.setText(state+"   "+clock(service.position())+" / "+clock(service.duration())
                +(remaining>0?"   定时 "+clock(remaining+999):""));
        bannerTitle.setText(service.current().name);
        banner.setVisibility(View.VISIBLE);
    }
    private void library(){
        handler.removeCallbacks(match);searching=false;root="";top.removeAllViews();tab.setVisibility(View.GONE);
        playlist.setVisibility(View.GONE);homeScroll.setVisibility(View.VISIBLE);
        top.setBackgroundColor(BG);
        title("我的课程");top.addView(button(this,"设置",this::settings));
        top.addView(button(this,"＋ 添加目录",this::pick));
        roots=db.roots();showCards();onPlayback();
    }
    private void showCards(){
        home.removeAllViews();
        if(roots.isEmpty()){
            LinearLayout hero=box(this,true);shape(hero,DEEP,24);pad(hero,24,30);
            hero.addView(label(this,getString(R.string.app_name)+"   /   离线学习",14,BRIGHT,true));
            TextView lead=label(this,"从一个目录开始学习",23,WHITE,true);pad(lead,0,20);hero.addView(lead);
            TextView explain=label(this,"保留原来的文件夹结构，按文件名连续播放。每个视频都能接着上次的位置看。",15,0xffeeeeee,false);
            explain.setLineSpacing(dp(this,4),1);hero.addView(explain);
            hero.addView(space(26));
            TextView choose=button(this,busy.isEmpty()?"选择课程目录":"正在扫描…",this::pick);
            shape(choose,BRIGHT,13);choose.setTextColor(DEEP);hero.addView(choose,new LinearLayout.LayoutParams(-1,dp(this,50)));
            home.addView(hero);
            TextView hint=label(this,"只读取你选中的目录和向下 5 层子目录。视频和学习记录都留在本机。",14,MUTED,false);
            pad(hint,7,18);home.addView(hint);credit();return;
        }
        home.addView(label(this,"播放列表  ·  "+roots.size(),14,MUTED,true));home.addView(space(10));
        for(Map.Entry<String,String> en:roots.entrySet()){
            String key=en.getKey();
            Course c=new Course(db.tree(key),db.history(key));
            LinearLayout card=box(this,true);shape(card,CARD,18);pad(card,16,14);
            LinearLayout header=box(this,false);
            TextView name=label(this,en.getValue(),19,INK,true);single(name);weight(header,name);
            header.addView(button(this,"管理",()->manage(key)));card.addView(header);
            LinearLayout progress=box(this,false);
            weight(progress,label(this,"整课进度   "+c.done+" / "+c.total+" 集",14,MUTED,false));
            progress.addView(label(this,c.percent()+"%",23,ACCENT,true));card.addView(progress);
            card.addView(space(6));card.addView(meter(c.done,c.total),new LinearLayout.LayoutParams(-1,dp(this,6)));
            card.addView(space(10));
            card.addView(label(this,"看完 "+c.done+"   ·   在看 "+c.part+"   ·   未看 "+c.remaining(),13,MUTED,false));
            if(c.latest>0){
                TextView last=label(this,"最近 "+date(c.latest)+"   "+c.recent,13,MUTED,false);
                single(last);pad(last,0,10);card.addView(last);
            }
            TextView go=button(this,key.equals(busy)?"扫描中…":"打开播放列表  ›",()->open(key,true));
            go.setGravity(Gravity.CENTER_VERTICAL);pad(go,0,0);card.addView(go);
            card.setOnClickListener(v->open(key,true));home.addView(card);home.addView(space(12));
        }
        credit();
    }
    private void credit(){
        TextView footer=label(this,getString(R.string.app_name)+"   ·   "+getString(R.string.credit),12,MUTED,false);
        footer.setGravity(Gravity.CENTER);pad(footer,0,12);
        home.addView(footer,new LinearLayout.LayoutParams(-1,-2));
    }
    private void manage(String key){
        Sheet s=new Sheet(this,roots.get(key));
        s.row("打开播放列表",()->open(key,true));
        s.row("移出课程库",()->removeFolder(key)).setTextColor(DANGER);
        s.show();
    }
    private void revoke(String key){
        try{getContentResolver().releasePersistableUriPermission(Uri.parse(key),Intent.FLAG_GRANT_READ_URI_PERMISSION);}
        catch(SecurityException ignored){}
    }
    private void removeFolder(String key){
        Sheet s=new Sheet(this,"移出「"+roots.getOrDefault(key,"已授权目录")+"」");
        s.note("将撤销本应用的目录读取授权。视频文件不会被删除。");
        CheckBox forget=s.check("同时清除该课程的学习记录和标签",false);
        s.confirm("确认移出",true,()->{
            if(!busy.isEmpty()){toast("请等待扫描完成");return;}
            if(service!=null && key.equals(service.root))service.stopPlayback();
            if(forget.isChecked()){
                db.reset(key,"",true,true,true);
                clearPrefs(key);
            }
            db.forget(key);revoke(key);library();
        });
        s.show();
    }
    private void clearPrefs(String key){
        SharedPreferences.Editor e=prefs.edit().remove("query:"+key).remove("filter:"+key)
                .remove("playingQuery:"+key).remove("playingTag:"+key);
        if(key.equals(prefs.getString("recentRoot","")))e.remove("recentRoot").remove("recentId");
        e.apply();
    }
    private void settings(){
        settings(settingsPage==null?0:settingsPage.scroll.getScrollY());
    }
    private void settings(int scrollY){
        if(settingsPage!=null)screens.removeView(settingsPage);
        else{
            if(searching)hideKeyboard();
            returnHomeY=homeScroll.getScrollY();
            page.setVisibility(View.GONE);
        }
        SettingsPage s=new SettingsPage(this,this::closeSettings);
        settingsPage=s;
        s.section(null);
        s.row("主题与外观",THEMES[theme]+" · "+prefs.getString("appearance","深色"),this::appearance);
        s.section("播放与手势");
        s.option("自动连播下一集","auto",prefs);
        s.option("后台与锁屏播放","background",prefs);
        s.option("启动时续播上次视频","resume",prefs);
        s.option("全屏亮度与音量手势","gestures",prefs);
        s.row("默认倍速",rate(prefs.getFloat("speed",1)),()->defaultSpeed(false));
        s.row("长按倍速",rate(prefs.getFloat("holdSpeed",2)),()->defaultSpeed(true));
        s.section("数据与应用");
        s.row("隐私与数据","",this::privacy);
        s.row("版本更新",version(),updates::settings);
        s.row("关于口袋播放器","",this::about);
        screens.addView(s);
        s.requestApplyInsets();
        if(scrollY>0)s.scroll.post(()->s.scroll.scrollTo(0,scrollY));
    }
    private void closeSettings(){
        if(settingsPage==null)return;
        screens.removeView(settingsPage);settingsPage=null;
        page.setVisibility(View.VISIBLE);
        if(root.isEmpty())homeScroll.post(()->homeScroll.scrollTo(0,returnHomeY));
        page.requestApplyInsets();
    }
    private void appearance(){
        Sheet s=new Sheet(this,"主题与外观");
        String[] modes={"深色","浅色","跟随系统"};
        s.note("明暗模式");
        s.grid(modes,3,Arrays.asList(modes).indexOf(prefs.getString("appearance","深色")),i->{
            prefs.edit().putString("appearance",modes[i]).apply();
            recreate();
        });
        s.note("主题色");
        s.themeGrid(this::selectTheme);
        s.show();
    }
    private void selectTheme(int value){
        prefs.edit().putInt("theme",value).apply();
        palette(this);panel.recolor();
        shape(banner,DEEP,15);bannerStatus.setTextColor(BRIGHT);
        if(root.isEmpty())library();
        else{tintCourse();stats();rows.notifyDataSetChanged();}
        if(settingsPage!=null)settings();
    }
    private void tintCourse(){
        top.setBackground(new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT,new int[]{TINT,BG}));
        coursePercent.setTextColor(ACCENT);
        shape(resume,PRIMARY,24);
        filterButton.setCompoundDrawables(glyph(this,R.drawable.ic_filter,filter.isEmpty()?MUTED:ACCENT,19),null,null,null);
        courseBar.setBackgroundColor(ACCENT);
    }
    String version(){
        try{return getPackageManager().getPackageInfo(getPackageName(),0).versionName;}
        catch(android.content.pm.PackageManager.NameNotFoundException e){return "";}
    }
    private void about(){
        Sheet s=new Sheet(this,"口袋播放器  "+version());
        s.note(getString(R.string.credit)+"\n本地视频学习工具，支持分集记忆与离线播放。");
        s.note("1.5   图标播放栏 · 四种主题色 · 紧凑课程目录\n1.4   可选更新提醒 · 下载校验 · 系统安装\n1.3   整课进度 · 实时搜索 · 隐私管理");
        s.row("检查更新",()->updates.check(true));
        s.show();
    }
    boolean gestures(){return prefs.getBoolean("gestures",true);}
    private void defaultSpeed(boolean hold){
        String key=hold?"holdSpeed":"speed";
        float[] values=hold?new float[]{1.25f,1.5f,1.75f,2,2.5f,3}:new float[]{.5f,.75f,1,1.25f,1.5f,1.75f,2};
        int selected=-1;
        String[] names=new String[values.length];
        for(int i=0;i<values.length;i++){
            names[i]=rate(values[i]);if(values[i]==prefs.getFloat(key,hold?2:1))selected=i;
        }
        Sheet s=new Sheet(this,hold?"长按倍速":"默认倍速");
        s.grid(names,3,selected,i->{
            prefs.edit().putFloat(key,values[i]).apply();
            if(!hold && service!=null)service.speed(values[i]);
            settings();
        });s.show();
    }
    private void privacy(){
        Sheet s=new Sheet(this,"隐私与数据");
        s.note("只有你在系统选择器中授权后，应用才读取目录。撤销授权可从下方目录移出课程。");
        s.childRow("已授权的文件夹",()->grants(s));
        s.childRow("清除搜索记录",()->clearLocal(s,0));
        s.childRow("清除所有课程的播放进度和次数",()->clearLocal(s,1));
        s.childRow("隐私政策与权限说明",()->{
            Sheet policy=new Sheet(this,"隐私政策与权限说明");
            policy.note("终生打卡出品 · 本应用不含广告、账号或第三方统计。仅在你选择文件夹后读取其中的视频和目录名称，用于排序、检索与播放。");
            policy.note("目录索引、断点、完播次数、标签和搜索条件保存在本机，直至你清除或卸载。移出课程默认保留记录，可选择一并清除。");
            policy.note("前台媒体服务与唤醒锁用于后台和锁屏播放。可在设置中关闭后台播放。应用不修改原始视频。");
            policy.note("手动检查或开启自动检查后，应用通过 HTTPS 访问 GitHub 及其下载服务，对方可见 IP 地址等连接信息。不会上传课程名称、目录、视频或学习记录。安装更新时才申请安装来源授权，可在系统设置中撤销。");
            policy.show();
        });
        s.childRow("清除全部本地数据",()->clearLocal(s,2)).setTextColor(DANGER);
        s.show();
    }
    private void grants(Sheet parent){
        Sheet s=new Sheet(this,"已授权的文件夹");
        List<UriPermission> permissions=getContentResolver().getPersistedUriPermissions();
        if(permissions.isEmpty())s.note("尚未授权文件夹");
        for(UriPermission p:permissions){
            String key=p.getUri().toString();
            s.row(roots.getOrDefault(key,"已授权目录")+"  ·  撤销授权",()->{parent.dismiss();removeFolder(key);});
            s.note(Uri.decode(p.getUri().getLastPathSegment()));
        }
        s.row("添加或重新授权目录",()->{parent.dismiss();pick();});s.show();
    }
    private void clearLocal(Sheet parent,int type){
        String[] names={"清除全部搜索记录","重置所有课程的进度和次数","清除全部本地数据"};
        Sheet s=new Sheet(this,names[type]);
        s.note(type==2?"清除所有目录授权、索引、学习记录、标签和设置。视频文件会保留，此操作无法撤销。":
                type==1?"包含已移出课程的记录。标签与视频文件保留。":"清空所有课程保存的搜索条件。");
        s.confirm("确认清除",true,()->{
            if(!busy.isEmpty()){toast("请等待扫描完成");return;}
            parent.dismiss();
            if(type>0 && service!=null)service.stopPlayback();
            SharedPreferences.Editor e=prefs.edit();
            if(type==2){
                updates.clear();
                for(UriPermission p:getContentResolver().getPersistedUriPermissions())revoke(p.getUri().toString());
                db.clear(true);e.clear();
                if(service!=null){service.speed=1;service.setVolume(100);}
            }else if(type==1){
                db.clear(false);e.remove("recentRoot").remove("recentId");
            }else for(String k:prefs.getAll().keySet())if(k.startsWith("query:") || k.startsWith("playingQuery:"))e.remove(k);
            e.apply();
            if(type==2){recreate();return;}
            if(type==0 && !root.isEmpty())exitSearch();
            else if(type==2 || root.isEmpty())library();else load();
            toast("清除完成");
        });s.show();
    }
    private void pick(){
        Sheet s=new Sheet(this,"添加本地课程");
        s.note("选择课程文件夹后，口袋播放器将只读访问该目录和向下 5 层子目录，用来查找视频并记住学习进度。");
        s.note("授权保存在本机。你可以在「设置 → 隐私与数据」中随时撤销，原视频不会被修改。");
        s.confirm("选择文件夹",false,this::chooseDirectory);
        s.show();
    }
    private void chooseDirectory(){
        if(!busy.isEmpty()){toast("请等待当前扫描完成");return;}
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).putExtra(Intent.EXTRA_LOCAL_ONLY,true);
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        startActivityForResult(i,42);
    }
    protected void onActivityResult(int code,int result,Intent data){
        super.onActivityResult(code,result,data);
        if(code!=42 || result!=RESULT_OK || data==null || data.getData()==null)return;
        Uri uri=data.getData();
        try{
            if((data.getFlags() & Intent.FLAG_GRANT_READ_URI_PERMISSION)==0){toast("未获得读取授权");return;}
            getContentResolver().takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);
            refresh(uri.toString(),true);
        }catch(SecurityException e){toast("未获得目录授权，请重新选择");}
    }
    private void refresh(String key,boolean enter){
        if(!busy.isEmpty())return;
        busy=key;if(root.isEmpty())showCards();else stats();
        Scanner scanner=new Scanner(this,key);
        Scanner.io.execute(()->{
            Exception failure=null;
            try{scanner.update(db);}catch(RuntimeException ex){failure=ex;}
            boolean ok=failure==null;
            runOnUiThread(()->{
                if(isDestroyed())return;
                busy="";
                if(!ok){
                    if(enter && !roots.containsKey(key))revoke(key);
                    Sheet lost=new Sheet(this,"暂时无法读取课程");
                    lost.note("请检查文件夹是否可用。学习记录已保留，可重新选择原目录授权。");
                    lost.confirm("重新授权",false,this::pick);lost.show();
                    if(root.isEmpty())showCards();else stats();
                    return;
                }
                roots=db.roots();
                if(enter){closeSettings();open(key,false);}
                else if(root.equals(key))load();
                else if(root.isEmpty())showCards();
            });
        });
    }
    private void open(String key,boolean scan){
        if(!roots.containsKey(key))return;
        selecting=false;checkedIds.clear();
        handler.removeCallbacks(match);
        filter=prefs.getString("filter:"+key,"");
        query=prefs.getString("query:"+key,"");
        searching=!query.isEmpty();savedIndex=savedOffset=0;
        root=key;collapsed.clear();top.removeAllViews();
        top.addView(icon("‹ 返回",R.drawable.ic_back,this::onBackPressed));
        courseTitle=title(roots.get(key));courseTitle.setTextSize(16);
        searchBox=new EditText(this);searchBox.setSingleLine(true);searchBox.setTextSize(15);
        searchBox.setTextColor(INK);searchBox.setHintTextColor(MUTED);searchBox.setHint("搜本课，空格分词");
        searchBox.setContentDescription("搜索关键词");shape(searchBox,SOFT,23);pad(searchBox,14,10);
        searchBox.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        searchBox.setText(query);weight(top,searchBox);
        searchBox.addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence s,int a,int b,int c){}
            public void onTextChanged(CharSequence s,int a,int b,int c){}
            public void afterTextChanged(android.text.Editable s){
                handler.removeCallbacks(match);handler.postDelayed(match,150);
            }
        });
        searchBox.setOnEditorActionListener((v,action,e)->{
            if(action!=android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH)return false;
            applySearch();hideKeyboard();return true;
        });
        searchIcon=icon("搜索",R.drawable.ic_search,()->{
            if(searching){exitSearch();return;}
            savedIndex=list.getFirstVisiblePosition();
            savedOffset=list.getChildCount()==0?0:list.getChildAt(0).getTop();
            searching=true;displaySearch();searchBox.requestFocus();
            getSystemService(android.view.inputmethod.InputMethodManager.class).showSoftInput(searchBox,0);
        });
        top.addView(searchIcon);displaySearch();
        multiButton=button(this,"多选",()->{
            if(selecting)toggleSelection(null);else beginSelection(null);
        });
        top.addView(multiButton);
        moreButton=icon("更多",R.drawable.ic_more,this::more);
        top.addView(moreButton);
        homeScroll.setVisibility(View.GONE);
        playlist.setVisibility(View.VISIBLE);tab.setVisibility(View.VISIBLE);
        tab.removeAllViews();tab.setOrientation(LinearLayout.VERTICAL);pad(tab,16,11);
        LinearLayout line=box(this,false),info=box(this,true),heading=box(this,false);
        heading.addView(label(this,"课程目录",17,INK,true));
        coursePercent=label(this,"",13,ACCENT,true);pad(coursePercent,7,0);
        heading.addView(coursePercent);info.addView(heading);
        summary=label(this,"",12,MUTED,false);pad(summary,0,3);info.addView(summary);
        weight(line,info);
        filterButton=icon("标签筛选",R.drawable.ic_filter,this::chooseFilter);
        line.addView(filterButton);
        resume=button(this,"按序播放",this::resumeRecent);
        resume.setTextSize(13);pad(resume,13,0);resume.setTextColor(WHITE);
        resume.setCompoundDrawables(glyph(this,R.drawable.ic_queue,WHITE,17),null,null,null);
        resume.setCompoundDrawablePadding(dp(this,6));line.addView(resume);
        courseHeader=line;tab.addView(courseHeader);
        batchActions=box(this,false);batchActions.setVisibility(View.GONE);
        batchAction("添加标签",()->editTags(selection(),TagMode.ADD));
        batchAction("移除标签",()->editTags(selection(),TagMode.REMOVE));
        batchAction("标为已看完",()->markDone(selection(),true));
        batchAction("取消已看完",()->markDone(selection(),false));
        tab.addView(batchActions);
        LinearLayout track=box(this,false);track.setBackgroundColor(SOFT);
        courseBar=new View(this);
        track.setWeightSum(1000);
        track.addView(courseBar,new LinearLayout.LayoutParams(0,-1,0));
        tab.addView(track,new LinearLayout.LayoutParams(-1,dp(this,2)));
        tintCourse();
        load();list.setSelection(0);onPlayback();
        if(scan)refresh(root,false);
    }
    private void load(){
        tree=db.tree(root);tags=db.tags(root);
        history.clear();history.putAll(db.history(root));
        applyQueue();
    }
    private TextView icon(String desc,int res,Runnable task){
        TextView v=button(this,"",task);v.setContentDescription(desc);
        v.setCompoundDrawables(glyph(this,res,INK,18),null,null,null);
        pad(v,13,0);return v;
    }
    private void more(){
        Sheet s=new Sheet(this,roots.get(root));
        if(active())s.row("定位当前视频",()->{collapsed.clear();rebuild();locate();});
        if(!filtered())s.row(flat?"看目录":"看全部",()->{flat=!flat;rebuild();locate();});
        s.row("刷新本课",()->refresh(root,false));
        s.row("播放设置",this::settings);
        s.row("重置本课记录",()->reset("",roots.get(root))).setTextColor(DANGER);
        s.show();
    }
    private void applyQueue(){
        queue=tagged(tree,tags,filter);
        if(!query.isEmpty())queue=search(queue,query);
        if(selecting){
            Set<String> ids=new HashSet<>();
            for(Node n:queue)ids.add(n.id);
            checkedIds.retainAll(ids);
        }
        // Browsing has its own results. Only selecting a video commits a search queue.
        if(active()){
            String committed=prefs.getString("playingQuery:"+root,"");
            String label=prefs.getString("playingTag:"+root,"");
            List<Node> playing=tagged(tree,tags,label);
            if(!committed.isEmpty())playing=search(playing,committed);
            service.replaceQueue(root,playing);
        }
        filterButton.setContentDescription(filter.isEmpty()?"标签筛选":"切换标签");
        tintCourse();
        rebuild();
        if(active())panel.refresh();
    }
    private boolean filtered(){return !query.isEmpty() || !filter.isEmpty();}
    private void displaySearch(){
        courseTitle.setVisibility(searching?View.GONE:View.VISIBLE);
        searchBox.setVisibility(searching?View.VISIBLE:View.GONE);
        searchIcon.setContentDescription(searching?"清除搜索":"搜索");
        if(searching){
            searchIcon.setCompoundDrawables(null,null,null,null);
            searchIcon.setText("×");searchIcon.setTextSize(23);
        }else{
            searchIcon.setText("");
            searchIcon.setCompoundDrawables(glyph(this,R.drawable.ic_search,INK,18),null,null,null);
        }
    }
    private void hideKeyboard(){
        getSystemService(android.view.inputmethod.InputMethodManager.class)
                .hideSoftInputFromWindow(top.getWindowToken(),0);
    }
    private void exitSearch(){
        hideKeyboard();searchBox.setText("");searching=false;displaySearch();applySearch();
        prefs.edit().remove("query:"+root).apply();
        if(active()){
            prefs.edit().remove("playingQuery:"+root).apply();
            panel.setVisibility(View.VISIBLE);
            applyQueue();
        }
    }
    private void applySearch(){
        handler.removeCallbacks(match);
        if(root.isEmpty())return;
        query=normalizeQuery(searchBox.getText().toString());
        applyQueue();
        if(query.isEmpty())list.setSelectionFromTop(savedIndex,savedOffset);
        else list.setSelection(0);
    }
    private CharSequence highlight(String value){
        if(query.isEmpty())return value;
        android.text.SpannableString s=new android.text.SpannableString(value);
        for(String term:keywords(query)){
            if(term.isEmpty())continue;
            for(int i=0;i+term.length()<=value.length();i++){
                if(!value.regionMatches(true,i,term,0,term.length()))continue;
                s.setSpan(new android.text.style.BackgroundColorSpan(night?0xff725519:0xffffe6a5),
                        i,i+term.length(),android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                i+=term.length()-1;
            }
        }
        return s;
    }
    private void batchAction(String title,Runnable task){
        TextView button=button(this,title,task);
        pad(button,1,0);button.setTextSize(13);
        weight(batchActions,button);
    }
    private void beginSelection(Node first){
        if(searching){
            hideKeyboard();
            if(!normalizeQuery(searchBox.getText().toString()).equals(query))applySearch();
            handler.removeCallbacks(match);
        }
        if(queue.isEmpty()){toast("没有可选择的视频");return;}
        selecting=true;
        if(first!=null && queue.contains(first))checkedIds.add(first.id);
        searchBox.setVisibility(View.GONE);searchIcon.setVisibility(View.GONE);
        moreButton.setVisibility(View.GONE);courseTitle.setVisibility(View.VISIBLE);
        courseHeader.setVisibility(View.GONE);batchActions.setVisibility(View.VISIBLE);
        updateSelection();
    }
    private void endSelection(){
        if(!selecting)return;
        selecting=false;checkedIds.clear();
        courseTitle.setText(roots.get(root));multiButton.setText("多选");
        searchIcon.setVisibility(View.VISIBLE);moreButton.setVisibility(View.VISIBLE);
        batchActions.setVisibility(View.GONE);courseHeader.setVisibility(View.VISIBLE);
        displaySearch();rows.notifyDataSetChanged();
    }
    private List<Node> selection(){
        List<Node> result=new ArrayList<>();
        for(Node n:queue)if(checkedIds.contains(n.id))result.add(n);
        return result;
    }
    private void toggleSelection(Node item){
        if(item!=null && !item.folder){
            if(!checkedIds.add(item.id))checkedIds.remove(item.id);
        }else{
            Set<String> group=new HashSet<>();
            for(Node n:queue)if(item==null || inside(n.path,item.path))group.add(n.id);
            if(checkedIds.containsAll(group))checkedIds.removeAll(group);else checkedIds.addAll(group);
        }
        updateSelection();
    }
    private void updateSelection(){
        courseTitle.setText("已选 "+checkedIds.size()+" / "+queue.size()+" 集");
        multiButton.setText(!queue.isEmpty() && checkedIds.size()==queue.size()?"取消全选":"全选");
        for(int i=0;i<batchActions.getChildCount();i++){
            View action=batchActions.getChildAt(i);
            action.setEnabled(!checkedIds.isEmpty());
            action.setAlpha(checkedIds.isEmpty()?.4f:1f);
        }
        rows.notifyDataSetChanged();
    }
    private void markDone(List<Node> items,boolean done){
        if(items.isEmpty())return;
        db.markDone(root,items,done);
        // The active service periodically saves its own Watch instance.
        for(Node n:items){
            Watch w=history.computeIfAbsent(n.id,id->new Watch());
            if(active() && n.id.equals(service.current().id)){
                w=service.watch;
                history.put(n.id,w);
            }
            w.done=done;
        }
        endSelection();stats();rows.notifyDataSetChanged();
        toast(items.size()+" 集"+(done?"已标为看完":"已取消完成标记"));
    }
    private Set<String> availableTags(){
        Set<String> result=new TreeSet<>();
        for(Node n:tree)if(tags.containsKey(n.id))result.addAll(tags.get(n.id));
        return result;
    }
    private enum TagMode { EDIT, ADD, REMOVE }
    private void editTags(Node n){editTags(Collections.singletonList(n),TagMode.EDIT);}
    private void editTags(List<Node> items,TagMode mode){
        if(items.isEmpty())return;
        boolean single=mode==TagMode.EDIT,remove=mode==TagMode.REMOVE;
        Set<String> chosen=new LinkedHashSet<>();
        if(single)chosen.addAll(tags.getOrDefault(items.get(0).id,Collections.emptySet()));
        Set<String> options=new LinkedHashSet<>(Arrays.asList("重点","复习","收藏"));
        if(remove){
            options.clear();
            for(Node n:items)options.addAll(tags.getOrDefault(n.id,Collections.emptySet()));
            if(options.isEmpty()){toast("所选视频没有标签");return;}
        }else options.addAll(availableTags());
        Sheet dialog=new Sheet(this,single?"视频标签":remove?"批量移除标签":"批量添加标签");
        LinearLayout content=dialog.content;
        if(single){
            TextView title=label(this,items.get(0).name,14,MUTED,false);single(title);content.addView(title);
        }else dialog.note("已选 "+items.size()+" 集 · "+(remove?"仅移除勾选的标签":"保留每集已有的标签"));
        EditText custom=new EditText(this);
        custom.setContentDescription("新标签");custom.setHint("新标签（选填，最多 20 字）");
        custom.setSingleLine(true);custom.setTextColor(INK);custom.setHintTextColor(MUTED);
        if(!remove)content.addView(custom,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout line=null;
        int i=0;
        for(String label:options){
            if(i++%3==0){line=box(this,false);content.addView(line);}
            CheckBox option=new CheckBox(this);option.setButtonDrawable(null);option.setGravity(Gravity.CENTER);
            option.setText(label);option.setMinHeight(dp(this,46));option.setTextSize(14);
            option.setOnCheckedChangeListener((v,checked)->{
                if(checked)chosen.add(label);else chosen.remove(label);
                shape(v,checked?PRIMARY:SOFT,20);v.setTextColor(checked?WHITE:INK);
            });
            shape(option,SOFT,20);option.setTextColor(INK);option.setChecked(chosen.contains(label));
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);
            int gap=dp(this,4);lp.setMargins(gap,gap,gap,gap);line.addView(option,lp);
        }
        String key=root;
        dialog.primary(single?"保存":remove?"确认移除":"确认添加",remove,()->{
            if(!key.equals(root)){dialog.dismiss();return;}
            String added=custom.getText().toString().trim();
            if(added.codePointCount(0,added.length())>20){
                custom.setError("标签最多 20 字");return;
            }
            if(!added.isEmpty())chosen.add(added);
            if(single)db.setTags(root,items.get(0).id,chosen);
            else{
                if(chosen.isEmpty()){toast("请先选择标签");return;}
                db.changeTags(root,items,chosen,!remove);
                endSelection();
                toast("已更新 "+items.size()+" 集的标签");
            }
            tags=db.tags(root);
            applyQueue();dialog.dismiss();
        });
        dialog.show();
    }
    private void chooseFilter(){
        List<String> options=new ArrayList<>(availableTags());
        if(options.isEmpty() && filter.isEmpty()){
            toast("先点视频右侧的「标签」，添加要筛选的标签");return;
        }
        if(!filter.isEmpty() && !options.contains(filter))options.add(filter);
        options.add(0,"");
        String[] labels=options.toArray(new String[0]);labels[0]="全部视频";
        for(int i=1;i<labels.length;i++)labels[i]="#"+labels[i];
        Sheet dialog=new Sheet(this,"按标签筛选");
        for(int i=0;i<labels.length;i++){
            final String value=options.get(i);
            int number=tagged(tree,tags,value).size();
            TextView row=dialog.row(labels[i],()->{
                filter=value;
                prefs.edit().putString("filter:"+root,filter).apply();
                if(active() && query.isEmpty())prefs.edit().putString("playingTag:"+root,filter)
                        .remove("playingQuery:"+root).apply();
                collapsed.clear();applyQueue();list.setSelection(0);
            });
            if(value.equals(filter)){shape(row,TINT,13);row.setTextColor(ACCENT);}
            LinearLayout line=box(this,false);dialog.content.removeView(row);weight(line,row);
            line.addView(label(this,number+" 集",13,MUTED,false));dialog.content.addView(line);
        }
        dialog.show();
    }
    private void rebuild(){
        visible.clear();
        String skip=null;
        for(Node n:filtered()?queue:tree){
            if(flat){if(!n.folder)visible.add(n);continue;}
            if(skip!=null && inside(n.path,skip))continue;
            skip=null;visible.add(n);
            if(n.folder && collapsed.contains(n.path))skip=n.path;
        }
        if(selecting)updateSelection();else rows.notifyDataSetChanged();
        stats();
    }
    private boolean active(){return service!=null && service.current()!=null && service.root.equals(root);}
    private void resumeRecent(){
        if(filtered()){start(0);return;}
        if(active()){
            if(!service.wantsPlay)service.play();
            collapsed.clear();rebuild();locate();
        }else start(recent(queue,history));
    }
    private void start(int index){
        if(service==null || index<0 || index>=queue.size())return;
        hideKeyboard();
        prefs.edit().putString("query:"+root,query).putString("playingQuery:"+root,query)
                .putString("playingTag:"+root,filter).apply();
        service.select(root,queue,index);
    }
    private void stats(){
        if(root.isEmpty())return;
        Course c=new Course(tree,history);
        coursePercent.setText(c.percent()+"%");
        coursePercent.setContentDescription("整课 "+c.percent()+"%    "+c.done+" / "+c.total+" 集");
        LinearLayout.LayoutParams progress=(LinearLayout.LayoutParams)courseBar.getLayoutParams();
        float amount=c.total==0?0:1000f*c.done/c.total;
        if(progress.weight!=amount){progress.weight=amount;courseBar.setLayoutParams(progress);}
        String text="共 "+c.total+" 集 · 已看完 "+c.done+" 集";
        if(root.equals(busy))text="正在扫描目录…";
        else if(queue.isEmpty())text=filtered()?"没有匹配的视频":"未找到视频，请检查目录";
        else if(filtered())text+=(filter.isEmpty()?"\n":"\n#"+filter+" · ")+"找到 "+queue.size()+" 集";
        summary.setText(text);
        summary.setContentDescription(text+"，在看 "+c.part+" 集，未看 "+c.remaining()+" 集");
        resume.setEnabled(!queue.isEmpty());resume.setAlpha(queue.isEmpty()?.5f:1f);
        resume.setText(!active() && !filtered() && c.done+c.part>0?"继续学习":"按序播放");
    }
    private void reset(String path,String name){
        final String key=root;
        Sheet dialog=new Sheet(this,path.isEmpty()?"重置整门课程":"重置文件夹及子目录");
        dialog.note("「"+name+"」包含筛选隐藏的分集。仅清除勾选项，视频文件保留。");
        CheckBox progress=dialog.check("播放进度",false);
        dialog.note("包括断点、观看时间和完成标记，整课百分比将重新计算。");
        CheckBox count=dialog.check("观看次数",false),labels=dialog.check("标签",false);
        TextView submit=dialog.primary("确认重置",true,()->{
            if(!key.equals(root))return;
            boolean p=progress.isChecked(),n=count.isChecked(),t=labels.isChecked();
            if(active() && inside(service.current().path,path)){
                if(p)service.stopPlayback();else if(n)service.watch.plays=0;
            }
            if(p && key.equals(prefs.getString("recentRoot",""))){
                String last=prefs.getString("recentId","");
                for(Node video:tree)if(video.id.equals(last) && inside(video.path,path))
                    prefs.edit().remove("recentRoot").remove("recentId").apply();
            }
            db.reset(key,path,p,n,t);
            if(t){
                tags=db.tags(root);
                Set<String> available=availableTags();
                if(!available.contains(filter)){filter="";prefs.edit().remove("filter:"+key).apply();}
                if(!available.contains(prefs.getString("playingTag:"+key,"")))
                    prefs.edit().remove("playingTag:"+key).apply();
            }
            load();dialog.dismiss();toast("已重置选中项目");
        });
        submit.setEnabled(false);submit.setAlpha(.45f);
        for(CheckBox box:new CheckBox[]{progress,count,labels})box.setOnCheckedChangeListener((v,on)->{
            boolean enabled=progress.isChecked() || count.isChecked() || labels.isChecked();
            submit.setEnabled(enabled);submit.setAlpha(enabled?1f:.45f);
        });
        dialog.show();
    }
    private void locate(){
        if(!active())return;
        for(int i=0;i<visible.size();i++)if(visible.get(i).id.equals(service.current().id)){
            list.setSelectionFromTop(i,0);break;
        }
    }
    private void onPlayback(){
        boolean exists=service!=null && service.current()!=null;
        if(full && !exists)full(false);
        boolean typing=searching && Build.VERSION.SDK_INT>=30 && page.getRootWindowInsets()!=null
                && page.getRootWindowInsets().isVisible(WindowInsets.Type.ime());
        panel.setVisibility(active() && !typing?View.VISIBLE:View.GONE);
        updateBanner();
        if(active()){
            sizePanel();panel.refresh();
            if(active() && service.watch!=null && service.watch.last>0)
                history.put(service.current().id,service.watch);
        }
        String id=exists?service.current().id:"";
        boolean switched=!lastId.equals(id);
        if(switched && !root.isEmpty()){
            history.clear();history.putAll(db.history(root));
        }
        lastId=id;
        if(!root.isEmpty()){
            stats();rows.notifyDataSetChanged();
            if(switched && active() && !selecting && (!searching || service.isQueue(queue)))locate();
        }else if(switched || (exists && !service.wantsPlay))showCards();
    }
    private void sizePanel(){
        android.util.DisplayMetrics metrics=getResources().getDisplayMetrics();
        float ratio=service!=null && service.width>0 && service.height>0?
                service.height/(float)service.width:9/16f;
        int videoHeight=Math.max(dp(this,138),Math.round(metrics.widthPixels*ratio));
        int height=full?-1:Math.min(videoHeight+dp(this,52),Math.round(metrics.heightPixels*.39f));
        if(panel.getLayoutParams().height!=height)panel.setLayoutParams(new LinearLayout.LayoutParams(-1,height));
    }
    public void onConfigurationChanged(Configuration newConfig){super.onConfigurationChanged(newConfig);sizePanel();}
    private int systemBars(){return night?0:View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;}
    private void applySystemTheme(){
        getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(BG));
        getWindow().getDecorView().setSystemUiVisibility(systemBars());
        getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
    }
    void full(boolean on){
        if(!on)panel.restoreBrightness();
        full=on;
        panel.layoutControls();
        int visibility=on?View.GONE:View.VISIBLE;
        top.setVisibility(visibility);
        tab.setVisibility(root.isEmpty()?View.GONE:visibility);
        playlist.setVisibility(root.isEmpty()?View.GONE:visibility);
        homeScroll.setVisibility(root.isEmpty()?visibility:View.GONE);
        getWindow().getDecorView().setSystemUiVisibility(on?
                View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY:
                systemBars());
        page.setBackgroundColor(on?Color.BLACK:BG);
        page.requestApplyInsets();sizePanel();panel.refresh();panel.reveal();
        setRequestedOrientation(on?ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE:ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
    }
    public void onBackPressed(){
        if(settingsPage!=null)closeSettings();
        else if(full)full(false);
        else if(selecting)endSelection();
        else if(searching)exitSearch();
        else if(!root.isEmpty())library();
        else super.onBackPressed();
    }
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    private View space(int height){
        Space gap=new Space(this);
        gap.setLayoutParams(new LinearLayout.LayoutParams(-1,dp(this,height)));
        return gap;
    }
    private ProgressBar meter(long value,long total){
        ProgressBar b=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
        b.setProgressTintList(android.content.res.ColorStateList.valueOf(ACCENT));
        b.setMax(1000);b.setProgress(total<=0?0:(int)(value*1000/total));return b;
    }
    private String details(Watch w){
        String count="   ·   完播 "+(w==null?0:w.plays)+" 次";
        if(w!=null && w.last==0 && w.done)return "已看完（手动标记）"+count;
        if(w==null || w.last==0)return (w!=null && w.plays>0?"无进度"+count:"未观看");
        return (w.done?"已看完":"观看中")+count+"    "+clock(w.position)+" / "+clock(w.duration)+
                "\n最近 "+date(w.last)+"   累计 "+clock(w.spent);
    }
    private String compact(Watch w){
        if(w==null)return "未观看";
        if(w.last==0 && w.done)return "已看完 · 手动标记";
        if(w.last==0)return w.plays>0?"无进度 · 完播 "+w.plays+" 次":"未观看";
        if(w.done)return "已看完 · "+w.plays+" 次"+(w.start()>0?" · 复习至 "+clock(w.position):"");
        return "已看 "+clock(w.position);
    }
    private final BaseAdapter rows=new BaseAdapter(){
        public int getCount(){return visible.size();}
        public Node getItem(int pos){return visible.get(pos);}
        public long getItemId(int pos){return pos;}
        public View getView(int pos,View old,ViewGroup parent){
            Node n=visible.get(pos);
            LinearLayout wrapper=box(MainActivity.this,true);
            int depth=n.path.length()-n.path.replace("/","").length();
            int indent=flat || filtered()?0:dp(MainActivity.this,Math.min(5,depth)*7);
            wrapper.setPadding(indent,dp(MainActivity.this,1),0,dp(MainActivity.this,1));
            boolean selected=active() && n.id.equals(service.current().id);
            LinearLayout body=box(MainActivity.this,true);pad(body,12,n.folder?4:10);
            boolean checked=selecting && checkedIds.contains(n.id);
            shape(body,(selecting?checked:selected)?TINT:n.folder?SOFT:BG,16);
            wrapper.addView(body,new LinearLayout.LayoutParams(-1,-2));
            LinearLayout line=box(MainActivity.this,false);body.addView(line);
            if(n.folder){
                int total=0,done=0,picked=0;
                for(Node child:queue)if(inside(child.path,n.path)){
                    total++;Watch w=history.get(child.id);if(w!=null && w.done)done++;
                    if(checkedIds.contains(child.id))picked++;
                }
                line.addView(label(MainActivity.this,collapsed.contains(n.path)?"▸  ":"▾  ",17,ACCENT,true));
                TextView name=label(MainActivity.this,n.name,15,INK,true);single(name);weight(line,name);
                line.addView(label(MainActivity.this,"  "+(selecting?picked:done)+" / "+total,13,MUTED,true));
                if(selecting){
                    TextView group=button(MainActivity.this,total>0 && picked==total?"取消":"全选",()->toggleSelection(n));
                    group.setFocusable(false);group.setEnabled(total>0);
                    group.setContentDescription(group.getText()+"文件夹 "+n.name);line.addView(group);
                }else{
                    TextView more=button(MainActivity.this,"⋮",()->reset(n.path,n.name));
                    more.setTextSize(20);more.setMinWidth(dp(MainActivity.this,40));more.setMinHeight(dp(MainActivity.this,30));
                    more.setFocusable(false);more.setContentDescription("重置文件夹 "+n.name);line.addView(more);
                }
            }else{
                Watch w=history.get(n.id);
                int number=queue.indexOf(n)+1;
                TextView num=label(MainActivity.this,selected?"":(number<10?"0":"")+number,
                        number>999?10:13,MUTED,true);
                num.setGravity(Gravity.CENTER);shape(num,selected?PRIMARY:SOFT,12);
                int edge=dp(MainActivity.this,34);
                if(selected){
                    int symbol=service.playing()?R.drawable.pause:R.drawable.ic_outline_play;
                    num.setCompoundDrawables(glyph(MainActivity.this,symbol,WHITE,17),null,null,null);
                    num.setPadding(dp(MainActivity.this,8),0,0,0);
                }
                line.addView(num,new LinearLayout.LayoutParams(edge,edge));
                LinearLayout info=box(MainActivity.this,true);
                info.setPadding(dp(MainActivity.this,12),0,dp(MainActivity.this,4),0);
                weight(line,info);
                TextView name=label(MainActivity.this,n.name,15,INK,true);
                name.setText(highlight(query.isEmpty()?episodeTitle(n.name,number):n.name));
                name.setContentDescription(n.name);name.setMaxLines(2);
                name.setEllipsize(android.text.TextUtils.TruncateAt.END);info.addView(name);
                String parentPath=depth>0?n.path.substring(0,n.path.lastIndexOf('/')):"";
                String extra=flat || filtered()?parentPath:"";
                String sub=(extra.isEmpty()?"":extra+" · ")+compact(w);
                TextView detail=label(MainActivity.this,"",12,selected?ACCENT:MUTED,false);
                detail.setText(highlight(sub));detail.setPadding(0,dp(MainActivity.this,4),0,0);
                detail.setMaxLines(2);detail.setEllipsize(android.text.TextUtils.TruncateAt.END);
                info.addView(detail);
                if(tags.containsKey(n.id)){
                    TextView badges=label(MainActivity.this,"#"+String.join("   #",tags.get(n.id)),12,ACCENT,true);
                    single(badges);info.addView(badges);
                }
                if(selecting){
                    CheckBox check=new CheckBox(MainActivity.this);
                    check.setContentDescription("选择 "+n.name);
                    check.setButtonTintList(android.content.res.ColorStateList.valueOf(checked?ACCENT:MUTED));
                    check.setChecked(checked);check.setFocusable(false);
                    check.setOnClickListener(v->toggleSelection(n));
                    check.setMinWidth(dp(MainActivity.this,40));check.setMinHeight(dp(MainActivity.this,44));
                    line.addView(check);
                    return wrapper;
                }
                TextView end=button(MainActivity.this,"",()->editTags(n));
                end.setContentDescription("编辑标签 "+n.name);end.setFocusable(false);
                end.setTooltipText("编辑标签");end.setMinHeight(dp(MainActivity.this,44));
                if(selected && !service.ended){
                    end.setText(service.wantsPlay?"播放中":"已暂停");
                    end.setTextSize(11);pad(end,7,4);shape(end,BG,8);
                    end.setBackground(new android.graphics.drawable.InsetDrawable(end.getBackground(),
                            0,dp(MainActivity.this,10),0,dp(MainActivity.this,10)));
                }else if(w!=null && w.done){
                    end.setCompoundDrawables(colorDot(MainActivity.this,PRIMARY,true,24),null,null,null);
                    pad(end,10,0);
                    if(Build.VERSION.SDK_INT>=30)end.setStateDescription("已看完");
                }else{
                    end.setCompoundDrawables(glyph(MainActivity.this,R.drawable.ic_tag,MUTED,17),null,null,null);
                    pad(end,12,0);end.setAlpha(.68f);
                }
                line.addView(end);
            }
            return wrapper;
        }
    };
}
