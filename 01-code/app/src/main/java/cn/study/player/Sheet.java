package cn.study.player;

import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.*;
import android.widget.*;
import static cn.study.player.Ui.*;

final class Sheet extends Dialog {
    final MainActivity activity;
    final LinearLayout content;
    private final LinearLayout frame;
    private final ScrollView scroll;
    private final boolean side;
    Sheet(MainActivity a,String title){
        super(a,android.R.style.Theme_Material_Dialog_NoActionBar);
        activity=a;side=a.full;
        Window w=getWindow();
        w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        w.setDimAmount(.38f);w.setGravity(side?Gravity.END|Gravity.CENTER_VERTICAL:Gravity.BOTTOM);
        w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        setCanceledOnTouchOutside(true);
        frame=box(a,true);shape(frame,CARD,24);pad(frame,20,12);
        View handle=new View(a);shape(handle,SOFT,3);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(a,42),dp(a,5));
        lp.gravity=Gravity.CENTER_HORIZONTAL;
        frame.addView(handle,lp);
        LinearLayout header=box(a,false);
        TextView name=label(a,title,19,INK,true);name.setMaxLines(2);weight(header,name);
        TextView close=button(a,"×",this::dismiss);close.setContentDescription("关闭面板");
        close.setTextColor(MUTED);close.setTextSize(23);header.addView(close);
        frame.addView(header);
        scroll=new ScrollView(a);
        content=box(a,true);content.setGravity(Gravity.TOP);
        scroll.addView(content);
        frame.addView(scroll,new LinearLayout.LayoutParams(-1,-2,1));
        setContentView(frame);
    }
    @Override public void show(){
        super.show();
        int width=activity.getResources().getDisplayMetrics().widthPixels;
        getWindow().setLayout(Math.min(dp(activity,side?365:520),width),-2);
        if(side)frame.setTranslationX(dp(activity,55));else frame.setTranslationY(dp(activity,55));
        frame.setAlpha(.5f);settle();
    }
    private void settle(){frame.animate().translationX(0).translationY(0).alpha(1).setDuration(220).start();}
    private float startX,startY;
    private boolean moving,canDrag;
    @Override public boolean dispatchTouchEvent(MotionEvent e){
        float x=e.getRawX(),y=e.getRawY();
        int act=e.getActionMasked();
        if(act==MotionEvent.ACTION_DOWN){
            startX=x;startY=y;moving=false;
            canDrag=side?e.getY()<dp(activity,64):!scroll.canScrollVertically(-1);
        }
        float delta=side?x-startX:y-startY;
        if(canDrag && !moving && act==MotionEvent.ACTION_MOVE && delta>dp(activity,16)
                && delta>Math.abs(side?y-startY:x-startX)){
            moving=true;
            MotionEvent cancel=MotionEvent.obtain(e);cancel.setAction(MotionEvent.ACTION_CANCEL);
            super.dispatchTouchEvent(cancel);cancel.recycle();
        }
        if(moving){
            if(side)frame.setTranslationX(Math.max(0,delta));else frame.setTranslationY(Math.max(0,delta));
            if(act==MotionEvent.ACTION_UP || act==MotionEvent.ACTION_CANCEL){
                moving=false;
                if(act==MotionEvent.ACTION_UP && delta>dp(activity,65))dismiss();else settle();
            }
            return true;
        }
        return super.dispatchTouchEvent(e);
    }
    void note(String text){
        TextView v=label(activity,text,14,MUTED,false);v.setLineSpacing(dp(activity,3),1);pad(v,0,8);
        content.addView(v);
    }
    TextView row(String text,Runnable task){
        return childRow(text,()->{dismiss();task.run();});
    }
    TextView childRow(String text,Runnable task){
        TextView v=button(activity,text,task);
        v.setGravity(Gravity.CENTER_VERTICAL);v.setTextColor(INK);v.setTextSize(16);pad(v,4,8);
        v.setMinHeight(dp(activity,52));content.addView(v,new LinearLayout.LayoutParams(-1,-2));return v;
    }
    TextView primary(String title,boolean danger,Runnable task){
        TextView v=button(activity,title,task);shape(v,danger?0xffb72c3b:PRIMARY,18);v.setTextColor(WHITE);
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(0,dp(activity,12),0,dp(activity,6));
        frame.addView(v,p);return v;
    }
    void confirm(String title,boolean danger,Runnable task){
        primary(title,danger,()->{dismiss();task.run();});
    }
    interface Pick {void select(int i);}
    void themeGrid(Pick action){
        LinearLayout line=null;
        int gap=dp(activity,4);
        for(int i=0;i<THEMES.length;i++){
            if(i%2==0){
                line=box(activity,false);
                content.addView(line);
            }
            final int index=i;
            boolean selected=i==theme;
            TextView v=button(activity,THEMES[i],()->{dismiss();action.select(index);});
            v.setTextColor(INK);v.setSelected(selected);
            v.setMinHeight(dp(activity,58));v.setGravity(Gravity.CENTER_VERTICAL);
            v.setCompoundDrawablePadding(dp(activity,10));
            v.setCompoundDrawables(themeDot(activity,i,selected),null,null,null);
            shape(v,selected?TINT:SOFT,16);
            if(selected)((android.graphics.drawable.GradientDrawable)v.getBackground()).setStroke(dp(activity,1),ACCENT);
            pad(v,14,8);
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1);
            p.setMargins(gap,gap,gap,gap);line.addView(v,p);
        }
    }
    void grid(String[] names,int columns,int selected,Pick action){
        for(int i=0;i<names.length;i+=columns){
            LinearLayout line=box(activity,false);
            for(int j=i;j<i+columns;j++){
                final int k=j;
                TextView v=button(activity,k<names.length?names[k]:"",()->{dismiss();action.select(k);});
                if(k>=names.length)v.setVisibility(View.INVISIBLE);
                shape(v,k==selected?PRIMARY:SOFT,14);pad(v,5,7);
                v.setTextColor(k==selected?WHITE:INK);v.setSelected(k==selected);
                LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1);
                int g=dp(activity,4);p.setMargins(g,g,g,g);line.addView(v,p);
            }
            content.addView(line);
        }
    }
    CheckBox check(String caption,boolean checked){
        CheckBox v=new CheckBox(activity);v.setText(caption);v.setChecked(checked);
        v.setTextColor(INK);v.setMinHeight(dp(activity,48));v.setTextSize(16);
        content.addView(v,new LinearLayout.LayoutParams(-1,-2));return v;
    }
}
