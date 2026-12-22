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
    static final int BG=0xfff4f7f7,WHITE=Color.WHITE,INK=0xff142e32,MUTED=0xff556e72,
            TEAL=0xff007761,MINT=0xffdff3eb,DEEP=0xff103e3c;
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
        TextView b=label(c,s,14,TEAL,true);b.setGravity(Gravity.CENTER);pad(b,9,6);
        b.setMinHeight(dp(c,44));b.setFocusable(true);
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
