package cn.study.player;

import android.content.*;
import android.database.Cursor;
import android.database.sqlite.*;
import java.util.*;
import static cn.study.player.Library.*;

final class Store extends SQLiteOpenHelper {
    private static Store instance;
    static synchronized Store get(Context c){
        if(instance==null) instance=new Store(c.getApplicationContext());
        return instance;
    }
    private Store(Context c){super(c,"lessons.db",null,3);setWriteAheadLoggingEnabled(true);}
    public void onCreate(SQLiteDatabase db){
        db.execSQL("CREATE TABLE roots(root TEXT PRIMARY KEY,title TEXT)");
        db.execSQL("CREATE TABLE files(root TEXT,uri TEXT,name TEXT,path TEXT,folder INTEGER,seq INTEGER,PRIMARY KEY(root,seq))");
        db.execSQL("CREATE TABLE watch(root TEXT,uri TEXT,path TEXT,pos INTEGER,total INTEGER,latest INTEGER,spent INTEGER,done INTEGER,plays INTEGER NOT NULL DEFAULT 0,PRIMARY KEY(root,uri))");
        createTags(db);
    }
    public void onUpgrade(SQLiteDatabase db,int oldVersion,int newVersion){
        if(oldVersion<2)createTags(db);
        if(oldVersion<3)db.execSQL("ALTER TABLE watch ADD COLUMN plays INTEGER NOT NULL DEFAULT 0");
    }
    private void createTags(SQLiteDatabase db){
        db.execSQL("CREATE TABLE tags(root TEXT NOT NULL,uri TEXT NOT NULL,label TEXT NOT NULL,PRIMARY KEY(root,uri,label))");
    }
    Map<String,Set<String>> tags(String root){
        Map<String,Set<String>> result=new HashMap<>();
        try(Cursor c=getReadableDatabase().rawQuery("SELECT uri,label FROM tags WHERE root=? ORDER BY label",new String[]{root})){
            while(c.moveToNext())result.computeIfAbsent(c.getString(0),id->new LinkedHashSet<>()).add(c.getString(1));
        }
        return result;
    }
    void setTags(String root,String id,Set<String> labels){
        SQLiteDatabase db=getWritableDatabase();
        db.beginTransaction();
        try{
            db.delete("tags","root=? AND uri=?",new String[]{root,id});
            for(String label:labels)db.execSQL("INSERT INTO tags VALUES(?,?,?)",new Object[]{root,id,label});
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }
    void changeTags(String root,List<Node> items,Set<String> labels,boolean add){
        SQLiteDatabase db=getWritableDatabase();
        String sql=add?"INSERT OR IGNORE INTO tags VALUES(?,?,?)":
                "DELETE FROM tags WHERE root=? AND uri=? AND label=?";
        db.beginTransaction();
        try{
            for(Node item:items)for(String label:labels)
                db.execSQL(sql,new Object[]{root,item.id,label});
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }
    void markDone(String root,List<Node> items,boolean done){
        SQLiteDatabase db=getWritableDatabase();
        db.beginTransaction();
        try{
            for(Node item:items){
                // A manual mark has no playback timestamp and must never replace a real bookmark.
                if(done)db.execSQL("INSERT OR IGNORE INTO watch VALUES(?,?,?,0,0,0,0,1,0)",
                        new Object[]{root,item.id,item.path});
                db.execSQL("UPDATE watch SET done=? WHERE root=? AND uri=?",
                        new Object[]{done?1:0,root,item.id});
                if(!done)db.delete("watch","root=? AND uri=? AND latest=0 AND plays=0",
                        new String[]{root,item.id});
            }
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }
    Map<String,String> roots(){
        Map<String,String> result=new LinkedHashMap<>();
        try(Cursor c=getReadableDatabase().rawQuery("SELECT root,title FROM roots ORDER BY title",null)){
            while(c.moveToNext())result.put(c.getString(0),c.getString(1));
        }
        return result;
    }
    void replace(String root,String title,List<Node> nodes){
        SQLiteDatabase db=getWritableDatabase();
        db.beginTransaction();
        try {
            db.execSQL("INSERT OR REPLACE INTO roots VALUES(?,?)",new Object[]{root,title});
            db.delete("files","root=?",new String[]{root});
            int i=0;
            for(Node n:nodes){
                db.execSQL("INSERT INTO files VALUES(?,?,?,?,?,?)",
                        new Object[]{root,n.id,n.name,n.path,n.folder?1:0,i++});
                if(!n.folder)db.execSQL("UPDATE watch SET path=? WHERE root=? AND uri=? AND path<>?",
                        new Object[]{n.path,root,n.id,n.path});
            }
            db.setTransactionSuccessful();
        } finally {db.endTransaction();}
    }
    List<Node> tree(String root){
        List<Node> result=new ArrayList<>();
        try(Cursor c=getReadableDatabase().rawQuery("SELECT uri,name,path,folder FROM files WHERE root=? ORDER BY seq",new String[]{root})){
            while(c.moveToNext()){
                Node n=new Node(c.getString(0),c.getString(1),c.getInt(3)!=0);
                n.path=c.getString(2); result.add(n);
            }
        }
        return result;
    }
    Map<String,Watch> history(String root){
        Map<String,Watch> result=new HashMap<>();
        try(Cursor c=getReadableDatabase().rawQuery("SELECT uri,pos,total,latest,spent,done,plays FROM watch WHERE root=?",new String[]{root})){
            while(c.moveToNext()){
                Watch w=new Watch();
                w.position=c.getLong(1);w.duration=c.getLong(2);w.last=c.getLong(3);
                w.spent=c.getLong(4);w.done=c.getInt(5)!=0;
                w.plays=c.getLong(6);
                result.put(c.getString(0),w);
            }
        }
        return result;
    }
    void save(String root,Node n,Watch w){
        getWritableDatabase().execSQL("INSERT OR REPLACE INTO watch VALUES(?,?,?,?,?,?,?,?,?)",
                new Object[]{root,n.id,n.path,w.position,w.duration,w.last,w.spent,w.done?1:0,w.plays});
    }
    void reset(String root,String path,boolean progress,boolean counts,boolean tags){
        SQLiteDatabase db=getWritableDatabase();
        String scope=path.isEmpty()?"root=?":"root=? AND substr(path,1,length(?))=?";
        String[] args=path.isEmpty()?new String[]{root}:new String[]{root,path+"/",path+"/"};
        db.beginTransaction();
        try{
            if(progress)db.execSQL("UPDATE watch SET pos=0,total=0,latest=0,spent=0,done=0 WHERE "+scope,args);
            if(counts)db.execSQL("UPDATE watch SET plays=0 WHERE "+scope,args);
            if(progress || counts)db.delete("watch",scope+" AND latest=0 AND plays=0 AND done=0",args);
            if(tags){
                if(path.isEmpty())db.delete("tags",scope,args);
                else db.delete("tags","root=? AND uri IN (SELECT uri FROM files WHERE "+scope+")",
                        new String[]{root,root,path+"/",path+"/"});
            }
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }
    void clear(boolean all){
        SQLiteDatabase db=getWritableDatabase();
        db.beginTransaction();
        try{
            db.delete("watch",null,null);
            if(all)for(String table:new String[]{"tags","files","roots"})db.delete(table,null,null);
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }
    void forget(String root){
        // Removing an index leaves its history intact if the user later adds the same tree.
        SQLiteDatabase db=getWritableDatabase();
        db.beginTransaction();
        try{
            db.delete("roots","root=?",new String[]{root});
            db.delete("files","root=?",new String[]{root});
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }
}
