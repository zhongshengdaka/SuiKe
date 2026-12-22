package cn.study.player;

import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import static cn.study.player.Ui.*;

/** Keep the four choices on one line, with optional scrolling for large system fonts. */
final class ThemeStrip extends HorizontalScrollView {
    private final LinearLayout line;
    ThemeStrip(MainActivity owner){
        super(owner);
        setFillViewport(true);setHorizontalScrollBarEnabled(false);
        line=box(owner,false);pad(line,6,8);
        addView(line,new LayoutParams(-2,-2));
        for(int i=0;i<THEMES.length;i++){
            final int value=i;
            TextView v=button(owner,THEMES[i],()->owner.selectTheme(value));
            single(v);v.setTextSize(12);pad(v,10,0);v.setMinHeight(dp(owner,44));
            v.setCompoundDrawablePadding(dp(owner,5));
            line.addView(v,new LinearLayout.LayoutParams(-2,-2,1));
        }
        refresh();
    }
    void refresh(){
        setBackgroundColor(CARD);
        for(int i=0;i<THEMES.length;i++){
            boolean selected=theme==i;
            TextView v=(TextView)line.getChildAt(i);
            v.setSelected(selected);v.setTextColor(INK);
            GradientDrawable pill=new GradientDrawable();
            pill.setCornerRadius(dp(getContext(),25));
            pill.setColor(selected?TINT:Color.TRANSPARENT);
            if(selected)pill.setStroke(dp(getContext(),1),ACCENT);
            v.setBackground(pill);
            int size=dp(getContext(),19);
            GradientDrawable dot=new GradientDrawable();
            dot.setShape(GradientDrawable.OVAL);dot.setColor(SWATCH[i]);
            android.graphics.drawable.Drawable mark=dot;
            if(selected){
                mark=new android.graphics.drawable.LayerDrawable(new android.graphics.drawable.Drawable[]{
                    dot,glyph(getContext(),R.drawable.ic_tick,WHITE,19)});
            }
            mark.setBounds(0,0,size,size);v.setCompoundDrawables(mark,null,null,null);
        }
    }
}
