package cn.study.player;

import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.view.*;
import android.widget.*;
import static cn.study.player.Ui.*;

/** A full navigation destination. Child pickers leave this page and its scroll position intact. */
final class SettingsPage extends LinearLayout {
    private final MainActivity owner;
    private final LinearLayout content;
    private LinearLayout group;
    final ScrollView scroll;

    SettingsPage(MainActivity activity,Runnable back){
        super(activity);
        owner=activity;
        setOrientation(VERTICAL);
        setBackgroundColor(BG);
        setOnApplyWindowInsetsListener((v,i)->{
            v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),
                    i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());
            return i;
        });
        LinearLayout header=box(owner,false);pad(header,6,0);
        header.addView(imageButton(owner,"返回上一级",R.drawable.ic_back,INK,back),
                new LayoutParams(dp(owner,48),dp(owner,48)));
        TextView title=label(owner,"设置",20,INK,true);
        weight(header,title);
        addView(header,new LayoutParams(-1,dp(owner,54)));
        scroll=new ScrollView(owner);
        content=box(owner,true);pad(content,16,6);
        scroll.addView(content);
        addView(scroll,new LayoutParams(-1,0,1));
    }
    void section(String heading){
        if(heading!=null){
            TextView name=label(owner,heading,13,MUTED,true);
            name.setPadding(dp(owner,6),dp(owner,19),0,dp(owner,9));
            content.addView(name);
        }
        group=box(owner,true);
        shape(group,CARD,18);
        content.addView(group);
    }
    private void divider(){
        if(group.getChildCount()==0)return;
        View line=new View(owner);line.setBackgroundColor(MUTED);line.setAlpha(.15f);
        LayoutParams p=new LayoutParams(-1,1);
        p.setMargins(dp(owner,16),0,dp(owner,16),0);group.addView(line,p);
    }
    void row(String name,String value,Runnable action){
        divider();
        LinearLayout line=box(owner,false);
        line.setBackgroundResource(android.R.drawable.list_selector_background);
        line.setFocusable(true);line.setOnClickListener(v->action.run());
        pad(line,16,8);line.setMinimumHeight(dp(owner,54));
        weight(line,label(owner,name,16,INK,false));
        TextView detail=label(owner,value,14,MUTED,false);
        detail.setMaxWidth(dp(owner,164));detail.setMaxLines(2);
        line.addView(detail);
        ImageView arrow=new ImageView(owner);
        arrow.setImageDrawable(glyph(owner,R.drawable.ic_back,MUTED,16));arrow.setRotation(180);
        LayoutParams p=new LayoutParams(dp(owner,16),dp(owner,16));p.leftMargin=dp(owner,8);
        line.addView(arrow,p);group.addView(line);
    }
    void option(String name,String key,SharedPreferences prefs){
        divider();
        Switch sw=new Switch(owner);
        sw.setText(name);sw.setTextColor(INK);sw.setTextSize(16);
        sw.setMinHeight(dp(owner,52));pad(sw,16,6);sw.setChecked(prefs.getBoolean(key,true));
        int[][] states={{android.R.attr.state_checked},{}};
        sw.setThumbTintList(new ColorStateList(states,new int[]{ACCENT,MUTED}));
        sw.setTrackTintList(new ColorStateList(states,new int[]{(PRIMARY&0xffffff)|0x80000000,0x557f8795}));
        sw.setOnCheckedChangeListener((v,on)->prefs.edit().putBoolean(key,on).apply());
        group.addView(sw,new LayoutParams(-1,-2));
    }
}
