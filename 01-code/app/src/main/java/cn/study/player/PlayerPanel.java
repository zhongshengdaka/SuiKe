package cn.study.player;

import android.app.AlertDialog;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import static cn.study.player.Ui.*;

final class PlayerPanel extends FrameLayout implements SurfaceHolder.Callback {
    final MainActivity owner;
    final SurfaceView video;
    final LinearLayout tools;
    final TextView time,play,rate,expand,title;
    final SeekBar bar;
    boolean dragging;
    private final Runnable hide=this::hideControls;
    private void hideControls(){
        if(owner.full && owner.service!=null && owner.service.playing())tools.setVisibility(GONE);
    }
    PlayerPanel(MainActivity a){
        super(a);owner=a;
        setBackgroundColor(Color.BLACK);
        video=new SurfaceView(a);
        video.getHolder().addCallback(this);
        addView(video,new LayoutParams(-1,-1,Gravity.CENTER));
        tools=box(a,true);
        tools.setBackgroundColor(0xb00a1519);
        pad(tools,6,1);
        addView(tools,new LayoutParams(-1,-2,Gravity.BOTTOM));
        title=label(a,"",14,WHITE,true);single(title);pad(title,12,4);tools.addView(title);
        LinearLayout line=box(a,false);
        time=label(a,"",12,WHITE,false);pad(time,6,0);
        bar=new SeekBar(a);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onStartTrackingTouch(SeekBar s){dragging=true;removeCallbacks(hide);}
            public void onProgressChanged(SeekBar s,int pos,boolean user){
                if(user)time.setText(clock(pos)+" / "+clock(s.getMax()));
            }
            public void onStopTrackingTouch(SeekBar s){dragging=false;owner.service.seek(s.getProgress());reveal();}
        });
        weight(line,bar);line.addView(time);tools.addView(line);
        LinearLayout controls=box(a,false);tools.addView(controls);
        control(controls,"上一集",()->owner.service.step(-1));
        play=control(controls,"暂停",()->owner.service.toggle());
        control(controls,"下一集",()->owner.service.step(1));
        rate=control(controls,"1×",this::chooseRate);rate.setContentDescription("倍速");
        expand=control(controls,"全屏",()->owner.full(!owner.full));
        setOnClickListener(v->{
            if(tools.getVisibility()==VISIBLE && owner.full) tools.setVisibility(GONE);
            else reveal();
        });
    }
    private TextView control(LinearLayout row,String text,Runnable act){
        TextView b=button(owner,text,()->{act.run();reveal();});
        pad(b,1,2);b.setTextColor(WHITE);weight(row,b);return b;
    }
    void reveal(){
        tools.setVisibility(VISIBLE);removeCallbacks(hide);
        if(owner.full)postDelayed(hide,4000);
    }
    private void chooseRate(){
        float[] speeds={0.5f,0.75f,1,1.25f,1.5f,1.75f,2};
        String[] labels=new String[speeds.length];
        for(int i=0;i<speeds.length;i++)labels[i]=rate(speeds[i]);
        new AlertDialog.Builder(owner).setTitle("播放倍速").setItems(labels,(d,i)->owner.service.speed(speeds[i])).show();
    }
    public void surfaceCreated(SurfaceHolder h){if(owner.service!=null)owner.service.attach(h);}
    public void surfaceChanged(SurfaceHolder h,int format,int w,int h2){fit();}
    public void surfaceDestroyed(SurfaceHolder h){if(owner.service!=null)owner.service.attach(null);}
    protected void onSizeChanged(int w,int h,int oldw,int oldh){post(this::fit);}
    void fit(){
        Playback s=owner.service;
        if(s==null || s.width<1 || s.height<1 || getWidth()==0 || getHeight()==0)return;
        int bottom=owner.full?0:tools.getMeasuredHeight();
        float scale=Math.min((float)getWidth()/s.width,(float)Math.max(1,getHeight()-bottom)/s.height);
        int w=Math.round(scale*s.width),h=Math.round(scale*s.height);
        LayoutParams params=(LayoutParams)video.getLayoutParams();
        int top=Math.max(0,(getHeight()-bottom-h)/2);
        if(params.width!=w || params.height!=h || params.topMargin!=top || params.gravity!=(Gravity.TOP|Gravity.CENTER_HORIZONTAL)){
            params.gravity=Gravity.TOP|Gravity.CENTER_HORIZONTAL;
            params.width=w;params.height=h;params.topMargin=top;
            video.setLayoutParams(params);
        }
    }
    void refresh(){
        Playback s=owner.service;
        if(s==null || s.current()==null)return;
        title.setText((s.index+1)+" / "+s.queue.size()+"   "+s.current().name);
        play.setText(s.wantsPlay?"暂停":"播放");
        rate.setText(rate(s.speed));
        expand.setText(owner.full?"退出全屏":"全屏");
        setKeepScreenOn(s.playing());
        fit();progress();
    }
    void progress(){
        Playback s=owner.service;
        if(dragging || s==null || !s.ready)return;
        int pos=s.position(),total=s.duration();
        bar.setMax(total);bar.setProgress(pos);
        time.setText(clock(pos)+" / "+clock(total));
    }
}
