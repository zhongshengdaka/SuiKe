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
            db.reset(a,"A",true,true,true);
            if(!db.history(a).containsKey(n.id)) throw new AssertionError("old path lost progress");
            db.reset(a,"A2",true,false,false);
            if(!db.history(a).isEmpty())throw new AssertionError("new path not reset");
            if(db.history(b).get(n.id).position!=1000)throw new AssertionError("second playlist changed");
            if(!db.tags(a).get(n.id).equals(labels)) throw new AssertionError("reset cleared tags");
            w.save(9000,9000,200,60,true);
            db.save(a,n,w);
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
            result.putString("result","PASS move, refresh, reset by current path, root isolation, tags, APK identity");
        }catch(Throwable e){result.putString("result","FAIL "+e);}
        finally {db.reset(a,"",true,true,true);db.reset(b,"",true,true,true);db.forget(a);}
        finish(Activity.RESULT_OK,result);
    }
}
