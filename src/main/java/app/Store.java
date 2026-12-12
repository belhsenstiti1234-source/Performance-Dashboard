package app;

import java.nio.file.*;
import java.sql.*;
import java.time.LocalDate;
import java.util.*;

final class Store implements AutoCloseable {
    private final Connection db;
    private final Path path;

    Store(Path path, Path legacy) throws Exception {
        this.path=path;
        db=DriverManager.getConnection("jdbc:sqlite:"+path);
        try (var st=db.createStatement()) {
            db.setAutoCommit(false);
            st.execute("CREATE TABLE IF NOT EXISTS baseline(best7 INTEGER,best30 INTEGER,streak INTEGER)");
            st.execute("CREATE TABLE IF NOT EXISTS legacy(position INTEGER PRIMARY KEY,score INTEGER,clean INTEGER,minutes INTEGER)");
            st.execute("CREATE TABLE IF NOT EXISTS days(date TEXT PRIMARY KEY, score INTEGER, clean INTEGER, minutes INTEGER, stable INTEGER, form TEXT NOT NULL)");
            boolean empty;
            try(var r=st.executeQuery("SELECT count(*) FROM baseline")) { empty=r.next() && r.getInt(1)==0; }
            if(empty) {
                History h=History.read(legacy);
                st.executeUpdate("INSERT INTO baseline VALUES("+h.best7()+","+h.best30()+","+h.streak()+")");
                try(var p=db.prepareStatement("INSERT INTO legacy VALUES(?,?,?,?)")) {
                    int i=0;
                    for(var d:h.days()) {
                        p.setInt(1,++i); p.setInt(2,d.score()); p.setBoolean(3,d.clean()); p.setInt(4,d.minutes());
                        p.executeUpdate();
                    }
                }
            }
            db.commit();
            db.setAutoCommit(true);
        } catch(Exception e) { db.rollback(); db.close(); throw e; }
    }

    private Boolean latestStable;
    private List<LocalDate> dates=List.of();
    static final LocalDate START=LocalDate.of(2026,11,12), END=START.plusDays(29);
    boolean dated(){return !dates.isEmpty();}
    LocalDate date(int i){return dates.get(i);}
    boolean archived(LocalDate day){return dated()&&!day.isBefore(START)&&!day.isAfter(END);}
    // Match only the confirmed source series. Do not assign arbitrary imports or
    // empty placeholder rows to this calendar window.
    static boolean known(List<History.Day> rows) {
        String values=String.join(",",rows.stream().map(d->Integer.toString(d.score())).toList());
        try {
            var hash=java.security.MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(hash.digest(values.getBytes(java.nio.charset.StandardCharsets.US_ASCII)))
                .equals("eb0543184d7c8b11e984831ebd90961684eda27bddca19cb0dfaf9558e008f05");
        } catch(java.security.NoSuchAlgorithmException e){throw new AssertionError(e);}
    }

    Boolean latestStable() { return latestStable; }

    History load() throws SQLException {
        var rows=new ArrayList<History.Day>();
        try(var st=db.createStatement()) {
            try(var r=st.executeQuery("SELECT score,clean,minutes FROM legacy ORDER BY position")) {
                while(r.next()) rows.add(new History.Day(r.getInt(1),r.getBoolean(2),r.getInt(3)));
            }
            History h;
            try(var r=st.executeQuery("SELECT * FROM baseline")) {
                if(!r.next() || rows.size()!=30) throw new SQLException("Unvollständige Ausgangsdaten");
                h=new History(List.copyOf(rows),r.getInt(1),r.getInt(2),r.getInt(3));
            }
            var timeline=new ArrayList<LocalDate>();
            if(known(rows))for(int i=0;i<30;i++)timeline.add(START.plusDays(i));
            // Änderungen an alten Tagen wirken sich auch auf spätere Rekorde und Streaks aus.
            try(var r=st.executeQuery("SELECT score,clean,minutes,stable,date FROM days ORDER BY date")) {
                Boolean stable=null;
                while(r.next()) {
                    if(!timeline.isEmpty()){
                        var day=LocalDate.parse(r.getString(5));
                        // Confirmed archive including Dec 8 takes precedence. Keep original SQL records.
                        if(!day.isAfter(END)) continue;
                        timeline.removeFirst();timeline.add(day);
                    }
                    stable=r.getBoolean(4);
                    h=h.append(new History.Day(r.getInt(1),r.getBoolean(2),r.getInt(3)),stable);
                }
                latestStable=stable;dates=List.copyOf(timeline);
            }
            return h;
        }
    }

    String form(LocalDate date) throws SQLException {
        try(var p=db.prepareStatement("SELECT form FROM days WHERE date=?")) {
            p.setString(1,date.toString());
            try(var r=p.executeQuery()) { return r.next()?r.getString(1):null; }
        }
    }

    void save(LocalDate date, Score score, String form, String original) throws Exception {
        if(date.isAfter(LocalDate.now())) throw new IllegalArgumentException("Datum liegt in der Zukunft.");
        Path backup=path.resolveSibling("dashboard.db.bak");
        Path temp=Files.createTempFile(path.toAbsolutePath().getParent(),"dashboard.db",".tmp");
        try(var st=db.createStatement()) {
            st.execute("VACUUM INTO '"+temp.toString().replace("'","''")+"'");
            Files.move(temp,backup,StandardCopyOption.REPLACE_EXISTING);
        } finally { Files.deleteIfExists(temp); }
        db.setAutoCommit(false);
        try(var p=db.prepareStatement("INSERT OR REPLACE INTO days VALUES(?,?,?,?,?,?)")) {
            if(!Objects.equals(original,form(date))) throw new SQLException("Eintrag wurde geändert. Bitte neu öffnen.");
            p.setString(1,date.toString()); p.setInt(2,score.total()); p.setBoolean(3,score.clean()>0);
            p.setInt(4,score.minutes()); p.setBoolean(5,score.stable()); p.setString(6,form);
            p.executeUpdate();
            db.commit();
        } catch(Exception e) { db.rollback(); throw e; }
        finally { db.setAutoCommit(true); }
    }

    @Override public void close() throws SQLException { db.close(); }
}
