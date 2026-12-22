package cn.study.player;

import android.app.AlertDialog;
import android.animation.ValueAnimator;
import android.content.DialogInterface;
import android.graphics.*;
import android.provider.Settings;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import static cn.study.player.Library.sleepMillis;
import static cn.study.player.Ui.*;

final class PlayerPanel extends FrameLayout implements SurfaceHolder.Callback {
    final MainActivity owner;
    final SurfaceView video;
    final LinearLayout tools;
    final TextView time,rate,expand,title,timer,feedback;
    final Timeline bar;
    private final TextView bubble;
    private final ImageView guide;
    private boolean sideTap,showPause;
    private final Runnable dismissGuide=()->{
        showPause=false;
        updateGuide();
    };
    boolean dragging,held;
    private Library.Slide slide;
    private boolean adjusting;
    private final TextView level;
    private final Runnable dismissLevel=this::hideLevel;
    private void hideLevel(){level.setVisibility(GONE);}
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
        guide=new ImageView(a);
        guide.setVisibility(GONE);
        shape(guide,0x74091519,30);pad(guide,13,13);
        addView(guide,new LayoutParams(dp(a,58),dp(a,58),Gravity.TOP|Gravity.CENTER_HORIZONTAL));
        feedback=label(a,"",14,WHITE,true);
        pad(feedback,14,7);shape(feedback,0xb819302f,18);
        LayoutParams hint=new LayoutParams(-2,-2,Gravity.TOP|Gravity.CENTER_HORIZONTAL);
        hint.topMargin=dp(a,12);addView(feedback,hint);
        level=label(a,"",18,WHITE,true);
        pad(level,22,14);shape(level,0xe0103e3c,18);level.setVisibility(GONE);
        addView(level,new LayoutParams(-2,-2,Gravity.CENTER));
        tools=box(a,true);
        tools.setClickable(true);
        tools.setBackgroundColor(0xb00a1519);
        pad(tools,6,1);
        addView(tools,new LayoutParams(-1,-2,Gravity.BOTTOM));
        title=label(a,"",14,WHITE,true);single(title);pad(title,12,4);tools.addView(title);
        LinearLayout line=box(a,false);
        time=label(a,"",12,WHITE,false);pad(time,6,0);
        bubble=label(a,"",15,DEEP,true);
        pad(bubble,12,6);shape(bubble,0xffadf3d2,12);bubble.setVisibility(INVISIBLE);
        addView(bubble,new LayoutParams(-2,-2,Gravity.TOP|Gravity.LEFT));
        bar=new Timeline(a);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onStartTrackingTouch(SeekBar s){}
            public void onProgressChanged(SeekBar s,int pos,boolean user){
                if(user && !dragging && owner.service!=null)owner.service.seek(pos);
            }
            public void onStopTrackingTouch(SeekBar s){}
        });
        weight(line,bar);line.addView(time);tools.addView(line);
        LinearLayout controls=box(a,false);tools.addView(controls);
        control(controls,"上一集",()->owner.service.step(-1));
        control(controls,"下一集",()->owner.service.step(1));
        rate=control(controls,"1×",this::chooseRate);rate.setContentDescription("倍速");
        timer=control(controls,"定时",this::chooseSleep);
        timer.setContentDescription("定时关闭");single(timer);
        expand=control(controls,"全屏",()->owner.full(!owner.full));
        setFocusable(true);
        setOnClickListener(v->{
            Playback s=owner.service;
            if(s!=null && sideTap){
                removeCallbacks(dismissGuide);
                showPause=s.wantsPlay;
                updateGuide();
                guide.setAlpha(.45f);
                guide.animate().alpha(1f).setDuration(140).start();
                if(showPause)postDelayed(dismissGuide,1600);
            }else if(s!=null)s.toggle();
            sideTap=false;
            reveal();
        });
        setOnLongClickListener(v->{
            Playback s=owner.service;
            if(s!=null && s.ready && !s.ended){
                held=true;
                s.holdSpeed(true);
            }
            return true;
        });
    }
    private void updateGuide(){
        Playback s=owner.service;
        if(s==null || !s.wantsPlay){
            showPause=false;
            removeCallbacks(dismissGuide);
        }
        boolean visible=s!=null && (!s.wantsPlay || showPause);
        guide.setVisibility(visible?VISIBLE:GONE);
        if(visible)guide.setImageResource(s.wantsPlay?R.drawable.pause:R.drawable.play);
    }
    private final class Timeline extends SeekBar {
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int inset=dp(owner,16);
        private float emphasis;
        private ValueAnimator animation;
        private final Runnable shrink=()->animateThumb(0);
        private Library.Node item;
        Timeline(MainActivity context){
            super(context);
            setContentDescription("播放进度");
            setPadding(inset,0,inset,0);
            setBackground(null);
        }
        @Override protected void onMeasure(int w,int h){
            super.onMeasure(w,h);
            setMeasuredDimension(getMeasuredWidth(),dp(owner,36));
        }
        private float thumbX(){
            return inset+(getWidth()-2*inset)*(getProgress()/(float)Math.max(1,getMax()));
        }
        @Override protected void onDraw(Canvas canvas){
            float x=thumbX(),y=getHeight()/2f;
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeWidth(dp(owner,3)+emphasis*dp(owner,2));
            paint.setColor(0xff617071);canvas.drawLine(inset,y,getWidth()-inset,y,paint);
            paint.setColor(0xff76e3bc);canvas.drawLine(inset,y,x,y,paint);
            paint.setColor(0x4476e3bc);canvas.drawCircle(x,y,dp(owner,6)+dp(owner,11)*emphasis,paint);
            paint.setColor(WHITE);canvas.drawCircle(x,y,dp(owner,5)+dp(owner,5)*emphasis,paint);
        }
        private void animateThumb(float target){
            if(animation!=null)animation.cancel();
            animation=ValueAnimator.ofFloat(emphasis,target);
            animation.setDuration(140);
            animation.addUpdateListener(a->{emphasis=(float)a.getAnimatedValue();invalidate();});
            animation.start();
        }
        private void preview(float x){
            int pos=Library.sliderValue(x,getWidth(),inset,getMax());
            setProgress(pos);
            time.setText(clock(pos)+" / "+clock(getMax()));
            bubble.setText(clock(pos));
            bubble.measure(MeasureSpec.UNSPECIFIED,MeasureSpec.UNSPECIFIED);
            int[] origin=new int[2],parent=new int[2];
            getLocationInWindow(origin);PlayerPanel.this.getLocationInWindow(parent);
            int width=bubble.getMeasuredWidth();
            bubble.setX(Math.max(0,Math.min(PlayerPanel.this.getWidth()-width,origin[0]-parent[0]+thumbX()-width/2f)));
            bubble.setY(Math.max(0,origin[1]-parent[1]-bubble.getMeasuredHeight()-dp(owner,5)));
        }
        void finish(boolean commit){
            if(!dragging)return;
            dragging=false;
            // A quick tap can deliver DOWN and UP before the first animation frame.
            if(commit)postDelayed(shrink,150);else animateThumb(0);
            getParent().requestDisallowInterceptTouchEvent(false);
            bubble.animate().alpha(0).scaleX(.85f).scaleY(.85f).setStartDelay(commit?220:0).setDuration(140)
                    .withEndAction(()->bubble.setVisibility(INVISIBLE)).start();
            if(commit && owner.service!=null && item==owner.service.current())owner.service.seek(getProgress());
            else progress();
            item=null;reveal();
        }
        @Override public boolean onTouchEvent(MotionEvent event){
            switch(event.getActionMasked()){
                case MotionEvent.ACTION_DOWN:
                    if(owner.service==null || !owner.service.ready)return false;
                    item=owner.service.current();dragging=true;
                    getParent().requestDisallowInterceptTouchEvent(true);
                    PlayerPanel.this.removeCallbacks(hide);
                    removeCallbacks(shrink);animateThumb(1);
                    bubble.animate().cancel();bubble.setVisibility(VISIBLE);
                    bubble.setAlpha(0);bubble.setScaleX(.8f);bubble.setScaleY(.8f);
                    bubble.animate().setStartDelay(0).alpha(1).scaleX(1).scaleY(1).setDuration(140).start();
                    preview(event.getX());break;
                case MotionEvent.ACTION_MOVE:if(dragging)preview(event.getX());break;
                case MotionEvent.ACTION_UP:
                    if(dragging){preview(event.getX());finish(true);performClick();}
                    break;
                case MotionEvent.ACTION_CANCEL:finish(false);break;
            }
            return true;
        }
    }
    @Override public boolean onTouchEvent(MotionEvent event){
        int action=event.getActionMasked();
        if(action==MotionEvent.ACTION_DOWN)sideTap=!Library.centerTap(event.getX(),getWidth());
        if(action==MotionEvent.ACTION_DOWN && owner.full && owner.service!=null){
            slide=new Library.Slide(event.getX(),event.getY(),getWidth(),brightness(),owner.service.volume);
        }
        if(action==MotionEvent.ACTION_MOVE && slide!=null && owner.full && owner.service!=null){
            float dy=Math.abs(event.getY()-slide.y),dx=Math.abs(event.getX()-slide.x);
            if(!adjusting && dy>ViewConfiguration.get(owner).getScaledTouchSlop() && dy>dx){
                // Cancel Android's click and long-click handling once a vertical drag wins.
                MotionEvent cancel=MotionEvent.obtain(event);
                cancel.setAction(MotionEvent.ACTION_CANCEL);
                super.onTouchEvent(cancel);cancel.recycle();
                endHold();adjusting=true;
                removeCallbacks(dismissLevel);
            }
            if(adjusting){
                int value=slide.percent(event.getY(),getHeight());
                if(slide.brightness)setBrightness(value/100f);
                else owner.service.setVolume(value);
                level.setText((slide.brightness?"亮度   ":"音量   ")+value+"%");
                level.setVisibility(VISIBLE);
                return true;
            }
        }
        if(action==MotionEvent.ACTION_UP || action==MotionEvent.ACTION_CANCEL){
            endHold();
            boolean handled=adjusting;
            finishSlide();
            if(handled)return true;
        }
        return super.onTouchEvent(event);
    }
    private int brightness(){
        float value=owner.getWindow().getAttributes().screenBrightness;
        if(value<0)value=Settings.System.getInt(owner.getContentResolver(),Settings.System.SCREEN_BRIGHTNESS,128)/255f;
        return Math.round(Math.min(1f,value)*100);
    }
    private void setBrightness(float value){
        WindowManager.LayoutParams params=owner.getWindow().getAttributes();
        params.screenBrightness=value;owner.getWindow().setAttributes(params);
    }
    private void finishSlide(){
        if(adjusting){
            if(!slide.brightness && owner.service!=null){
                owner.getSharedPreferences("options",0).edit().putInt("volume",owner.service.volume).apply();
            }
            postDelayed(dismissLevel,1000);
        }
        slide=null;adjusting=false;
    }
    void restoreBrightness(){
        finishSlide();removeCallbacks(dismissLevel);hideLevel();
        setBrightness(WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE);
    }
    void endHold(){
        if(!held)return;
        held=false;
        if(owner.service!=null)owner.service.holdSpeed(false);
    }
    private void chooseSleep(){
        Playback s=owner.service;
        String title=s.sleepRemaining()>0?"剩余 "+clock(s.sleepRemaining()+999):"定时关闭";
        int[] minutes={15,30,45,60};
        AlertDialog.Builder dialog=new AlertDialog.Builder(owner).setTitle(title)
                .setItems(new String[]{"15 分钟","30 分钟","45 分钟","60 分钟","自定义时间"},(d,i)->{
                    if(i==minutes.length)customSleep(s);
                    else s.setSleep(minutes[i]*60000L);
                });
        if(s.sleepRemaining()>0)dialog.setNeutralButton("取消定时",(d,i)->s.setSleep(0));
        dialog.setNegativeButton("返回",null).show();
    }
    private EditText number(String desc){
        EditText field=new EditText(owner);
        field.setHint("0");field.setContentDescription(desc);
        field.setInputType(InputType.TYPE_CLASS_NUMBER);
        field.setGravity(Gravity.CENTER);
        return field;
    }
    private void customSleep(Playback s){
        LinearLayout row=box(owner,false);pad(row,24,8);
        EditText minutes=number("分钟数"),seconds=number("秒数");
        weight(row,minutes);row.addView(label(owner,"分",15,INK,false));
        weight(row,seconds);row.addView(label(owner,"秒",15,INK,false));
        AlertDialog dialog=new AlertDialog.Builder(owner).setTitle("自定义时间")
                .setMessage("到时保存进度并停止播放，可设置 1 秒至 24 小时。")
                .setView(row).setPositiveButton("开始计时",null).setNegativeButton("取消",null).show();
        dialog.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(v->{
            long ms=sleepMillis(minutes.getText().toString(),seconds.getText().toString());
            if(ms==0){seconds.setError("秒数须为 0–59，总时长 1 秒至 24 小时");return;}
            if(s.current()!=null)s.setSleep(ms);
            dialog.dismiss();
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
    public void surfaceDestroyed(SurfaceHolder h){endHold();finishSlide();bar.finish(false);if(owner.service!=null)owner.service.attach(null);}
    protected void onSizeChanged(int w,int h,int oldw,int oldh){post(this::fit);}
    void fit(){
        Playback s=owner.service;
        if(s==null || s.width<1 || s.height<1 || getWidth()==0 || getHeight()==0)return;
        int bottom=owner.full?0:tools.getMeasuredHeight();
        guide.setY((getHeight()-bottom-dp(owner,58))/2f);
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
        setContentDescription(s.wantsPlay?"点击画面中间暂停，长按加速":"点击画面中间播放，长按加速");
        updateGuide();
        feedback.setText(s.boosting()?"长按加速  2×":"播放完毕 · 点击中间重播");
        feedback.setVisibility(s.boosting() || s.ended?VISIBLE:GONE);
        if(!s.wantsPlay)reveal();
        rate.setText(rate(s.effectiveSpeed()));
        expand.setText(owner.full?"退出全屏":"全屏");
        setKeepScreenOn(s.playing());
        fit();progress();
    }
    void progress(){
        Playback s=owner.service;
        if(s==null)return;
        long left=s.sleepRemaining();
        timer.setText(left>0?clock(left+999):"定时");
        timer.setTextColor(left>0?0xffa5ecce:WHITE);
        timer.setTextSize(left>=3600000?11:14);
        if(dragging || !s.ready)return;
        int pos=s.position(),total=s.duration();
        bar.setMax(total);bar.setProgress(pos);
        time.setText(clock(pos)+" / "+clock(total));
    }
}
