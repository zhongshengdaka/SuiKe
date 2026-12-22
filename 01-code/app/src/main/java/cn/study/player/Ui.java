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
    static final int WHITE=Color.WHITE;
    static final String[] THEMES={"晴空蓝","樱花粉","新芽绿","草莓红"};
    static final int[] SWATCH={0xff248cde,0xffef578d,0xff1cac53,0xffe83e46};
    static int BG,INK,MUTED,ACCENT,TINT,CARD,SOFT,DANGER,PRIMARY,BRIGHT,DEEP,theme;
    static boolean night;
    static void palette(Context c){
        android.content.SharedPreferences p=c.getSharedPreferences("options",0);
        String mode=p.getString("appearance","深色");
        boolean systemDark=(c.getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                ==android.content.res.Configuration.UI_MODE_NIGHT_YES;
        night=mode.equals("跟随系统")?systemDark:mode.equals("深色");
        theme=Math.max(0,Math.min(THEMES.length-1,p.getInt("theme",0)));
        BG=night?0xff181b21:0xfffbfcfe;
        CARD=night?0xff252a34:WHITE;
        INK=night?0xfff6f8fc:0xff202533;
        MUTED=night?0xffc5cede:0xff596574;
        SOFT=night?0xff252930:0xffeef1f5;
        PRIMARY=new int[]{0xff176fc0,0xffc0346b,0xff128144,0xffcf303a}[theme];
        BRIGHT=new int[]{0xff62bdff,0xffff86af,0xff62df87,0xffff7777}[theme];
        DEEP=new int[]{0xff173552,0xff492738,0xff173c26,0xff492527}[theme];
        ACCENT=night?BRIGHT:PRIMARY;
        TINT=night?DEEP:new int[]{0xffe6f4ff,0xffffeaf2,0xffe5f8e9,0xffffeded}[theme];
        DANGER=night?0xffff9898:0xffb0293a;
    }
    static android.graphics.drawable.Drawable themeDot(Context c,int index,boolean selected){
        return colorDot(c,SWATCH[index],selected,22);
    }
    static android.graphics.drawable.Drawable colorDot(Context c,int color,boolean checked,int size){
        GradientDrawable dot=new GradientDrawable();
        dot.setShape(GradientDrawable.OVAL);dot.setColor(color);
        android.graphics.drawable.Drawable mark=dot;
        if(checked)mark=new android.graphics.drawable.LayerDrawable(new android.graphics.drawable.Drawable[]{
                dot,glyph(c,R.drawable.ic_tick,WHITE,size)});
        mark.setBounds(0,0,dp(c,size),dp(c,size));
        return mark;
    }
    static android.graphics.drawable.Drawable glyph(Context c,int res,int tint,int size){
        android.graphics.drawable.Drawable d=c.getDrawable(res).mutate();
        d.setBounds(0,0,dp(c,size),dp(c,size));d.setTint(tint);return d;
    }
    static ImageButton imageButton(Context c,String name,int res,int tint,Runnable action){
        ImageButton b=new ImageButton(c);
        b.setContentDescription(name);b.setTooltipText(name);b.setImageResource(res);b.setColorFilter(tint);
        b.setScaleType(ImageView.ScaleType.FIT_CENTER);pad(b,12,12);
        b.setBackgroundResource(android.R.drawable.list_selector_background);
        b.setOnClickListener(v->action.run());return b;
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
