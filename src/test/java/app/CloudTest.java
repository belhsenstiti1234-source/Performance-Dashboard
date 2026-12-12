package app;
import java.sql.DriverManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;

class CloudTest {
    @Test void onlyDatedScores(@TempDir Path dir) throws Exception {
        Path file=dir.resolve("test db.sqlite");
        try(var db=DriverManager.getConnection("jdbc:sqlite:"+file);var s=db.createStatement()){
            s.execute("create table days(date text, score integer, clean integer, minutes integer, form text)");
            assertEquals("[]",Cloud.snapshot(db));
            s.execute("insert into days values('2026-12-10',8550,1,120,'private')");
        }
        try(var db=DriverManager.getConnection("jdbc:sqlite:"+file.toUri()+"?mode=ro")){
            assertEquals("[{\"score_date\":\"2026-12-10\",\"score\":85.5,\"clean\":true,\"deep_work_minutes\":120}]",Cloud.snapshot(db));
        }
    }
    @Test void escapesCredentials() throws Exception {
        try(var db=DriverManager.getConnection("jdbc:sqlite::memory:")){
            String value="test\"\\\nö";
            String body=Cloud.json(db,"select json_object('password',?)",value);
            assertEquals(value,Cloud.json(db,"select json_extract(?,'$.password')",body));
        }
    }
}
