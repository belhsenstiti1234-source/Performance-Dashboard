package app;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.time.LocalDate;
import static org.junit.jupiter.api.Assertions.*;

class DashboardTest {
    @TempDir Path dir;
    Score good=Score.calculate(1,360,0,0,0,1395,420,2,false,true,4,false,2000,4);
    Score low=Score.calculate(2,0,0,0,0,0,0,0,false,false,0,false,500,4);

    @Test void limits() {
        assertEquals(10000,good.raw());
        assertEquals(10800,good.total());
        assertTrue(good.stable());
        assertEquals(0,low.total());
        assertEquals(0,low.extra());
        assertEquals(70,Score.multiplier(60));
        assertEquals(80,Score.multiplier(61));
        assertEquals(1500,Score.sleepPoints(5,0,600));
        assertEquals(0,Score.sleepPoints(5,0,601));
    }
    @Test void archive() throws Exception {
        Path db=dir.resolve("dashboard.db"), txt=dir.resolve("scores30.txt");
        Files.writeString(txt,"40.00% (+)\n".repeat(30)+"STREAK: 4\n");
        var today=LocalDate.now();
        try(var store=new Store(db,txt)) {
            assertEquals(4000,store.load().stats(30).mean());
            store.save(today,good,"A",null);
            store.save(today.minusDays(1),good,"B",null);
            assertEquals(6,store.load().streak());
            store.save(today.minusDays(1),low,"C","B");
            assertEquals(3,store.load().streak());
            assertThrows(Exception.class,()->store.save(today,low,"D",null));
            assertEquals("A",store.form(today));
            store.load().write(txt);
            assertEquals(store.load(),History.read(txt));
        }
        Files.delete(txt);
        try(var store=new Store(db,txt)) {
            assertEquals(3,store.load().streak());
            for(int i=2;i<=32;i++) store.save(today.minusDays(i),good,"day",null);
            assertEquals("day",store.form(today.minusDays(32)));
            assertEquals(30,store.load().days().size());
            assertTrue(Files.exists(dir.resolve("dashboard.db.bak")));
        }
    }
}
