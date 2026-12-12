package app;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import java.time.LocalDate;
class ArchiveTest {
    @Test void confirmedRange() {
        assertEquals(LocalDate.of(2026,12,11),Store.END);
        assertEquals(LocalDate.of(2026,12,8),Store.START.plusDays(26));
        assertFalse(Store.known(Collections.nCopies(30,new History.Day(0,true,0))));
    }
    @Test void updateVersion(){
        assertTrue(new Updates.Release("1.10.0","0".repeat(64)).newerThan("1.4.0"));
        assertFalse(new Updates.Release("1.3.0","0".repeat(64)).newerThan("1.4.0"));
    }
}
