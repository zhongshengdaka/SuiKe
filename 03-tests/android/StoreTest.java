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
            Set<String> labels=new LinkedHashSet<>(Arrays.asList("例题","重点"));
            db.setTags(a,n.id,labels);
            if(!db.tags(a).get(n.id).equals(labels) || !db.tags(b).isEmpty())
                throw new AssertionError("tag scope");
            n.path="A2/2.mp4";
            db.replace(a,"A2",Collections.singletonList(n));
            db.reset(a,"A");
            if(!db.history(a).containsKey(n.id)) throw new AssertionError("old path lost progress");
            db.reset(a,"A2");
            if(!db.history(a).isEmpty())throw new AssertionError("new path not reset");
            if(db.history(b).get(n.id).position!=1000)throw new AssertionError("second playlist changed");
            if(!db.tags(a).get(n.id).equals(labels)) throw new AssertionError("reset cleared tags");
            db.setTags(a,n.id,Collections.singleton("例题"));
            if(!db.tags(a).get(n.id).equals(Collections.singleton("例题")))throw new AssertionError("tag removal");
            db.setTags(a,n.id,Collections.emptySet());
            if(!db.tags(a).isEmpty())throw new AssertionError("tags not cleared");
            result.putString("result","PASS move, refresh, reset by current path, root isolation, tags");
        }catch(Throwable e){result.putString("result","FAIL "+e);}
        finally {db.reset(a,"");db.reset(b,"");db.forget(a);}
        finish(Activity.RESULT_OK,result);
    }
}
