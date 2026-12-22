package cn.study.player;
import java.io.*;
import java.util.*;
import static cn.study.player.Library.*;

public class CoreTest {
    static Node dir(String name) {return new Node(name,name,true);}
    static Node file(String name) {return new Node(name,name,false);}
    static List<Node> disk(String path) {
        List<Node> list = new ArrayList<>();
        for(File f: Objects.requireNonNull(new File(path).listFiles()))
            list.add(new Node(f.getPath(), f.getName(), f.isDirectory()));
        return list;
    }
    public static void main(String[] args) throws Exception {
        Map<String,List<Node>> fs=new HashMap<>();
        fs.put("/",Arrays.asList(dir("10课"),dir("2课"),file("1.mp4"),file("笔记.txt")));
        fs.put("2课",Arrays.asList(file("10.mp4"),file("2.mp4"),file("2(1).MP4")));
        fs.put("10课",Arrays.asList(file("2.mp4"),dir("分组")));
        fs.put("分组",Arrays.asList(dir("3")));
        fs.put("3",Arrays.asList(dir("4")));
        fs.put("4",Arrays.asList(dir("5")));
        fs.put("5",Arrays.asList(file("中文.mkv"),dir("6")));
        List<Node> tree=scan("/", key -> {
            if(key.equals("6")) throw new AssertionError("entered depth 6");
            return fs.get(key);
        });
        List<Node> q=videos(tree);
        assert q.size()==6 : q.size();
        assert q.get(0).path.equals("1.mp4");
        assert q.get(1).path.equals("2课/2(1).MP4");
        assert q.get(2).path.equals("2课/2.mp4");
        assert q.get(3).path.equals("2课/10.mp4");
        assert q.get(4).path.equals("10课/2.mp4");
        assert q.get(5).path.equals("10课/分组/3/4/5/中文.mkv");
        assert compareNames("课2-9","课2-10")<0;
        assert compareNames("2026000000000000000001.mp4","3030000000000000000000.mp4")<0;
        assert inside("a/b/c","a") && !inside("a2/b","a") && inside("a/b","");
        Watch w=new Watch();
        w.save(12000,30000,800,4000,false);
        assert w.start()==12000 && !w.done && w.last==800 && w.spent==4000;
        w.save(30000,30000,900,6000,true);
        assert w.start()==0 && w.done && w.spent==10000;
        w.save(4000,30000,1000,100,false);
        assert w.done && w.start()==4000;
        assert next(q,3,true)==4 && next(q,3,false)==-1 && next(q,5,true)==-1;
        assert releaseAtEnd(false, -1) && !releaseAtEnd(true,-1) && !releaseAtEnd(false,4);
        System.out.println("PASS depth, traversal, natural order, no dedup, folder boundaries, watch state, autoplay");
        if(args.length>0 && !args[0].isEmpty()){
            List<Node> all=scan(args[0],CoreTest::disk);
            int n=videos(all).size();
            System.out.println("Course: "+n+" videos / "+(all.size()-n)+" folders");
            assert n==452 && all.size()==525;
        }
    }
}
