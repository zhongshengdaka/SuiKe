package cn.study.player;


import android.animation.ValueAnimator;

import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.provider.Settings;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import static cn.study.player.Library.sleepMillis;
import static cn.study.player.Ui.*;

final class PlayerPanel extends FrameLayout implements SurfaceHolder.Callback {
    final MainActivity owner;
    final SurfaceView video;
    private int sourceWidth,sourceHeight;
    final LinearLayout tools;
    final TextView time,rate,title,feedback;
    private final ImageButton play,previous,next,timer,expand,back,fullPrevious,shrink;
    private static final int BUTTON_DP=44;
    private final LinearLayout videoActions,controls;
    private final TextView countdown;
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
        if(owner.service!=null && owner.service.playing() && !dragging){
            videoActions.setVisibility(INVISIBLE);
            if(owner.full)tools.setVisibility(GONE);
        }
    }
    PlayerPanel(MainActivity a){
        super(a);owner=a;
        setBackgroundColor(Color.BLACK);
        video=new SurfaceView(a);
        video.getHolder().addCallback(this);
        addView(video,new LayoutParams(-1,-1,Gravity.TOP|Gravity.CENTER_HORIZONTAL));
        guide=new ImageView(a);
        guide.setVisibility(GONE);
        shape(guide,0x65091519,22);pad(guide,10,10);
        addView(guide,new LayoutParams(dp(a,42),dp(a,42),Gravity.TOP|Gravity.CENTER_HORIZONTAL));
        feedback=label(a,"",14,WHITE,true);
        pad(feedback,14,7);shape(feedback,0xcc172a40,18);
        LayoutParams hint=new LayoutParams(-2,-2,Gravity.TOP|Gravity.CENTER_HORIZONTAL);
        hint.topMargin=dp(a,12);addView(feedback,hint);
        level=label(a,"",18,WHITE,true);
        pad(level,22,14);shape(level,0xe015344f,18);level.setVisibility(GONE);
        addView(level,new LayoutParams(-2,-2,Gravity.CENTER));
        tools=box(a,true);
        addView(tools,new LayoutParams(-1,-2,Gravity.BOTTOM));
        videoActions=box(a,false);
        addView(videoActions,new LayoutParams(-1,dp(a,BUTTON_DP)));
        back=transport(videoActions,"返回",R.drawable.ic_back,()->owner.full(false));
        previous=transport(videoActions,"上一集",R.drawable.ic_previous,()->owner.service.step(-1));
        shape(previous,0x550c111a,22);
        title=label(a,"",14,WHITE,true);single(title);pad(title,10,6);weight(videoActions,title);
        title.setShadowLayer(dp(a,2),0,dp(a,1),0xb0000000);
        countdown=label(a,"",12,WHITE,true);shape(countdown,0xb3121925,14);pad(countdown,9,5);
        countdown.setVisibility(GONE);videoActions.addView(countdown);
        expand=transport(videoActions,"全屏",R.drawable.ic_expand,()->owner.full(true));
        shape(expand,0x550c111a,22);
        time=label(a,"",12,WHITE,false);single(time);pad(time,2,0);
        time.setAutoSizeTextTypeUniformWithConfiguration(9,13,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        bubble=label(a,"",15,DEEP,true);
        pad(bubble,12,6);shape(bubble,0xffc4e6ff,12);bubble.setVisibility(INVISIBLE);
        addView(bubble,new LayoutParams(-2,-2,Gravity.TOP|Gravity.LEFT));
        bar=new Timeline(a);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onStartTrackingTouch(SeekBar s){}
            public void onProgressChanged(SeekBar s,int pos,boolean user){
                if(user && !dragging && owner.service!=null)owner.service.seek(pos);
            }
            public void onStopTrackingTouch(SeekBar s){}
        });
        tools.addView(bar,new LinearLayout.LayoutParams(-1,dp(a,28)));
        controls=box(a,false);
        controls.setClickable(true);
        tools.addView(controls,new LinearLayout.LayoutParams(-1,dp(a,46)));
        play=transport(controls,"播放",R.drawable.play,()->owner.service.toggle());
        weight(controls,time);
        fullPrevious=transport(controls,"上一集",R.drawable.ic_previous,()->owner.service.step(-1));
        rate=button(a,"1×",()->{chooseRate();reveal();});rate.setContentDescription("倍速");
        rate.setTextSize(15);single(rate);pad(rate,5,0);rate.setCompoundDrawablePadding(dp(a,4));
        controls.addView(rate,new LinearLayout.LayoutParams(-2,dp(a,BUTTON_DP)));
        timer=transport(controls,"定时关闭",R.drawable.ic_timer,this::chooseSleep);
        next=transport(controls,"下一集",R.drawable.ic_next,()->owner.service.step(1));
        shrink=transport(controls,"退出全屏",R.drawable.ic_shrink,()->owner.full(false));
        layoutControls();
        recolor();
        setFocusable(true);
        setOnClickListener(v->{
            Playback s=owner.service;
            if(s!=null && sideTap){
                removeCallbacks(dismissGuide);
                showPause=s.wantsPlay;
                updateGuide();
                guide.setAlpha(1f);
                if(!showPause)fadeGuide();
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
    private ImageButton transport(LinearLayout row,String name,int res,Runnable task){
        ImageButton b=imageButton(owner,name,res,WHITE,()->{if(owner.service!=null)task.run();reveal();});
        row.addView(b,new LinearLayout.LayoutParams(dp(owner,BUTTON_DP),dp(owner,BUTTON_DP)));
        return b;
    }
    void layoutControls(){
        boolean full=owner.full;
        int landscape=full?VISIBLE:GONE;
        back.setVisibility(landscape);
        fullPrevious.setVisibility(landscape);
        shrink.setVisibility(landscape);
        expand.setVisibility(full?GONE:VISIBLE);
        LayoutParams actions=(LayoutParams)videoActions.getLayoutParams();
        actions.gravity=full?Gravity.TOP:Gravity.BOTTOM;
        actions.bottomMargin=full?0:bar.getLayoutParams().height+controls.getLayoutParams().height;
        videoActions.setLayoutParams(actions);
        videoActions.setBackground(full?new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xc0080c13,0x99080c13,0x00080c13}):null);
        LayoutParams hint=(LayoutParams)feedback.getLayoutParams();
        hint.topMargin=dp(owner,12+(full?BUTTON_DP:0));
        feedback.setLayoutParams(hint);
        padControls(getRootWindowInsets());
    }
    @Override public WindowInsets onApplyWindowInsets(WindowInsets insets){
        padControls(insets);
        return super.onApplyWindowInsets(insets);
    }
    private void padControls(WindowInsets insets){
        int left=0,right=0;
        if(owner.full && android.os.Build.VERSION.SDK_INT>=28 && insets!=null && insets.getDisplayCutout()!=null){
            left=insets.getDisplayCutout().getSafeInsetLeft();
            right=insets.getDisplayCutout().getSafeInsetRight();
        }
        int edge=dp(owner,5);
        videoActions.setPadding(left+edge,0,right+edge,0);
        controls.setPadding(left+dp(owner,6),0,owner.full?Math.max(right,dp(owner,BUTTON_DP)):dp(owner,6),0);
    }
    void recolor(){
        play.setColorFilter(BRIGHT);rate.setTextColor(BRIGHT);
        rate.setCompoundDrawables(glyph(owner,R.drawable.ic_speed,BRIGHT,16),null,null,null);
        controls.setBackgroundColor(0xff1a1e27);
        shape(bubble,BRIGHT,12);bubble.setTextColor(0xff101828);bar.invalidate();
    }
    private void updateGuide(){
        Playback s=owner.service;
        if(s==null || !s.wantsPlay){
            showPause=false;
            removeCallbacks(dismissGuide);
        }
        boolean visible=s!=null && (!s.wantsPlay || showPause);
        boolean appeared=visible && guide.getVisibility()!=VISIBLE;
        guide.setVisibility(visible?VISIBLE:GONE);
        if(appeared || !visible){
            guide.animate().cancel();guide.setAlpha(1f);
            if(appeared && !s.wantsPlay)fadeGuide();
        }
        if(visible)guide.setImageResource(s.wantsPlay?R.drawable.pause:R.drawable.play);
    }
    private void fadeGuide(){
        guide.animate().alpha(.44f).setStartDelay(1050).setDuration(300).start();
    }
    private final class Timeline extends SeekBar {
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int inset=dp(owner,5);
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
            setMeasuredDimension(getMeasuredWidth(),dp(owner,28));
        }
        private float thumbX(){
            return inset+(getWidth()-2*inset)*(getProgress()/(float)Math.max(1,getMax()));
        }
        @Override protected void onDraw(Canvas canvas){
            float x=thumbX(),y=getHeight()-dp(owner,6);
            paint.setColor(0xff1a1e27);canvas.drawRect(0,y,getWidth(),getHeight(),paint);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeWidth(dp(owner,3)+emphasis*dp(owner,2));
            paint.setColor(0xff515965);canvas.drawLine(0,y,getWidth(),y,paint);
            paint.setColor(BRIGHT);canvas.drawLine(0,y,x,y,paint);
            paint.setColor((BRIGHT&0xffffff)|0x44000000);canvas.drawCircle(x,y,dp(owner,5)+dp(owner,8)*emphasis,paint);
            paint.setColor(BRIGHT);canvas.drawCircle(x,y,dp(owner,5)+dp(owner,4)*emphasis,paint);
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
        if(action==MotionEvent.ACTION_DOWN && owner.full && owner.service!=null && owner.gestures()){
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
        Sheet dialog=new Sheet(owner,title);
        dialog.grid(new String[]{"15 分钟","30 分钟","45 分钟","60 分钟","自定义时间"},2,-1,i->{
            if(i==minutes.length)customSleep(s);
            else s.setSleep(minutes[i]*60000L);
        });
        if(s.sleepRemaining()>0)dialog.row("取消定时",()->s.setSleep(0)).setTextColor(DANGER);
        dialog.show();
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
        Sheet dialog=new Sheet(owner,"自定义时间");
        dialog.note("到时保存进度并停止播放，可设置 1 秒至 24 小时。");
        dialog.content.addView(row);
        dialog.primary("开始计时",false,()->{
            long ms=sleepMillis(minutes.getText().toString(),seconds.getText().toString());
            if(ms==0){seconds.setError("秒数须为 0–59，总时长 1 秒至 24 小时");return;}
            if(s.current()!=null)s.setSleep(ms);
            dialog.dismiss();
        });
        dialog.show();
    }
    void reveal(){
        tools.setVisibility(VISIBLE);videoActions.setVisibility(VISIBLE);
        removeCallbacks(hide);
        if(owner.service!=null && owner.service.wantsPlay)postDelayed(hide,owner.full?4000:2600);
    }
    private void chooseRate(){
        float[] speeds={0.5f,0.75f,1,1.25f,1.5f,1.75f,2};
        String[] labels=new String[speeds.length];
        for(int i=0;i<speeds.length;i++)labels[i]=rate(speeds[i]);
        Sheet dialog=new Sheet(owner,"播放倍速");
        int selected=-1;
        for(int i=0;i<speeds.length;i++)if(owner.service.speed==speeds[i])selected=i;
        dialog.grid(labels,3,selected,i->owner.service.speed(speeds[i]));
        dialog.show();
    }
    public void surfaceCreated(SurfaceHolder h){if(owner.service!=null)owner.service.attach(h);}
    public void surfaceChanged(SurfaceHolder h,int format,int width,int height){}
    public void surfaceDestroyed(SurfaceHolder h){endHold();finishSlide();bar.finish(false);if(owner.service!=null)owner.service.attach(null);}
    // The parent gives us exact bounds. Measure both children in this pass, before
    // the surface changes. A paused player may never deliver another video frame.
    @Override protected void onMeasure(int widthSpec,int heightSpec){
        int width=MeasureSpec.getSize(widthSpec);
        int height=Math.max(0,MeasureSpec.getSize(heightSpec)-(owner.full?0:dp(owner,52)));
        int w=width,h=height;
        if(sourceWidth>0 && sourceHeight>0){
            double scale=Math.min((double)width/sourceWidth,(double)height/sourceHeight);
            w=(int)Math.round(sourceWidth*scale);
            h=(int)Math.round(sourceHeight*scale);
        }
        LayoutParams frame=(LayoutParams)video.getLayoutParams();
        frame.width=w;frame.height=h;frame.topMargin=(height-h)/2;
        LayoutParams icon=(LayoutParams)guide.getLayoutParams();
        icon.topMargin=(height-icon.height)/2;
        super.onMeasure(widthSpec,heightSpec);
    }
    void refresh(){
        Playback s=owner.service;
        if(s==null || s.current()==null)return;
        String current=(s.index+1)+" / "+s.queue.size()+"   "+s.current().name;
        title.setText(owner.full?current:"");title.setContentDescription(current);
        previous.setVisibility(owner.full?GONE:s.index>0?VISIBLE:INVISIBLE);
        fullPrevious.setEnabled(s.index>0);fullPrevious.setAlpha(s.index>0?1f:.4f);
        next.setEnabled(s.index+1<s.queue.size());next.setAlpha(next.isEnabled()?1f:.4f);
        boolean changed=play.isSelected()!=s.wantsPlay;
        play.setSelected(s.wantsPlay);
        String action=s.wantsPlay?"暂停":s.ended?"重播":"播放";
        play.setImageResource(s.wantsPlay?R.drawable.pause:R.drawable.play);
        play.setContentDescription(action);play.setTooltipText(action);
        setContentDescription(s.wantsPlay?"点击画面中间暂停，长按加速":"点击画面中间播放，长按加速");
        updateGuide();
        feedback.setText(s.boosting()?"长按加速  "+rate(s.effectiveSpeed()):"播放完毕 · 点击中间重播");
        feedback.setVisibility(s.boosting() || s.ended?VISIBLE:GONE);
        if(!s.wantsPlay || changed)reveal();
        rate.setText(rate(s.effectiveSpeed()));
        setKeepScreenOn(s.playing());
        if(sourceWidth!=s.width || sourceHeight!=s.height){
            sourceWidth=s.width;sourceHeight=s.height;
            requestLayout();
        }
        progress();
    }
    void progress(){
        Playback s=owner.service;
        if(s==null)return;
        long left=s.sleepRemaining();
        timer.setColorFilter(left>0?BRIGHT:WHITE);
        countdown.setVisibility(left>0?VISIBLE:GONE);
        if(left>0)countdown.setText(clock(left+999));
        timer.setTooltipText(left>0?"定时剩余 "+clock(left+999):"定时关闭");
        if(dragging || !s.ready)return;
        int pos=s.position(),total=s.duration();
        bar.setMax(total);bar.setProgress(pos);
        time.setText(clock(pos)+" / "+clock(total));
    }
}
