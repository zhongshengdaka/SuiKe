package cn.study.player;

import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.provider.DocumentsContract.Document;
import java.util.*;
import java.util.concurrent.*;
import static cn.study.player.Library.*;

final class Scanner {
    static final ExecutorService io=Executors.newSingleThreadExecutor();
    private final Uri tree;
    private final ContentResolver resolver;
    Scanner(Context c,String root){
        tree=Uri.parse(root);
        resolver=c.getContentResolver();
    }
    void update(Store store){
        String id=DocumentsContract.getTreeDocumentId(tree);
        Uri root=DocumentsContract.buildDocumentUriUsingTree(tree,id);
        String title;
        try(Cursor c=resolver.query(root,new String[]{Document.COLUMN_DISPLAY_NAME},null,null,null)){
            if(c==null || !c.moveToFirst())throw new IllegalStateException("目录不可用");
            title=c.getString(0);
        }
        List<Node> nodes=scan(root.toString(),this::children);
        store.replace(tree.toString(),title,nodes);
    }
    private List<Node> children(String uri){
        String id=DocumentsContract.getDocumentId(Uri.parse(uri));
        Uri query=DocumentsContract.buildChildDocumentsUriUsingTree(tree,id);
        String[] cols={Document.COLUMN_DOCUMENT_ID,Document.COLUMN_DISPLAY_NAME,Document.COLUMN_MIME_TYPE};
        List<Node> list=new ArrayList<>();
        try(Cursor c=resolver.query(query,cols,null,null,null)){
            if(c==null || c.getExtras().getBoolean(DocumentsContract.EXTRA_LOADING) ||
                    c.getExtras().getString(DocumentsContract.EXTRA_ERROR)!=null)
                throw new IllegalStateException("目录读取不完整");
            while(c.moveToNext()){
                String name=c.getString(1);
                if(name==null)continue;
                Uri file=DocumentsContract.buildDocumentUriUsingTree(tree,c.getString(0));
                list.add(new Node(file.toString(),name,Document.MIME_TYPE_DIR.equals(c.getString(2))));
            }
        }
        return list;
    }
}
