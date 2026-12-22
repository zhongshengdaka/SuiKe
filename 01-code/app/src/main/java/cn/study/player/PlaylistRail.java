package cn.study.player;

import android.content.Context;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import static cn.study.player.Ui.*;

/** Drag along the right edge to jump to an entry in the current visible playlist. */
final class PlaylistRail extends View implements AbsListView.OnScrollListener {
    private final ListView list;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int inset;
    private float fraction;
    private boolean scrollable,dragging;

    PlaylistRail(Context context,ListView list){
        super(context);
        this.list=list;
        inset=dp(context,20);
        list.setVerticalScrollBarEnabled(false);
        list.setOnScrollListener(this);
        setContentDescription("拖动定位视频");
    }
    public void onScrollStateChanged(AbsListView view,int state){}
    public void onScroll(AbsListView view,int first,int shown,int total){
        scrollable=total>0 && (list.canScrollVertically(-1) || list.canScrollVertically(1));
        if(!dragging){
            fraction=!list.canScrollVertically(1)?1f:first/(float)Math.max(1,total-shown);
        }
        invalidate();
    }
    protected void onDraw(Canvas canvas){
        if(!scrollable || getHeight()<=2*inset)return;
        float x=getWidth()/2f,y=inset+fraction*(getHeight()-2*inset);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setColor(0x21346261);paint.setStrokeWidth(dp(getContext(),3));
        canvas.drawLine(x,inset,x,getHeight()-inset,paint);
        paint.setStrokeWidth(dp(getContext(),dragging?10:5));paint.setColor(dragging?ACCENT:0xff86b8e1);
        canvas.drawLine(x,y-inset*.65f,x,y+inset*.65f,paint);
    }
    public boolean onTouchEvent(MotionEvent e){
        if(e.getActionMasked()==MotionEvent.ACTION_DOWN){
            if(!scrollable)return false;
            dragging=true;
            getParent().requestDisallowInterceptTouchEvent(true);
        }
        if(!dragging)return false;
        if(e.getActionMasked()!=MotionEvent.ACTION_CANCEL){
            fraction=Library.sliderValue(e.getY(),getHeight(),inset,10000)/10000f;
            int lastTop=Math.max(0,list.getCount()-Math.max(1,list.getChildCount()-1));
            list.setSelectionFromTop(Math.round(fraction*lastTop),0);
        }
        if(e.getActionMasked()==MotionEvent.ACTION_UP || e.getActionMasked()==MotionEvent.ACTION_CANCEL){
            dragging=false;
            getParent().requestDisallowInterceptTouchEvent(false);
        }
        invalidate();
        return true;
    }
}
