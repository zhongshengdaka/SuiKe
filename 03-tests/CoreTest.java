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
        assert w.start()==12000 && !w.done && w.last==800 && w.spent==4000 && w.plays==0;
        w.save(30000,30000,900,6000,true);
        assert w.start()==0 && w.done && w.spent==10000;
        w.save(4000,30000,1000,100,false);
        assert w.done && w.start()==4000 && w.plays==1;
        w.save(30000,30000,1100,0,false);
        assert w.plays==1;
        w.save(30000,30000,1200,300,true);
        assert w.plays==2;
        assert !centerTap(99,300) && centerTap(100,300) && centerTap(199,300) && !centerTap(200,300);
        assert search(tree,"  中文　 10课  MKV ").size()==1;
        assert search(q,"2课 mp4").equals(q.subList(1,4));
        assert search(q,"10课 中文 mp4").isEmpty();
        assert search(q,"　 ").equals(q);
        assert search(q,"(1)").size()==1;
        Map<String,Watch> records=new HashMap<>();
        records.put("1.mp4",w);
        Watch partial=new Watch();partial.save(13,20,100,9,false);
        records.put("10.mp4",partial);
        Course course=new Course(tree,records);
        assert course.total==6 && course.done==1 && course.part==1;
        assert course.percent()==16 && course.remaining()==4;
        assert new Course(Collections.emptyList(),records).percent()==0;
        assert new Course(q.subList(0,1),records).percent()==100;
        assert course.percent()==16 && search(q,"中文").size()==1;
        Watch manual=new Watch();manual.done=true;
        Map<String,Watch> skipped=new HashMap<>();
        skipped.put(q.get(0).id,manual);
        skipped.put(q.get(1).id,manual);
        assert recent(q,skipped)==2;
        Watch reviewing=new Watch();reviewing.done=true;
        reviewing.save(13,20,100,9,false);
        skipped.put(q.get(0).id,reviewing);
        assert recent(q,skipped)==0;
        records.put("中文.mkv",manual);
        Course marked=new Course(tree,records);
        assert marked.done==2 && marked.part==1 && marked.percent()==33 && marked.remaining()==3;
        assert marked.latest==course.latest && marked.recent.equals(course.recent);
        manual.done=false;
        assert new Course(tree,records).remaining()==4;
        manual.done=true;
        manual.save(300,500,1400,300,false);
        assert manual.done && manual.plays==0 && manual.start()==300;
        manual.save(500,500,1500,200,true);
        assert manual.done && manual.plays==1;
        System.out.println("PASS manual completion, recent playback isolation and real view count");
        assert episodeTitle("01 Excuse me!.mp4",1).equals("Excuse me!");
        assert episodeTitle("02 新概念 第1课.MP4",1).equals("02 新概念 第1课");
        assert episodeTitle("2.mp4",2).equals("2");
        assert episodeTitle("01.part.2.mp4",1).equals("01.part.2");
        assert matchesAll("第3课/问候 HELLO.mp4",keywords(" hello　 问候 "));
        System.out.println("PASS course-level progress, repeat views, partial and empty folders");
        System.out.println("PASS completion count, tap zones, all-keyword path search");
        assert next(q,3,true)==4 && next(q,3,false)==-1 && next(q,5,true)==-1;
        assert releaseAtEnd(false, -1) && !releaseAtEnd(true,-1) && !releaseAtEnd(false,4);
        Node first=new Node("A/2","2.mp4",false),second=new Node("B/2","2.mp4",false);
        List<Node> across=Arrays.asList(first,dir("B"),second,file("3.mp4"));
        Map<String,Set<String>> tags=new HashMap<>();
        tags.put("3.mp4",new HashSet<>(Arrays.asList("复习","例题")));
        tags.put(first.id,Collections.singleton("复习"));
        List<Node> filtered=tagged(across,tags,"复习");
        assert filtered.size()==2 && filtered.get(0)==first && filtered.get(1).id.equals("3.mp4");
        assert next(filtered,0,true)==1 && next(filtered,1,true)==-1;
        assert tagged(across,tags,"").size()==3 && tagged(across,tags,"无").isEmpty();
        assert tagged(across,tags,"例题").size()==1;
        assert sleepMillis("","08")==8000 && sleepMillis("90","")==5400000;
        assert sleepMillis("1","30")==90000 && sleepMillis("0","0")==0;
        assert sleepMillis("-5","")==0 && sleepMillis("0","60")==0;
        assert sleepMillis("999999999999999","")==0;
        Slide left=new Slide(70,400,1000,80,35);
        assert left.brightness && left.percent(190,600)==100 && left.percent(700,600)==5;
        Slide right=new Slide(500,200,1000,90,50);
        assert !right.brightness && right.percent(320,600)==20 && right.percent(900,600)==0;
        assert right.percent(-100,600)==100 && right.percent(200,600)==50;
        System.out.println("PASS full-screen left/right controls and brightness/volume bounds");
        assert sliderValue(5,100,10,60000)==0;
        assert sliderValue(30,100,10,60000)==15000;
        assert sliderValue(100,100,10,60000)==60000;
        assert sliderValue(5,10,8,90)==0;
        assert sliderValue(180,360,0,450)==225;
        System.out.println("PASS drag, tap, clamping and mapping to playlist positions");
        System.out.println("PASS filtered order, same-name isolation, multi-tag matches, timer bounds");
        System.out.println("PASS depth, traversal, natural order, no dedup, folder boundaries, watch state, autoplay");
        if(args.length>0 && !args[0].isEmpty()){
            List<Node> all=scan(args[0],CoreTest::disk);
            int n=videos(all).size();
            System.out.println("Course: "+n+" videos / "+(all.size()-n)+" folders");
            assert n==452 && all.size()==525;
        }
    }
}
