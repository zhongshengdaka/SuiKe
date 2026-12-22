package cn.study.player;

import android.app.*;
import android.content.*;
import android.media.*;
import android.media.session.*;
import android.net.Uri;
import android.os.*;
import android.view.SurfaceHolder;
import android.widget.Toast;
import java.util.*;
import static cn.study.player.Library.*;

public final class Playback extends Service {
    static final String CHANNEL="playback";
    final class Link extends Binder {Playback service(){return Playback.this;}}
    private final Handler handler=new Handler(Looper.getMainLooper());
    private Store db;
    private SharedPreferences prefs;
    private MediaSession session;
    private AudioManager audio;
    private AudioFocusRequest focus;
    private MediaPlayer player;
    private SurfaceHolder holder;
    private long started;
    private boolean resumeOnGain,foreground,bound;
    private final AudioAttributes attrs=new AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MOVIE).build();
    private final BroadcastReceiver unplug=new BroadcastReceiver(){
        public void onReceive(Context c,Intent i){pause();}
    };
    String root="";
    List<Node> queue=Collections.emptyList();
    int index=-1,width=0,height=0;
    Watch watch;
    boolean ready,wantsPlay,ended;
    Runnable changed;
    float speed;
    Node current(){return index<0?null:queue.get(index);}
    int position(){return ready?player.getCurrentPosition():watch==null?0:(int)watch.start();}
    int duration(){return ready?player.getDuration():0;}
    boolean playing(){return ready && player.isPlaying();}
    public IBinder onBind(Intent i){bound=true;return new Link();}
    public boolean onUnbind(Intent intent){
        bound=false;
        if(ended)stopPlayback();
        return true;
    }
    public void onRebind(Intent intent){bound=true;}
    public void onCreate(){
        super.onCreate();
        db=Store.get(this);
        prefs=getSharedPreferences("options",0);
        speed=prefs.getFloat("speed",1f);
        audio=getSystemService(AudioManager.class);
        focus=new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(attrs).setOnAudioFocusChangeListener(change->{
                    if(change==AudioManager.AUDIOFOCUS_GAIN){
                        if(resumeOnGain) play();
                    }else{
                        boolean temporary=change!=AudioManager.AUDIOFOCUS_LOSS && wantsPlay;
                        suspend(!temporary);
                        resumeOnGain=temporary;
                    }
                }).build();
        IntentFilter filter=new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY);
        if(Build.VERSION.SDK_INT>=33) registerReceiver(unplug,filter,RECEIVER_NOT_EXPORTED);
        else registerReceiver(unplug,filter);
        getSystemService(NotificationManager.class).createNotificationChannel(
                new NotificationChannel(CHANNEL,"课程播放",NotificationManager.IMPORTANCE_LOW));
        session=new MediaSession(this,"Lessons");
        session.setCallback(new MediaSession.Callback(){
            public void onPlay(){play();}
            public void onPause(){pause();}
            public void onSeekTo(long pos){seek((int)pos);}
            public void onSkipToPrevious(){step(-1);}
            public void onSkipToNext(){step(1);}
            public void onStop(){stopPlayback();}
        });
    }
    public int onStartCommand(Intent i,int flags,int startId){
        String action=i==null?null:i.getAction();
        if("toggle".equals(action))toggle();
        if("next".equals(action))step(1);
        if("prev".equals(action))step(-1);
        if("stop".equals(action))stopPlayback();
        if(current()==null) stopSelf();
        return START_NOT_STICKY;
    }
    void attach(SurfaceHolder surface){
        if(holder==surface)return;
        // Some devices restart at the preceding sync frame when a video surface returns.
        int exact=surface!=null && ready && !ended?position():0;
        holder=surface;
        if(player!=null)player.setDisplay(surface);
        if(exact>0)player.seekTo(exact,MediaPlayer.SEEK_CLOSEST);
    }
    void replaceQueue(String key,List<Node> items){
        if(!root.equals(key) || current()==null)return;
        String id=current().id;
        for(int i=0;i<items.size();i++)if(items.get(i).id.equals(id)){
            queue=items;index=i;return;
        }
        stopPlayback();
    }
    void select(String key,List<Node> items,int target){
        if(target<0 || target>=items.size())return;
        releasePlayer();
        root=key;queue=items;index=target;
        Node n=current();
        watch=db.history(key).getOrDefault(n.id,new Watch());
        ended=false;wantsPlay=true;
        if(!foreground){
            startService(new Intent(this,Playback.class));
            foreground=true;
        }
        session.setActive(true);
        publish();
        MediaPlayer p=new MediaPlayer();
        player=p;
        p.setAudioAttributes(attrs);
        p.setWakeMode(this,PowerManager.PARTIAL_WAKE_LOCK);
        p.setDisplay(holder);
        p.setOnVideoSizeChangedListener((mp,w,h)->{
            if(mp==player){width=w;height=h;notifyUi();}
        });
        p.setOnPreparedListener(mp->{
            if(mp!=player)return;
            ready=true;
            if(watch.start()>0)mp.seekTo(watch.start(),MediaPlayer.SEEK_CLOSEST);
            if(wantsPlay)play();else publish();
        });
        p.setOnErrorListener((mp,what,extra)->{
            if(mp==player)failure();
            return true;
        });
        p.setOnCompletionListener(mp->{
            if(mp!=player || !ready)return;
            checkpoint(true);
            ended=true;wantsPlay=false;
            int successor=next(queue,index,prefs.getBoolean("auto",true));
            if(releaseAtEnd(bound,successor))stopPlayback();
            else if(successor>=0)select(root,queue,successor);
            else {audio.abandonAudioFocusRequest(focus);publish();}
        });
        try{
            p.setDataSource(this, Uri.parse(n.id));
            p.prepareAsync();
        }catch(Exception e){failure();}
    }
    void step(int by){select(root,queue,index+by);}
    void toggle(){if(wantsPlay)pause();else play();}
    void play(){
        if(player==null)return;
        wantsPlay=true;resumeOnGain=false;
        if(!ready){publish();return;}
        if(playing())return;
        if(audio.requestAudioFocus(focus)!=AudioManager.AUDIOFOCUS_REQUEST_GRANTED){
            wantsPlay=false;publish();return;
        }
        if(ended)player.seekTo(0);
        ended=false;
        try{
            player.start();
            applySpeed();
            started=SystemClock.elapsedRealtime();
            prefs.edit().putString("recentRoot",root).putString("recentId",current().id).apply();
            handler.removeCallbacks(tick);
            handler.postDelayed(tick,2000);
            publish();
        }catch(IllegalStateException ex){failure();}
    }
    private void applySpeed(){
        try{player.setPlaybackParams(new PlaybackParams().setSpeed(speed).setPitch(1f));}
        catch(IllegalArgumentException | IllegalStateException e){
            speed=1f;
            Toast.makeText(this,"此设备不支持该倍速",Toast.LENGTH_SHORT).show();
        }
    }
    void speed(float value){
        speed=value;
        if(playing())applySpeed();
        prefs.edit().putFloat("speed",speed).apply();
        publish();
    }
    void seek(int ms){
        if(!ready)return;
        ended=false;
        player.setOnSeekCompleteListener(mp->{
            if(mp==player && ready){
                mp.setOnSeekCompleteListener(null);
                checkpoint(false);publish();
            }
        });
        player.seekTo(Math.max(0,Math.min(duration(),ms)),MediaPlayer.SEEK_CLOSEST);
    }
    void pause(){suspend(true);}
    private void suspend(boolean abandon){
        resumeOnGain=false;wantsPlay=false;
        if(playing())player.pause();
        if(started!=0)checkpoint(false);
        started=0;
        handler.removeCallbacks(tick);
        if(abandon)audio.abandonAudioFocusRequest(focus);
        publish();
    }
    private final Runnable tick=new Runnable(){
        public void run(){
            if(playing()){
                checkpoint(false);
                notifyUi();
                handler.postDelayed(this,2000);
            }
        }
    };
    private void checkpoint(boolean finished){
        if(!ready || ended)return;
        long now=SystemClock.elapsedRealtime();
        watch.save(position(),duration(),System.currentTimeMillis(),started==0?0:now-started,finished);
        started=finished || !wantsPlay?0:now;
        db.save(root,current(),watch);
    }
    private void releasePlayer(){
        handler.removeCallbacks(tick);
        if(started!=0)checkpoint(false);
        if(player!=null){player.release();player=null;}
        ready=wantsPlay=resumeOnGain=false;
        width=height=0;started=0;
    }
    void stopPlayback(){
        releasePlayer();
        audio.abandonAudioFocusRequest(focus);
        index=-1;queue=Collections.emptyList();root="";watch=null;ended=false;
        session.setActive(false);
        foreground=false;stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();
        notifyUi();
    }
    private void failure(){
        ready=false;
        Toast.makeText(this,"无法播放，请检查文件、授权或编码格式",Toast.LENGTH_LONG).show();
        stopPlayback();
    }
    private void notifyUi(){if(changed!=null)changed.run();}
    private Notification.Action action(String cmd,int icon,String label){
        Intent i=new Intent(this,Playback.class).setAction(cmd);
        return new Notification.Action.Builder(android.graphics.drawable.Icon.createWithResource(this,icon),label,
                PendingIntent.getService(this,0,i,PendingIntent.FLAG_IMMUTABLE)).build();
    }
    private void publish(){
        notifyUi();
        if(current()==null)return;
        int state=!ready?PlaybackState.STATE_BUFFERING:playing()?PlaybackState.STATE_PLAYING:PlaybackState.STATE_PAUSED;
        session.setPlaybackState(new PlaybackState.Builder().setActions(PlaybackState.ACTION_PLAY_PAUSE |
                PlaybackState.ACTION_PAUSE|PlaybackState.ACTION_PLAY|PlaybackState.ACTION_SEEK_TO|
                PlaybackState.ACTION_SKIP_TO_PREVIOUS|PlaybackState.ACTION_SKIP_TO_NEXT|PlaybackState.ACTION_STOP)
                .setState(state,position(),playing()?speed:0).build());
        session.setMetadata(new MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE,current().name)
                .putLong(MediaMetadata.METADATA_KEY_DURATION,duration()).build());
        PendingIntent open=PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class)
                .setAction("show").addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_IMMUTABLE);
        session.setSessionActivity(open);
        Notification note=new Notification.Builder(this,CHANNEL).setSmallIcon(R.drawable.ic_stat)
                .setStyle(new Notification.MediaStyle().setMediaSession(session.getSessionToken()).setShowActionsInCompactView(0,1,2))
                .setContentTitle(current().name).setContentText("随课 · "+(index+1)+" / "+queue.size())
                .setContentIntent(open).setOnlyAlertOnce(true).setOngoing(wantsPlay)
                .addAction(action("prev",android.R.drawable.ic_media_previous,"上一集"))
                .addAction(action("toggle",wantsPlay?android.R.drawable.ic_media_pause:android.R.drawable.ic_media_play,wantsPlay?"暂停":"播放"))
                .addAction(action("next",android.R.drawable.ic_media_next,"下一集"))
                .addAction(action("stop",android.R.drawable.ic_menu_close_clear_cancel,"关闭")).build();
        startForeground(17,note);
    }
    public void onTaskRemoved(Intent i){
        if(!playing())stopPlayback();
    }
    public void onDestroy(){
        changed=null;releasePlayer();
        audio.abandonAudioFocusRequest(focus);
        unregisterReceiver(unplug);session.release();super.onDestroy();
    }
}
