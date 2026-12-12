package app;

import javafx.application.Platform;
import javafx.scene.control.*;
import javafx.stage.Stage;
import java.io.*;
import java.net.*;
import java.net.http.*;
import java.nio.file.*;
import java.security.*;
import java.time.Duration;
import java.util.*;

final class Updates {
    private static final String BASE = "https://github.com/belhsenstiti1234-source/Performance-Dashboard/releases/";
    private static final String SETUP = "Performance-Dashboard-Setup.exe";
    static final String VERSION = version();
    private final Stage owner;
    private final Button check = new Button("Updates prüfen");
    private boolean busy;

    Updates(Stage owner) {
        this.owner = owner;
        check.getStyleClass().add("soft");
        check.setOnAction(e -> check(true));
    }

    Button button() { return check; }

    private static String version() {
        try (var in = Updates.class.getResourceAsStream("/version.txt")) {
            return new String(Objects.requireNonNull(in).readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).trim();
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }

    record Release(String version, String sha) {
        Release {
            if (version == null || !version.matches("[0-9]{1,6}([.][0-9]{1,6}){2}")
                    || sha == null || !sha.matches("[a-f0-9]{64}"))
                throw new IllegalArgumentException("Ungültige Versionsdatei");
        }

        boolean newerThan(String current) {
            var a = version.split("[.]");
            var b = current.split("[.]");
            for (int i=0; i<3; i++) {
                int cmp = Integer.compare(Integer.parseInt(a[i]),Integer.parseInt(b[i]));
                if (cmp != 0) return cmp > 0;
            }
            return false;
        }
    }

    static Release parse(InputStream input) throws IOException {
        byte[] bytes = input.readNBytes(2049);
        if (bytes.length > 2048) throw new IOException("Versionsdatei zu groß");
        Properties props = new Properties();
        props.load(new ByteArrayInputStream(bytes));
        return new Release(props.getProperty("version"), props.getProperty("sha256"));
    }

    private static InputStream fetch(String path) throws Exception {
        var client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10))
                .followRedirects(HttpClient.Redirect.NORMAL).build();
        var request = HttpRequest.newBuilder(URI.create(BASE+path))
                .timeout(Duration.ofSeconds(45)).header("User-Agent","PerformanceDashboard/"+VERSION).build();
        var response = client.send(request,HttpResponse.BodyHandlers.ofInputStream());
        if (response.statusCode()!=200 || !"https".equals(response.uri().getScheme())) {
            response.body().close();
            throw new IOException("GitHub HTTP "+response.statusCode());
        }
        return response.body();
    }

    static void verifiedCopy(InputStream input, Path output, String expected) throws Exception {
        var digest=MessageDigest.getInstance("SHA-256");
        try (var out=Files.newOutputStream(output,StandardOpenOption.CREATE_NEW)) {
            byte[] buffer=new byte[65536];
            long size=0;
            for(int n;(n=input.read(buffer))!=-1;) {
                size+=n;
                if(size>250_000_000L) throw new IOException("Download zu groß");
                digest.update(buffer,0,n);
                out.write(buffer,0,n);
            }
            if(size==0 || !HexFormat.of().formatHex(digest.digest()).equals(expected))
                throw new IOException("Prüfsumme stimmt nicht überein");
        }
    }

    private boolean ask(String title,String message,String action) {
        var ok=new ButtonType(action);
        var dialog=new Alert(Alert.AlertType.CONFIRMATION,message,ok,ButtonType.CANCEL);
        dialog.initOwner(owner);
        dialog.setTitle("Performance Dashboard");
        dialog.setHeaderText(title);
        return dialog.showAndWait().orElse(ButtonType.CANCEL)==ok;
    }

    private void info(String message) {
        var alert=new Alert(Alert.AlertType.INFORMATION,message);
        alert.initOwner(owner);
        alert.setHeaderText("Performance Dashboard "+VERSION);
        alert.show();
    }

    private void status(String text,boolean working) {
        busy=working;
        check.setText(text);
        check.setDisable(working);
    }

    void check(boolean manual) {
        if(busy) return;
        status("Prüfe …",true);
        Thread.startVirtualThread(()->{
            try(var in=fetch("latest/download/update.properties")) {
                var release=parse(in);
                Platform.runLater(()->{
                    status("Updates prüfen",false);
                    if(!owner.isShowing()) return;
                    if(!release.newerThan(VERSION)) {
                        if(manual) info("Keine neuere Version verfügbar. GitHub meldet Version "+release.version()+".");
                    } else if(ask("Version "+release.version()+" verfügbar",
                            "Installiert ist "+VERSION+". Das Windows-Setup von GitHub herunterladen und prüfen? Deine Daten bleiben lokal.",
                            "Herunterladen")) download(release);
                });
            } catch(Exception e) {
                Platform.runLater(()->{
                    status("Updates prüfen",false);
                    if(manual) info("Update-Prüfung nicht möglich. Bitte später erneut versuchen.\n"+e.getMessage());
                });
            }
        });
    }

    private void download(Release release) {
        status("Lade Update …",true);
        Thread.startVirtualThread(()->{
            try {
                Path dir=Files.createTempDirectory("PerformanceDashboard-");
                Path setup=dir.resolve(SETUP);
                try(var in=fetch("download/v"+release.version()+"/"+SETUP)) {
                    verifiedCopy(in,setup,release.sha());
                } catch(Exception e) {
                    Files.deleteIfExists(setup);
                    Files.deleteIfExists(dir);
                    throw e;
                }
                Platform.runLater(()->{
                    status("Updates prüfen",false);
                    if(owner.isShowing() && ask("Update geprüft",
                            "Dashboard schließen und Setup starten? Ungespeicherte Eingaben gehen verloren. Schließe auch weitere Dashboard-Fenster.",
                            "Schließen und installieren")) {
                        try {
                            new ProcessBuilder(setup.toString()).directory(dir.toFile()).start();
                            Platform.exit();
                        } catch(IOException e) { info("Setup konnte nicht starten.\n"+setup); }
                    } else {
                        try { Files.deleteIfExists(setup); Files.deleteIfExists(dir); } catch(IOException ignored) {}
                    }
                });
            } catch(Exception e) {
                Platform.runLater(()->{
                    status("Updates prüfen",false);
                    info("Update abgebrochen. Die installierte Version bleibt erhalten.\n"+e.getMessage());
                });
            }
        });
    }
}
