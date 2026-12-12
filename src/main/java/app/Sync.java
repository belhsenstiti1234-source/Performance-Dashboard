package app;

import java.nio.file.*;
import java.sql.*;
import java.util.*;
import java.time.LocalDate;
import static app.Cloud.json;

final class Sync {
    record Day(int score,int clean,int minutes,int stable,String form) {
        Day {
            if(score<0||score>999999||clean<0||clean>1||minutes<0||minutes>1440||
               stable<0||stable>1||(form!=null&&(form.isBlank()||form.length()>8192)))
                throw new IllegalArgumentException();
        }
        boolean sameStats(Day other) {
            return other!=null && score==other.score && clean==other.clean && minutes==other.minutes;
        }
    }
    record Remote(Day day,String revision){}
    interface Server {
        String origin() throws Exception;
        void first(String history) throws Exception;
        Map<String,Remote> read() throws Exception;
        boolean write(String date, Day value,String revision) throws Exception;
    }
    enum Action { PUSH, PULL, EQUAL, CONFLICT }
    static Action decide(Day last,Day here,Day there) {
        if(there==null) return last==null?Action.PUSH:Action.CONFLICT;
        if(there.form()==null) return there.sameStats(here)?Action.PUSH:Action.CONFLICT;
        if(there.equals(here)) return Action.EQUAL;
        if(here==null || here.equals(last)) return Action.PULL;
        return there.equals(last)?Action.PUSH:Action.CONFLICT;
    }
    static void bind(Connection db,String uid) throws Exception {
        UUID.fromString(uid);
        try(var st=db.createStatement()) {
            st.execute("pragma busy_timeout=5000");
            st.execute("create table if not exists sync_owner(id integer primary key check(id=1),uid text not null)");
            st.execute("create table if not exists synced(date text primary key, score integer, clean integer, minutes integer, stable integer, form text)");
        }
        try(var p=db.prepareStatement("insert or ignore into sync_owner values(1,?)")){
            p.setString(1,uid); p.executeUpdate();
        }
        if(!uid.equals(json(db,"select uid from sync_owner")))
            throw new IllegalStateException("Diese Datei ist mit einem anderen Konto verbunden. Kein Abgleich.");
    }
    static String origin(Connection db)throws SQLException {
        return json(db,"""
            select json_array(best7,best30,streak,(select json_group_array(json_array(score,clean,minutes))
            from (select * from legacy order by position))) from baseline
            """);
    }
    static boolean empty(Connection db)throws SQLException {
        return "0".equals(json(db,"select best7+best30+streak+(select count(*) from legacy where score<>0 or minutes<>0 or clean<>1) from baseline"));
    }
    static void restore(Connection db,String value)throws Exception {
        if(value.length()>20000 || !"1".equals(json(db,"""
            with h(v) as (values (?))
            select json_array_length(v)=4 and json_array_length(v,'$[3]')=30
              and (select count(*) from json_each(v) where key<3 and type='integer' and value between 0 and 999999)=3
              and (select count(*) from json_each(v,'$[3]') where json_array_length(value)=3
                and value->>0 between 0 and 999999 and value->>1 in (0,1) and value->>2 between 0 and 1440)=30 from h
            """,value))) throw new IllegalArgumentException();
        try(var p=db.prepareStatement("update baseline set best7=?1->>0,best30=?1->>1,streak=?1->>2")){
            p.setString(1,value); p.executeUpdate();
        }
        try(var p=db.prepareStatement("insert or replace into legacy select key+1,value->>0,value->>1,value->>2 from json_each(?,'$[3]')")){
            p.setString(1,value); p.executeUpdate();
        }
        if(!value.equals(origin(db))) throw new IllegalArgumentException();
    }
    static Map<String,Day> rows(Connection db,String table)throws SQLException {
        var result=new TreeMap<String,Day>();
        try(var st=db.createStatement();var r=st.executeQuery("select date,score,clean,minutes,stable,form from "+table)) {
            while(r.next()) result.put(LocalDate.parse(r.getString(1)).toString(),new Day(r.getInt(2),r.getInt(3),r.getInt(4),r.getInt(5),r.getString(6)));
        }
        return result;
    }
    static void put(Connection db,String table,String date,Day d)throws SQLException {
        try(var p=db.prepareStatement("insert or replace into "+table+"(date,score,clean,minutes,stable,form) values(?,?,?,?,?,?)")){
            p.setString(1,date);p.setInt(2,d.score);p.setInt(3,d.clean);p.setInt(4,d.minutes);
            p.setInt(5,d.stable);p.setString(6,d.form);p.executeUpdate();
        }
    }
    record Result(int up,int down,List<String> conflicts,boolean restored){}
    static Result run(Path file,String user,Server server)throws Exception {
        try(var db=DriverManager.getConnection("jdbc:sqlite:"+file)){
            bind(db,user);
            var here=rows(db,"days");
            var last=rows(db,"synced");
            var local=origin(db);
            var remote=server.origin();
            boolean restore=remote!=null && empty(db) && !remote.equals(local);
            var conflicts=new ArrayList<String>();
            if(remote==null && !empty(db)) server.first(local);
            else if(remote!=null && !restore && !local.equals(remote)) conflicts.add("Ausgangsbestand");
            var cloud=server.read();
            var keys=new TreeSet<>(here.keySet());keys.addAll(cloud.keySet());
            var pulls=new TreeMap<String,Day>();
            var confirmed=new TreeMap<String,Day>();
            int up=0;
            for(var key:keys){
                var row=cloud.get(key);
                var there=row==null?null:row.day;
                var day=here.get(key);
                switch(decide(last.get(key),day,there)){
                    case PUSH -> {
                        if(server.write(key,day,row==null?null:row.revision)){up++;confirmed.put(key,day);}
                        else conflicts.add(key);
                    }
                    case EQUAL -> {if(!day.equals(last.get(key))) confirmed.put(key,day);}
                    case PULL -> {pulls.put(key,there);confirmed.put(key,there);}
                    case CONFLICT -> conflicts.add(key);
                }
            }
            if(restore||!pulls.isEmpty()){
                var backup=file.resolveSibling("vor-sync-"+System.currentTimeMillis()+".db");
                try(var st=db.createStatement()){st.execute("vacuum into '"+backup.toString().replace("'","''")+"'");}
            }
            db.setAutoCommit(false);
            try {
                // Lock before re-reading so local edits during a request survive.
                try(var st=db.createStatement()){st.executeUpdate("update sync_owner set id=id where id=1");}
                if(!rows(db,"days").equals(here)||!origin(db).equals(local)||!rows(db,"synced").equals(last))
                    throw new IllegalStateException("Lokal geändert. Erneuter Abgleich folgt.");
                if(restore) restore(db,remote);
                for(var e:pulls.entrySet()) put(db,"days",e.getKey(),e.getValue());
                for(var e:confirmed.entrySet()) put(db,"synced",e.getKey(),e.getValue());
                db.commit();
            } catch(Exception e){db.rollback();throw e;}
            return new Result(up,pulls.size(),conflicts,restore);
        }
    }
}
