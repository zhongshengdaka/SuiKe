package cn.study.player;
import java.io.*;
import java.nio.charset.StandardCharsets;

public class UpdateTest {
    public static void main(String[] args)throws Exception{
        String digest="ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad";
        String info="version=1.4.0\ncode=5\nsize=3\nsha256="+digest+"\nnotes=晴空蓝";
        Release r=Release.parse(info);
        assert Release.parse(info.replace("1.4.0","1.5.1")+"\nfile=KouDai1.5.apk").file.equals("KouDai1.5.apk");
        assert Release.parse(info.replace("1.4.0","1.10.3")).file.equals("KouDai1.10.apk");
        assert r.newer(4) && !r.newer(5) && !r.newer(6);
        assert r.notes.equals("晴空蓝") && !r.prompt(4,5,0,10);
        assert r.prompt(4,3,0,10) && !r.prompt(4,3,100,99);
        assert Release.due(0,3) && !Release.due(1,2000) && Release.due(1,86400001);
        for(String invalid:new String[]{"",info.replace("size=3","size=-1"),info.replace("size=3","size=90000000"),
                info+"\nfile=../other.apk",info+"\nfile=KouDai1.5.apk",
                info.replace("1.4.0","../other"),info.replace(digest,"abc")}){
            try{Release.parse(invalid);throw new AssertionError(invalid);}
            catch(IllegalArgumentException expected){}
        }
        for(String payload:new String[]{"ab","abd","abcd","abc"}){
            try{
                r.copyVerified(new ByteArrayInputStream(payload.getBytes(StandardCharsets.UTF_8)),new ByteArrayOutputStream());
                assert payload.equals("abc");
            }catch(IOException e){assert !payload.equals("abc");}
        }
        if(args.length==2){
            try(InputStream in=new FileInputStream(args[0]);InputStream apk=new FileInputStream(args[1])){
                Release release=Release.parse(new String(in.readAllBytes(),StandardCharsets.UTF_8));
                assert new File(args[1]).getName().equals(release.file);
                release.copyVerified(apk,OutputStream.nullOutputStream());
                System.out.println("PASS release "+release.version+" ("+release.code+") matches APK");
            }
        }
        System.out.println("PASS update parsing, bounds, cooldown, skipped releases, corrupted/truncated downloads");
    }
}
