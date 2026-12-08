package app;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.io.*;
import java.nio.file.*;
import static org.junit.jupiter.api.Assertions.*;

class UpdatesTest {
    private static final String SHA="ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad";
    private InputStream data(String text) { return new ByteArrayInputStream(text.getBytes()); }

    @Test void numericVersions() throws Exception {
        var r=Updates.parse(data("version=1.10.0\nsha256="+SHA));
        assertTrue(r.newerThan("1.9.9"));
        assertFalse(r.newerThan("1.10.0"));
        assertFalse(r.newerThan("2.0.0"));
        assertThrows(IllegalArgumentException.class,()->new Updates.Release("../download",SHA));
        assertThrows(IllegalArgumentException.class,()->new Updates.Release("1.1.1","bad"));
        assertThrows(IOException.class,()->Updates.parse(data("x".repeat(2050))));
    }

    @Test void checksDownloads(@TempDir Path dir) throws Exception {
        Updates.verifiedCopy(data("abc"),dir.resolve("valid"),SHA);
        assertEquals("abc",Files.readString(dir.resolve("valid")));
        assertThrows(IOException.class,()->Updates.verifiedCopy(data("abc!"),dir.resolve("bad"),SHA));
    }
}
