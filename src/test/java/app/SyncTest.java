package app;
import java.nio.file.*;
import java.sql.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class SyncTest {
    @TempDir Path dir;
    final String uid=UUID.randomUUID().toString(),date="2026-12-08";
    static class Fake implements Sync.Server {
        Map<String,Sync.Remote> cloud=new TreeMap<>();
        String first;
        boolean race;
        public String origin(){return first;}
        public void first(String h){first=h;}
        public Map<String,Sync.Remote> read(){return Map.copyOf(cloud);}
        public boolean write(String date,Sync.Day d,String rev){
            if(race)return false;
            if(rev!=null)assertEquals(cloud.get(date).revision(),rev);
            cloud.put(date,new Sync.Remote(d,UUID.randomUUID().toString()));return true;
        }
    }
    Fake remote=new Fake();
    Path file(String name)throws Exception{
        var f=dir.resolve(name+".db");
        try(var store=new Store(f,dir.resolve("missing"))){store.load();}
        return f;
    }
    Connection db(Path path)throws Exception{return DriverManager.getConnection("jdbc:sqlite:"+path);}
    void change(Path path,int n)throws Exception{
        try(var db=db(path)){Sync.put(db,"days",date,new Sync.Day(n,0,50,0,"day"+n));}
    }
    @Test void migratePullAndConflict()throws Exception{
        var a=file("a");var b=file("b");change(a,2235);
        remote.cloud.put(date,new Sync.Remote(new Sync.Day(2235,0,50,0,null),"old"));
        assertEquals(1,Sync.run(a,uid,remote).up());
        assertEquals(1,Sync.run(b,uid,remote).down());
        change(b,3000);assertEquals(1,Sync.run(b,uid,remote).up());
        assertEquals(1,Sync.run(a,uid,remote).down());
        change(a,4500);change(b,4600);
        Sync.run(a,uid,remote);
        assertEquals(List.of(date),Sync.run(b,uid,remote).conflicts());
        try(var db=db(b)){assertEquals(4600,Sync.rows(db,"days").get(date).score());}
        assertEquals(4500,remote.cloud.get(date).day().score());
    }
    @Test void oldHistory()throws Exception{
        var a=file("a");var b=file("b");
        try(var db=db(a);var st=db.createStatement()){
            st.execute("update legacy set score=1234 where position=1");
            st.execute("update baseline set best7=8765,streak=4");
        }
        Sync.run(a,uid,remote);
        assertTrue(Sync.run(b,uid,remote).restored());
        try(var db=db(b)){assertEquals(remote.first,Sync.origin(db));}
        try(var store=new Store(b,dir.resolve("missing"))){
            var h=store.load();assertEquals(8765,h.best7());assertEquals(4,h.streak());assertEquals(1234,h.days().getFirst().score());
        }
    }
    @Test void rejectOtherAccount()throws Exception{
        var a=file("a");Sync.run(a,uid,remote);change(a,4500);
        assertThrows(IllegalStateException.class,()->Sync.run(a,UUID.randomUUID().toString(),remote));
        assertTrue(remote.cloud.isEmpty());
    }
    @Test void concurrentWrite()throws Exception{
        var a=file("a");change(a,5200);
        remote.race=true;assertEquals(List.of(date),Sync.run(a,uid,remote).conflicts());
        remote.race=false;assertEquals(1,Sync.run(a,uid,remote).up());
        assertEquals(0,Sync.run(a,uid,remote).up());
    }
    @Test void corruptOriginRollsBack()throws Exception{
        var a=file("a");remote.first="[4,3,2,[]]";
        assertThrows(IllegalArgumentException.class,()->Sync.run(a,uid,remote));
        try(var db=db(a)){assertTrue(Sync.empty(db));}
    }
    @Test void transferFormat()throws Exception{
        try(var db=db(file("a"))){
            String data=Cloud.payload(db,date,new Sync.Day(2235,0,50,1,"W2;1"));
            assertEquals("22.35",Cloud.json(db,"select ?->>'score'",data));
            assertEquals("false",Cloud.json(db,"select json_type(?,'$.clean')",data));
        }
    }
}
