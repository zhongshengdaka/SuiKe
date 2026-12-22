package cn.study.player;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
import java.text.SimpleDateFormat;
import java.util.*;

final class Ui {
    static final int WHITE=Color.WHITE, SKY=0xff72c5ff,DEEP=0xff103967,BLUE=0xff176fc0;
    static int BG,INK,MUTED,ACCENT,TINT,CARD,SOFT,DANGER;
    static boolean night;
    static void palette(Context c){
        night=(c.getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                ==android.content.res.Configuration.UI_MODE_NIGHT_YES;
        BG=night?0xff111720:0xfff4f8fd;
        CARD=night?0xff1d2633:WHITE;
        INK=night?0xffeff6ff:0xff182943;
        MUTED=night?0xffaec0d7:0xff50637b;
        ACCENT=night?SKY:0xff1066b2;
        TINT=night?0xff163853:0xffe2f2ff;
        SOFT=night?0xff273346:0xffeaf0f8;
        DANGER=night?0xffff9898:0xffb0293a;
    }
    static int dp(Context c,int n){return Math.round(c.getResources().getDisplayMetrics().density*n);}
    static void pad(View v,int h,int y){int x=dp(v.getContext(),h),z=dp(v.getContext(),y);v.setPadding(x,z,x,z);}
    static void shape(View v,int color,int radius){
        GradientDrawable d=new GradientDrawable();d.setColor(color);
        d.setCornerRadius(dp(v.getContext(),radius));v.setBackground(d);
    }
    static LinearLayout box(Context c,boolean vertical){
        LinearLayout l=new LinearLayout(c);l.setOrientation(vertical?1:0);l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }
    static TextView label(Context c,String s,int size,int color,boolean bold){
        TextView t=new TextView(c);t.setText(s);t.setTextSize(size);t.setTextColor(color);
        t.setIncludeFontPadding(false);t.setGravity(Gravity.CENTER_VERTICAL);
        if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        return t;
    }
    static TextView button(Context c,String s,Runnable act){
        TextView b=label(c,s,14,ACCENT,true);b.setGravity(Gravity.CENTER);pad(b,9,6);
        b.setMinHeight(dp(c,46));b.setMinWidth(dp(c,44));b.setFocusable(true);
        b.setOnClickListener(v->act.run());
        b.setBackgroundResource(android.R.drawable.list_selector_background);
        return b;
    }
    static void weight(LinearLayout parent,View child){
        parent.addView(child,new LinearLayout.LayoutParams(0,-2,1));
    }
    static void single(TextView v){v.setSingleLine(true);v.setEllipsize(TextUtils.TruncateAt.END);}
    static String clock(long ms){
        long total=Math.max(0,ms)/1000;
        return (total>=3600?total/3600+":":"")+String.format(Locale.ROOT,"%02d:%02d",total/60%60,total%60);
    }
    static String date(long t){return new SimpleDateFormat("yyyy-MM-dd HH:mm",Locale.CHINA).format(new Date(t));}
    static String rate(float speed){return (speed==(int)speed?String.valueOf((int)speed):String.valueOf(speed))+"×";}
}
