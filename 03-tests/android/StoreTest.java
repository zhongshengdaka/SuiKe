package cn.study.player;
import android.app.*;
import android.os.Bundle;
import java.util.*;
import static cn.study.player.Library.*;

public class StoreTest extends Instrumentation {
    public void onCreate(Bundle b){super.onCreate(b);start();}
    public void onStart(){
        Bundle result=new Bundle();
        String a="test:alpha",b="test:beta";
        Store db=Store.get(getTargetContext());
        try {
            Node n=new Node("same-document","2.mp4",false);n.path="A/2.mp4";
            Watch w=new Watch();w.save(1000,9000,123,556,false);
            db.replace(a,"A",Collections.singletonList(n));
            db.save(a,n,w);db.save(b,n,w);
            n.path="A2/2.mp4";
            db.replace(a,"A2",Collections.singletonList(n));
            db.reset(a,"A");
            if(!db.history(a).containsKey(n.id)) throw new AssertionError("old path lost progress");
            db.reset(a,"A2");
            if(!db.history(a).isEmpty())throw new AssertionError("new path not reset");
            if(db.history(b).get(n.id).position!=1000)throw new AssertionError("second playlist changed");
            result.putString("result","PASS move, refresh, reset by current path, root isolation");
        }catch(Throwable e){result.putString("result","FAIL "+e);}
        finally {db.reset(a,"");db.reset(b,"");db.forget(a);}
        finish(Activity.RESULT_OK,result);
    }
}
