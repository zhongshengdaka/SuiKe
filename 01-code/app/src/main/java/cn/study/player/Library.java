package cn.study.player;

import java.util.*;
import java.util.regex.Pattern;

final class Library {
    static final int MAX_DEPTH=5;
    static final Pattern VIDEO=Pattern.compile("(?i).+[.](mp4|m4v|mkv|webm|3gp|3gpp|mov|ts|avi|mpeg|mpg|flv|wmv|m2ts|ogv|vob)");
    static final class Node {
        final String id,name;
        final boolean folder;
        String path;
        Node(String id,String name,boolean folder){
            this.id=id; this.name=name; this.folder=folder;
        }
    }
    interface Children {List<Node> read(String id);}
    static List<Node> scan(String root,Children source){
        List<Node> out=new ArrayList<>();
        walk(root,"",0,source,out);
        return out;
    }
    private static void walk(String id,String prefix,int depth,Children source,List<Node> out){
        List<Node> items=new ArrayList<>(source.read(id));
        items.sort((a,b)->compareNames(a.name,b.name));
        for(Node n:items){
            if(n.folder ? depth>=MAX_DEPTH : !VIDEO.matcher(n.name).matches()) continue;
            n.path=prefix+n.name;
            out.add(n);
            if(n.folder) walk(n.id,n.path+"/",depth+1,source,out);
        }
    }
    static int compareNames(String a,String b){
        int i=0,j=0;
        while(i<a.length() && j<b.length()){
            char x=Character.toLowerCase(a.charAt(i)),y=Character.toLowerCase(b.charAt(j));
            if(digit(x) && digit(y)){
                int l=i,r=j;
                while(i<a.length() && digit(a.charAt(i))) i++;
                while(j<b.length() && digit(b.charAt(j))) j++;
                while(l<i-1 && a.charAt(l)=='0') l++;
                while(r<j-1 && b.charAt(r)=='0') r++;
                int diff=Integer.compare(i-l,j-r);
                if(diff!=0) return diff;
                diff=a.substring(l,i).compareTo(b.substring(r,j));
                if(diff!=0) return diff;
            } else {
                if(x!=y) return x-y;
                i++; j++;
            }
        }
        int result=Integer.compare(a.length()-i,b.length()-j);
        return result==0?a.compareTo(b):result;
    }
    private static boolean digit(char c){return c>='0' && c<='9';}
    static boolean inside(String path,String folder){return folder.isEmpty() || path.startsWith(folder+"/");}
    static List<Node> videos(List<Node> tree){
        List<Node> q=new ArrayList<>();
        for(Node n:tree) if(!n.folder) q.add(n);
        return q;
    }
    static int next(List<Node> queue,int current,boolean auto){
        return auto && current>=0 && current+1<queue.size()?current+1:-1;
    }
    static boolean releaseAtEnd(boolean bound,int successor){return !bound && successor<0;}
    static final class Watch {
        long position,duration,last,spent;
        boolean done;
        void save(long pos,long total,long time,long elapsed,boolean finished){
            position=finished?total:pos;
            duration=total;
            last=time;
            spent+=Math.max(0,elapsed);
            done|=finished;
        }
        long start(){return position>=duration?0:position;}
    }
}
