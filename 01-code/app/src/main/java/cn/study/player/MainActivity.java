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
    private LinearLayout page,top,tab,home,banner;
    private ScrollView homeScroll;
    private ListView list;
    private FrameLayout playlist;
    private TextView summary,resume,mode,filterButton,bannerTitle,bannerStatus,searchText;
    private LinearLayout searchRow;
    private PlayerPanel panel;
    private boolean flat,initial,foreground;
    boolean full;
    Playback service;
    private final ServiceConnection connection=new ServiceConnection(){
        public void onServiceConnected(ComponentName name,IBinder binder){
            service=((Playback.Link)binder).service();
            service.changed=MainActivity.this::onPlayback;
            if(panel.video.getHolder().getSurface().isValid())service.attach(panel.video.getHolder());
            if(service.current()!=null)open(service.root,true);
            else if(initial && prefs.getBoolean("resume",true))restore();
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
        db=Store.get(this);prefs=getSharedPreferences("options",0);
        initial=state==null;
        page=box(this,true);page.setGravity(Gravity.TOP);page.setBackgroundColor(BG);
        page.setOnApplyWindowInsetsListener((v,i)->{
            if(full)v.setPadding(0,0,0,0);
            else v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),
                    i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());
            return i;
        });
        if(Build.VERSION.SDK_INT>=30)getWindow().setDecorFitsSystemWindows(false);
        top=box(this,false);pad(top,10,5);page.addView(top,new LinearLayout.LayoutParams(-1,dp(this,58)));
        setupBanner();
        panel=new PlayerPanel(this);panel.setVisibility(View.GONE);page.addView(panel,new LinearLayout.LayoutParams(-1,0));
        tab=box(this,false);page.addView(tab);
        homeScroll=new ScrollView(this);home=box(this,true);home.setGravity(Gravity.TOP);pad(home,17,8);
        homeScroll.addView(home);page.addView(homeScroll,new LinearLayout.LayoutParams(-1,0,1));
        list=new ListView(this);list.setDivider(null);list.setAdapter(rows);
        list.setPadding(dp(this,12),0,dp(this,23),dp(this,36));list.setClipToPadding(false);
        list.setOnItemClickListener((p,v,i,id)->{
            Node item=visible.get(i);
            if(item.folder){
                if(!collapsed.add(item.path))collapsed.remove(item.path);
                rebuild();
            }else if(active() && service.current().id.equals(item.id))service.toggle();
            else start(queue.indexOf(item));
        });
        list.setOnItemLongClickListener((p,v,i,id)->{
            Node item=visible.get(i);
            if(item.folder)reset(item.path,item.name);
            else new AlertDialog.Builder(this).setTitle(item.name).setMessage(item.path+"\n\n"+details(history.get(item.id)))
                    .setNeutralButton("编辑标签",(d,k)->editTags(item))
                    .setPositiveButton("播放",(d,k)->start(queue.indexOf(item))).setNegativeButton("关闭",null).show();
            return true;
        });
        playlist=new FrameLayout(this);
        playlist.addView(list,new FrameLayout.LayoutParams(-1,-1));
        playlist.addView(new PlaylistRail(this,list),new FrameLayout.LayoutParams(dp(this,24),-1,Gravity.END));
        page.addView(playlist,new LinearLayout.LayoutParams(-1,0,1));
        setContentView(page);
        roots=db.roots();
        String saved=state==null?"":state.getString("root","");
        if(roots.containsKey(saved))open(saved,true);else library();
        bindService(new Intent(this,Playback.class),connection,BIND_AUTO_CREATE);
    }
    public void onNewIntent(Intent i){
        super.onNewIntent(i);
        if("show".equals(i.getAction()) && service!=null && service.current()!=null)open(service.root,false);
    }
    public void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putString("root",root);}
    public void onStart(){super.onStart();foreground=true;handler.post(tick);onPlayback();}
    public void onStop(){
        foreground=false;handler.removeCallbacks(tick);
        panel.endHold();
        if(service!=null && !isChangingConfigurations() && !prefs.getBoolean("background",true))service.pause();
        super.onStop();
    }
    public void onDestroy(){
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
    private void title(String s){
        TextView t=label(this,s,21,INK,true);single(t);pad(t,6,0);weight(top,t);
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
        bannerStatus=label(this,"",12,0xffa5ecce,true);single(bannerStatus);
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
        root="";top.removeAllViews();tab.setVisibility(View.GONE);
        playlist.setVisibility(View.GONE);homeScroll.setVisibility(View.VISIBLE);
        title("我的课程");top.addView(button(this,"设置",this::settings));
        top.addView(button(this,"＋ 添加目录",this::pick));
        roots=db.roots();showCards();onPlayback();
    }
    private void showCards(){
        home.removeAllViews();
        if(roots.isEmpty()){
            LinearLayout hero=box(this,true);shape(hero,DEEP,24);pad(hero,24,30);
            hero.addView(label(this,getString(R.string.app_name)+"   /   离线学习",14,0xffa5ecce,true));
            TextView lead=label(this,"从一个目录开始学习",23,WHITE,true);pad(lead,0,20);hero.addView(lead);
            TextView explain=label(this,"保留原来的文件夹结构，按文件名连续播放。每个视频都能接着上次的位置看。",15,0xffd7ece7,false);
            explain.setLineSpacing(dp(this,4),1);hero.addView(explain);
            hero.addView(space(26));
            TextView choose=button(this,busy.isEmpty()?"选择课程目录":"正在扫描…",this::pick);
            shape(choose,0xffadf3d2,13);choose.setTextColor(DEEP);hero.addView(choose,new LinearLayout.LayoutParams(-1,dp(this,50)));
            home.addView(hero);
            TextView hint=label(this,"只读取你选中的目录和向下 5 层子目录。视频和学习记录都留在本机。",14,MUTED,false);
            pad(hint,7,18);home.addView(hint);credit();return;
        }
        home.addView(label(this,"播放列表  ·  "+roots.size(),14,MUTED,true));home.addView(space(10));
        for(Map.Entry<String,String> en:roots.entrySet()){
            String key=en.getKey();
            List<Node> videos=videos(db.tree(key));Map<String,Watch> hist=db.history(key);
            int done=0,part=0;long latest=0;String recent="";
            for(Node n:videos){
                Watch w=hist.get(n.id);
                if(w==null || w.last==0)continue;
                if(w.done)done++;else part++;
                if(w.last>latest){latest=w.last;recent=n.name;}
            }
            LinearLayout card=box(this,true);shape(card,WHITE,18);pad(card,16,14);
            LinearLayout header=box(this,false);
            TextView name=label(this,en.getValue(),19,INK,true);single(name);weight(header,name);
            header.addView(button(this,"管理",()->manage(key)));card.addView(header);
            card.addView(label(this,videos.size()+" 集   ·   看完 "+done+"   ·   在看 "+part+"   ·   未看 "+(videos.size()-part-done),14,MUTED,false));
            card.addView(space(9));card.addView(meter(done,videos.size()),new LinearLayout.LayoutParams(-1,dp(this,5)));
            if(latest>0){
                TextView last=label(this,"最近 "+date(latest)+"   "+recent,13,MUTED,false);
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
        new AlertDialog.Builder(this).setTitle(roots.get(key)).setItems(new String[]{"打开播放列表","移出课程库"},(d,i)->{
            if(i==0){open(key,true);return;}
            new AlertDialog.Builder(this).setMessage("只移出播放列表，保留视频和学习记录。")
                    .setPositiveButton("移出",(x,y)->{
                        if(key.equals(busy)){toast("请等待扫描完成");return;}
                        if(service!=null && key.equals(service.root))service.stopPlayback();
                        db.forget(key);
                        try{getContentResolver().releasePersistableUriPermission(Uri.parse(key),Intent.FLAG_GRANT_READ_URI_PERMISSION);}
                        catch(SecurityException ignored){}
                        library();
                    }).setNegativeButton("取消",null).show();
        }).show();
    }
    private void settings(){
        String[] keys={"auto","background","resume"};
        boolean[] checked=new boolean[3];
        for(int i=0;i<3;i++)checked[i]=prefs.getBoolean(keys[i],true);
        new AlertDialog.Builder(this).setTitle("播放设置").setMultiChoiceItems(
                new String[]{"自动连播下一集","后台与锁屏播放","启动时续播上次视频"},checked,
                (d,i,on)->prefs.edit().putBoolean(keys[i],on).apply())
                .setPositiveButton("完成",null).show();
    }
    private void pick(){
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
                    toast("无法完整读取，请重新添加目录授权。已保留原有记录。");
                    if(root.isEmpty())showCards();else stats();
                    return;
                }
                roots=db.roots();
                if(enter)open(key,false);
                else if(root.equals(key))load();
                else if(root.isEmpty())showCards();
            });
        });
    }
    private void open(String key,boolean scan){
        if(!roots.containsKey(key))return;
        filter=prefs.getString("filter:"+key,"");
        query=prefs.getString("query:"+key,"");
        root=key;collapsed.clear();top.removeAllViews();
        top.addView(button(this,"‹ 返回",this::library));title(roots.get(key));
        top.addView(button(this,"搜索",this::searchDialog));
        top.addView(button(this,"刷新",()->refresh(root,false)));
        top.addView(button(this,"设置",this::settings));
        homeScroll.setVisibility(View.GONE);
        playlist.setVisibility(View.VISIBLE);tab.setVisibility(View.VISIBLE);
        tab.removeAllViews();tab.setOrientation(LinearLayout.VERTICAL);pad(tab,15,1);
        LinearLayout line=box(this,false);
        resume=button(this,"开始播放",this::resumeRecent);
        shape(resume,TEAL,14);resume.setTextColor(WHITE);weight(line,resume);
        mode=button(this,"看全部",()->{});
        mode.setText(flat?"看目录":"看全部");
        mode.setOnClickListener(v->{flat=!flat;mode.setText(flat?"看目录":"看全部");rebuild();locate();});
        line.addView(mode);
        filterButton=button(this,"标签筛选",this::chooseFilter);
        line.addView(filterButton);
        line.addView(button(this,"重置",()->reset("",roots.get(root))));
        tab.addView(line);
        searchRow=box(this,false);tab.addView(searchRow);
        searchText=button(this,"",this::searchDialog);single(searchText);
        searchText.setGravity(Gravity.CENTER_VERTICAL);weight(searchRow,searchText);
        searchRow.addView(button(this,"清除搜索",()->setQuery("")));
        summary=label(this,"",13,MUTED,false);pad(summary,1,9);tab.addView(summary);
        load();list.setSelection(0);onPlayback();
        if(scan)refresh(root,false);
    }
    private void load(){
        tree=db.tree(root);tags=db.tags(root);
        history.clear();history.putAll(db.history(root));
        applyQueue();
    }
    private void applyQueue(){
        queue=tagged(tree,tags,filter);
        if(!query.isEmpty())queue=search(queue,query);
        if(service!=null)service.replaceQueue(root,queue);
        mode.setVisibility(filtered()?View.GONE:View.VISIBLE);
        searchRow.setVisibility(query.isEmpty()?View.GONE:View.VISIBLE);
        searchText.setText("搜索  "+query);
        filterButton.setText(filter.isEmpty()?"标签筛选":"切换标签");
        rebuild();
        if(active())panel.refresh();
    }
    private boolean filtered(){return !query.isEmpty() || !filter.isEmpty();}
    private void setQuery(String raw){
        query=normalizeQuery(raw);
        prefs.edit().putString("query:"+root,query).apply();
        collapsed.clear();applyQueue();list.setSelection(0);
    }
    private void searchDialog(){
        LinearLayout content=box(this,true);pad(content,20,8);
        EditText field=new EditText(this);
        field.setContentDescription("搜索关键词");field.setHint("多个关键词用空格分隔");
        field.setSingleLine(true);field.setText(query);field.selectAll();
        field.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        content.addView(field,new LinearLayout.LayoutParams(-1,-2));
        content.addView(label(this,"在当前课程的文件名和子目录中查找，同时匹配所有关键词。",13,MUTED,false));
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("搜索视频").setView(content)
                .setPositiveButton("搜索",(d,i)->setQuery(field.getText().toString()))
                .setNegativeButton("取消",null).create();
        field.setOnEditorActionListener((v,action,event)->{
            if(action!=android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH)return false;
            setQuery(field.getText().toString());dialog.dismiss();return true;
        });
        field.requestFocus();
        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
        dialog.show();
    }
    private Set<String> availableTags(){
        Set<String> result=new TreeSet<>();
        for(Node n:tree)if(tags.containsKey(n.id))result.addAll(tags.get(n.id));
        return result;
    }
    private void editTags(Node n){
        Set<String> chosen=new LinkedHashSet<>(tags.getOrDefault(n.id,Collections.emptySet()));
        Set<String> options=new LinkedHashSet<>(Arrays.asList("重点","复习","收藏"));
        options.addAll(availableTags());
        LinearLayout content=box(this,true);pad(content,20,10);
        TextView title=label(this,n.name,14,MUTED,false);single(title);content.addView(title);
        EditText custom=new EditText(this);
        custom.setContentDescription("新标签");custom.setHint("新标签（选填，最多 20 字）");
        custom.setSingleLine(true);
        content.addView(custom,new LinearLayout.LayoutParams(-1,-2));
        for(String label:options){
            CheckBox option=new CheckBox(this);option.setText(label);option.setChecked(chosen.contains(label));
            option.setOnCheckedChangeListener((v,checked)->{
                if(checked)chosen.add(label);else chosen.remove(label);
            });
            content.addView(option,new LinearLayout.LayoutParams(-1,-2));
        }
        ScrollView scroll=new ScrollView(this);scroll.addView(content);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("视频标签").setView(scroll)
                .setPositiveButton("保存",null).setNegativeButton("取消",null).show();
        dialog.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(v->{
            String added=custom.getText().toString().trim();
            if(added.codePointCount(0,added.length())>20){
                custom.setError("标签最多 20 字");return;
            }
            if(!added.isEmpty())chosen.add(added);
            db.setTags(root,n.id,chosen);
            if(chosen.isEmpty())tags.remove(n.id);else tags.put(n.id,chosen);
            applyQueue();dialog.dismiss();
        });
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
        new AlertDialog.Builder(this).setTitle("按标签筛选")
                .setSingleChoiceItems(labels,options.indexOf(filter),(dialog,i)->{
                    filter=options.get(i);
                    prefs.edit().putString("filter:"+root,filter).apply();
                    collapsed.clear();applyQueue();list.setSelection(0);dialog.dismiss();
                }).setNegativeButton("取消",null).show();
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
        rows.notifyDataSetChanged();stats();
    }
    private boolean active(){return service!=null && service.current()!=null && service.root.equals(root);}
    private int recent(){
        int at=0;long when=0;
        for(int i=0;i<queue.size();i++){
            Watch w=history.get(queue.get(i).id);
            if(w!=null && w.last>when){when=w.last;at=i;}
        }
        if(!queue.isEmpty()){
            Watch w=history.get(queue.get(at).id);
            if(w!=null && w.done && w.start()==0 && at+1<queue.size())at++;
        }
        return at;
    }
    private void resumeRecent(){
        if(filtered()){start(0);return;}
        if(active()){
            if(!service.wantsPlay)service.play();
            collapsed.clear();rebuild();locate();
        }else start(recent());
    }
    private void start(int index){
        if(service==null || index<0 || index>=queue.size())return;
        service.select(root,queue,index);
    }
    private void stats(){
        if(root.isEmpty())return;
        int done=0,part=0;
        for(Node n:queue){
            Watch w=history.get(n.id);
            if(w!=null && w.last>0){if(w.done)done++;else part++;}
        }
        String prefix=filter.isEmpty()?"":"#"+filter+"   ·   ";
        String empty=!query.isEmpty()?"没有匹配的视频，请修改关键词或筛选条件":filter.isEmpty()?"未找到视频，请检查目录或刷新":"暂无匹配视频，请切换标签";
        summary.setText(prefix+(root.equals(busy)?"正在扫描目录…":queue.isEmpty()?empty:
                queue.size()+" 集    已看完 "+done+"    在看 "+part+"    未看 "+(queue.size()-part-done)));
        resume.setEnabled(!queue.isEmpty());
        resume.setText(filtered()?"按序播放":active()?(service.wantsPlay?"定位当前视频":"继续播放"):done+part==0?"开始播放":"继续学习");
    }
    private void reset(String path,String name){
        final String key=root;
        boolean[] selected=new boolean[3];
        String scope=path.isEmpty()?"整门课程":"文件夹及子目录";
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("重置"+scope+"「"+name+"」")
                .setMultiChoiceItems(new String[]{"播放进度","观看次数","标签"},selected,(d,i,on)->{
                    selected[i]=on;
                    ((AlertDialog)d).getButton(DialogInterface.BUTTON_POSITIVE)
                            .setEnabled(selected[0] || selected[1] || selected[2]);
                })
                .setNegativeButton("取消",null).setPositiveButton("确认重置",(d,i)->{
                    if(!key.equals(root))return;
                    if(active() && inside(service.current().path,path)){
                        if(selected[0])service.stopPlayback();
                        else if(selected[1])service.watch.plays=0;
                    }
                    if(selected[0] && key.equals(prefs.getString("recentRoot",""))){
                        String last=prefs.getString("recentId","");
                        for(Node n:tree)if(n.id.equals(last) && inside(n.path,path))
                            prefs.edit().remove("recentRoot").remove("recentId").apply();
                    }
                    db.reset(key,path,selected[0],selected[1],selected[2]);
                    if(selected[2] && !filter.isEmpty() && path.isEmpty()){
                        filter="";
                        prefs.edit().remove("filter:"+key).apply();
                    }
                    load();toast("已重置选中项目");
                }).show();
        dialog.getButton(DialogInterface.BUTTON_POSITIVE).setEnabled(false);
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
        panel.setVisibility(active()?View.VISIBLE:View.GONE);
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
            if(switched && active())locate();
        }else if(switched || (exists && !service.wantsPlay))showCards();
    }
    private void sizePanel(){
        int height=full?-1:Math.min(dp(this,300),Math.round(getResources().getDisplayMetrics().heightPixels*.36f));
        if(panel.getLayoutParams().height!=height)panel.setLayoutParams(new LinearLayout.LayoutParams(-1,height));
    }
    public void onConfigurationChanged(Configuration newConfig){super.onConfigurationChanged(newConfig);sizePanel();panel.fit();}
    void full(boolean on){
        if(!on)panel.restoreBrightness();
        full=on;
        int visibility=on?View.GONE:View.VISIBLE;
        top.setVisibility(visibility);
        tab.setVisibility(root.isEmpty()?View.GONE:visibility);
        playlist.setVisibility(root.isEmpty()?View.GONE:visibility);
        homeScroll.setVisibility(root.isEmpty()?visibility:View.GONE);
        getWindow().getDecorView().setSystemUiVisibility(on?
                View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY:
                View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        page.setBackgroundColor(on?Color.BLACK:BG);
        page.requestApplyInsets();sizePanel();panel.refresh();panel.reveal();
        setRequestedOrientation(on?ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE:ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
    }
    public void onBackPressed(){
        if(full)full(false);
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
        b.setMax(1000);b.setProgress(total<=0?0:(int)(value*1000/total));return b;
    }
    private String details(Watch w){
        String count="   ·   观看 "+(w==null?0:w.plays)+" 次";
        if(w==null || w.last==0)return (w!=null && w.plays>0?"无进度":"未观看")+count;
        return (w.done?"已看完":"观看中")+count+"    "+clock(w.position)+" / "+clock(w.duration)+
                "\n最近 "+date(w.last)+"   累计 "+clock(w.spent);
    }
    private final BaseAdapter rows=new BaseAdapter(){
        public int getCount(){return visible.size();}
        public Node getItem(int pos){return visible.get(pos);}
        public long getItemId(int pos){return pos;}
        public View getView(int pos,View old,ViewGroup parent){
            Node n=visible.get(pos);
            LinearLayout wrapper=box(MainActivity.this,true);pad(wrapper,0,3);
            int depth=n.path.length()-n.path.replace("/","").length();
            int indent=flat || filtered()?0:dp(MainActivity.this,Math.min(5,depth)*7);
            wrapper.setPadding(indent,dp(MainActivity.this,3),0,dp(MainActivity.this,3));
            boolean selected=active() && n.id.equals(service.current().id);
            LinearLayout body=box(MainActivity.this,true);pad(body,13,11);
            shape(body,selected?MINT:n.folder?0xffe5edee:WHITE,13);
            wrapper.addView(body,new LinearLayout.LayoutParams(-1,-2));
            LinearLayout line=box(MainActivity.this,false);body.addView(line);
            if(n.folder){
                int total=0,done=0;
                for(Node child:queue)if(inside(child.path,n.path)){
                    total++;Watch w=history.get(child.id);if(w!=null && w.done)done++;
                }
                line.addView(label(MainActivity.this,collapsed.contains(n.path)?"▸  ":"▾  ",17,TEAL,true));
                TextView name=label(MainActivity.this,n.name,15,INK,true);single(name);weight(line,name);
                line.addView(label(MainActivity.this,"  "+done+" / "+total,13,MUTED,true));
                TextView more=button(MainActivity.this,"⋮",()->reset(n.path,n.name));
                more.setTextSize(20);more.setMinWidth(dp(MainActivity.this,40));more.setMinHeight(dp(MainActivity.this,30));
                more.setFocusable(false);more.setContentDescription("重置文件夹 "+n.name);line.addView(more);
            }else{
                Watch w=history.get(n.id);
                String mark=selected?"▶":w!=null && w.done?"✓":String.valueOf(queue.indexOf(n)+1);
                TextView num=label(MainActivity.this,mark,13,TEAL,true);
                num.setMinWidth(dp(MainActivity.this,32));line.addView(num);
                TextView name=label(MainActivity.this,n.name,16,selected?TEAL:INK,true);
                name.setMaxLines(2);name.setEllipsize(android.text.TextUtils.TruncateAt.END);weight(line,name);
                TextView tag=button(MainActivity.this,"标签",()->editTags(n));
                tag.setMinHeight(dp(MainActivity.this,34));tag.setTextSize(13);
                tag.setFocusable(false);tag.setContentDescription("编辑标签 "+n.name);
                line.addView(tag);
                if(tags.containsKey(n.id)){
                    TextView badges=label(MainActivity.this,"#"+String.join("   #",tags.get(n.id)),13,TEAL,true);
                    badges.setPadding(0,dp(MainActivity.this,3),0,0);body.addView(badges);
                }
                if((flat || filtered()) && depth>0){
                    TextView path=label(MainActivity.this,n.path.substring(0,n.path.lastIndexOf('/')),12,MUTED,false);
                    single(path);body.addView(path);
                }
                TextView detail=label(MainActivity.this,details(w),12,w!=null && w.done?TEAL:MUTED,false);
                detail.setLineSpacing(dp(MainActivity.this,3),1);detail.setPadding(0,dp(MainActivity.this,5),0,0);
                body.addView(detail);
                if(w!=null && w.last>0){
                    body.addView(space(5));
                    body.addView(meter(w.position,w.duration),new LinearLayout.LayoutParams(-1,dp(MainActivity.this,5)));
                }
            }
            return wrapper;
        }
    };
}
