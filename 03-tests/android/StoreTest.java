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
            Node other=new Node("other","2.mp4",false);other.path="B/2.mp4";
            List<Node> batch=Arrays.asList(n,other);
            db.markDone(a,batch,true);
            db.markDone(a,batch,true);
            Watch partial=db.history(a).get(n.id),manual=db.history(a).get(other.id);
            if(!partial.done || partial.last!=123 || partial.spent!=556 || partial.position!=1000 ||
                    partial.duration!=9000 || partial.plays!=0 || db.history(b).get(n.id).done ||
                    !manual.done || manual.last!=0 || manual.plays!=0)throw new AssertionError("mark done");
            db.reset(a,"B",false,true,false);
            if(!db.history(a).get(other.id).done)throw new AssertionError("count reset erased manual mark");
            db.changeTags(a,batch,Collections.singleton("例题"),true);
            db.changeTags(a,batch,Collections.singleton("复习"),true);
            db.changeTags(a,batch,Collections.singleton("复习"),false);
            if(!db.tags(a).get(n.id).equals(labels) || !db.tags(a).get(other.id).equals(Collections.singleton("例题"))
                    || !db.tags(b).isEmpty())throw new AssertionError("batch tags clobbered existing labels");
            db.markDone(a,Collections.singletonList(n),false);
            if(db.history(a).get(n.id).done || db.history(a).get(n.id).position!=1000 ||
                    !db.history(a).get(other.id).done)throw new AssertionError("unmark scope");
            db.reset(a,"B",true,false,false);
            if(db.history(a).containsKey(other.id))throw new AssertionError("progress reset left manual mark");
            db.changeTags(a,batch.subList(1,2),Collections.singleton("例题"),false);
            n.path="A2/2.mp4";
            db.replace(a,"A2",Collections.singletonList(n));
            db.reset(a,"A",true,true,true);
            if(!db.history(a).containsKey(n.id)) throw new AssertionError("old path lost progress");
            db.reset(a,"A2",true,false,false);
            if(!db.history(a).isEmpty())throw new AssertionError("new path not reset");
            if(db.history(b).get(n.id).position!=1000)throw new AssertionError("second playlist changed");
            if(!db.tags(a).get(n.id).equals(labels)) throw new AssertionError("reset cleared tags");
            w.save(9000,9000,200,60,true);
            db.save(a,n,w);
            db.markDone(a,Collections.singletonList(n),false);
            if(db.history(a).get(n.id).plays!=1 || db.history(a).get(n.id).done)
                throw new AssertionError("unmark lost play count");
            db.reset(a,"A2",true,false,false);
            Watch cleared=db.history(a).get(n.id);
            if(cleared.last!=0 || cleared.done || cleared.spent!=0 || cleared.plays!=1)
                throw new AssertionError("progress reset lost count");
            db.save(a,n,w);
            db.reset(a,"A2",false,true,false);
            Watch counted=db.history(a).get(n.id);
            if(counted.plays!=0 || !counted.done || counted.position!=9000 || !db.tags(a).containsKey(n.id))
                throw new AssertionError("count-only reset");
            db.save(a,n,w);
            db.reset(a,"A2",false,false,true);
            if(!db.tags(a).isEmpty() || db.history(a).get(n.id).plays!=1)throw new AssertionError("tag-only reset");
            db.setTags(a,n.id,Collections.singleton("例题"));
            if(!db.tags(a).get(n.id).equals(Collections.singleton("例题")))throw new AssertionError("tag removal");
            db.setTags(a,n.id,Collections.emptySet());
            if(!db.tags(a).isEmpty())throw new AssertionError("tags not cleared");
            android.content.Context app=getTargetContext();
            android.content.pm.PackageInfo installed=app.getPackageManager().getPackageInfo(app.getPackageName(),0);
            java.io.File apk=new java.io.File(app.getApplicationInfo().sourceDir);
            if(!UpdateFile.valid(app,apk,installed.versionCode,installed.versionName) ||
                    UpdateFile.valid(app,apk,installed.versionCode+1,installed.versionName) ||
                    UpdateFile.valid(app,new java.io.File(getContext().getApplicationInfo().sourceDir),
                            installed.versionCode,installed.versionName))throw new AssertionError("APK identity");
            result.putString("result","PASS batch tags, manual completion, move, refresh, resets, root isolation, APK identity");
        }catch(Throwable e){result.putString("result","FAIL "+e);}
        finally {db.reset(a,"",true,true,true);db.reset(b,"",true,true,true);db.forget(a);}
        finish(Activity.RESULT_OK,result);
    }
}
