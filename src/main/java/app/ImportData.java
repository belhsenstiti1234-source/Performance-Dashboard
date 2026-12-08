package app;
import java.nio.file.*;
import java.sql.*;
import javafx.scene.control.*;
import javafx.stage.*;

final class ImportData {
    static boolean prepare(Stage window, Path db) throws Exception {
        if (Files.exists(db)) return true;
        var choose = new ButtonType("Datenbank auswählen");
        var fresh = new ButtonType("Leer starten");
        var dialog = new Alert(Alert.AlertType.CONFIRMATION,
            "Schließe zuerst das alte Dashboard. Wähle dann dashboard.db aus deinem bisherigen Projektordner. Die App übernimmt eine Kopie und lässt das Original unverändert.",
            choose, fresh, ButtonType.CANCEL);
        dialog.setTitle("Performance Dashboard");
        dialog.setHeaderText("Bisherige Tageswerte übernehmen?");
        var answer = dialog.showAndWait().orElse(ButtonType.CANCEL);
        if (answer == fresh) return true;
        if (answer != choose) return false;
        var picker = new FileChooser();
        picker.setTitle("Bisherige dashboard.db auswählen");
        picker.getExtensionFilters().add(new FileChooser.ExtensionFilter("Dashboard-Datenbank", "*.db","*.db.bak"));
        var desktop = Path.of(System.getProperty("user.home"),"Desktop","Performance-Dashboard");
        if(Files.isDirectory(desktop)) picker.setInitialDirectory(desktop.toFile());
        var source = picker.showOpenDialog(window);
        if(source == null) return false;
        var tmp = Files.createTempFile(db.getParent(),"import-", ".tmp");
        try {
            try(var conn=DriverManager.getConnection("jdbc:sqlite:"+source.toPath().toUri().toASCIIString()+"?mode=ro");
                var st=conn.createStatement()) {
                try(var r=st.executeQuery("PRAGMA integrity_check")) {
                    if(!r.next() || !"ok".equals(r.getString(1))) throw new SQLException("Datenbank beschädigt.");
                }
                try(var r=st.executeQuery("SELECT count(*) FROM legacy")) {
                    if(!r.next() || r.getInt(1)!=30) throw new SQLException("Ungültiger Ausgangsbestand.");
                }
                st.executeQuery("SELECT date,score,clean,minutes,stable,form FROM days LIMIT 1").close();
                st.executeQuery("SELECT best7,best30,streak FROM baseline").close();
                st.execute("VACUUM INTO '"+tmp.toString().replace("'","''")+"'");
            }
            try(var check=new Store(tmp,db.resolveSibling("scores30.txt"))) { check.load(); }
            Path config=source.toPath().resolveSibling("private.properties");
            Path target=db.resolveSibling("private.properties");
            if(Files.isRegularFile(config) && !Files.exists(target)) Files.copy(config,target);
            Files.move(tmp,db);
            return true;
        } finally { Files.deleteIfExists(tmp); }
    }
}
