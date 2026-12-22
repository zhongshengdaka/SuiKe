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
    static String episodeTitle(String name,int number){
        int dot=name.lastIndexOf('.');
        String title=dot>0?name.substring(0,dot):name;
        String prefix=(number<10?"0":"")+number+" ";
        if(title.startsWith(prefix) && !title.substring(prefix.length()).trim().isEmpty())
            return title.substring(prefix.length()).trim();
        return title;
    }
    static boolean inside(String path,String folder){return folder.isEmpty() || path.startsWith(folder+"/");}
    static List<Node> videos(List<Node> tree){
        List<Node> q=new ArrayList<>();
        for(Node n:tree) if(!n.folder) q.add(n);
        return q;
    }
    static List<Node> tagged(List<Node> tree,Map<String,Set<String>> tags,String filter){
        if(filter.isEmpty())return videos(tree);
        List<Node> matches=new ArrayList<>();
        for(Node n:tree){
            if(!n.folder && tags.getOrDefault(n.id,Collections.emptySet()).contains(filter))matches.add(n);
        }
        return matches;
    }
    static String normalizeQuery(String raw){
        return raw.replaceAll("[\\s\\p{Z}]+"," ").trim();
    }
    static String[] keywords(String query){
        return normalizeQuery(query).toLowerCase(Locale.ROOT).split(" ");
    }
    static boolean matchesAll(String path,String[] terms){
        String text=path.toLowerCase(Locale.ROOT);
        for(String term:terms)if(!text.contains(term))return false;
        return true;
    }
    static List<Node> search(List<Node> items,String query){
        String[] terms=keywords(query);
        List<Node> matches=new ArrayList<>();
        for(Node n:items)if(!n.folder && matchesAll(n.path,terms))matches.add(n);
        return matches;
    }
    static final class Course {
        int total,done,part;
        long latest;
        String recent="";
        Course(List<Node> tree,Map<String,Watch> history){
            for(Node n:tree){
                if(n.folder)continue;
                total++;
                Watch w=history.get(n.id);
                if(w==null)continue;
                if(w.done)done++;else if(w.last>0)part++;
                if(w.last>latest){latest=w.last;recent=n.name;}
            }
        }
        int percent(){return total==0?0:(int)(100L*done/total);}
        int remaining(){return total-done-part;}
    }
    static int recent(List<Node> queue,Map<String,Watch> history){
        int at=0;
        long when=0;
        for(int i=0;i<queue.size();i++){
            Watch w=history.get(queue.get(i).id);
            if(w!=null && w.last>when){when=w.last;at=i;}
        }
        // Skip whole runs of marked lessons, keeping a real in-progress review resumable.
        for(int i=0;i<queue.size();i++){
            int index=(at+i)%queue.size();
            Watch w=history.get(queue.get(index).id);
            if(w==null || !w.done || (i==0 && w.start()>0))return index;
        }
        return at;
    }
    static boolean centerTap(float x,int width){
        return x>=width/3f && x<width*2f/3f;
    }
    static long sleepMillis(String minutes,String seconds){
        try{
            int m=minutes.isEmpty()?0:Integer.parseInt(minutes);
            int s=seconds.isEmpty()?0:Integer.parseInt(seconds);
            if(m<0 || m>1440 || s<0 || s>59 || (m==1440 && s>0))return 0;
            return (m*60L+s)*1000;
        }catch(NumberFormatException invalid){return 0;}
    }
    static int next(List<Node> queue,int current,boolean auto){
        return auto && current>=0 && current+1<queue.size()?current+1:-1;
    }
    static boolean releaseAtEnd(boolean bound,int successor){return !bound && successor<0;}
    static int sliderValue(float point,int size,int inset,int max){
        if(size<=2*inset || max<=0)return 0;
        float fraction=(point-inset)/(size-2*inset);
        return Math.round(Math.max(0f,Math.min(1f,fraction))*max);
    }
    static final class Slide {
        final boolean brightness;
        final float x,y;
        final int initial;
        Slide(float x,float y,int width,int light,int volume){
            this.x=x;this.y=y;
            brightness=x<width/2f;
            initial=brightness?light:volume;
        }
        int percent(float currentY,int height){
            int value=initial+Math.round((y-currentY)*150f/Math.max(1,height));
            return Math.max(brightness?5:0,Math.min(100,value));
        }
    }
    static final class Watch {
        long position,duration,last,spent,plays;
        boolean done;
        void save(long pos,long total,long time,long elapsed,boolean finished){
            position=finished?total:pos;
            duration=total;
            last=time;
            spent+=Math.max(0,elapsed);
            done|=finished;
            if(finished)plays++;
        }
        long start(){return position>=duration?0:position;}
    }
}
