package app;

import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import java.net.URI;
import java.net.http.*;
import java.nio.file.Path;
import java.sql.*;
import java.time.Duration;
import java.util.*;
import java.nio.file.Files;
import java.util.concurrent.*;
import javafx.beans.property.SimpleStringProperty;

final class Cloud implements Sync.Server {
    private static final String BASE="https://jxwcobkrecvkrlrvtlci.supabase.co";
    private static final String KEY="sb_publishable_DODaGz0ujju_fBemtpfzlw_7zfm4G3H";
    private static final String TABLE="/rest/v1/daily_scores";
    private final HttpClient http=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
    private String token;

    static String json(Connection db,String sql,String... args) throws SQLException {
        try(var p=db.prepareStatement(sql)) {
            for(int i=0;i<args.length;i++) p.setString(i+1,args[i]);
            try(var r=p.executeQuery()) { return r.next()?r.getString(1):null; }
        }
    }

    static String snapshot(Connection db) throws SQLException {
        return json(db,"""
            SELECT json_group_array(json_object(
                'score_date',date,'score',score/100.0,
                'clean',json(CASE WHEN clean THEN 'true' ELSE 'false' END),
                'deep_work_minutes',minutes))
            FROM days
            """);
    }

    private static final String ORIGIN="/rest/v1/dashboard_origin";
    private final Path file;
    private final Vault vault;
    private final Runnable changed;
    private final ScheduledExecutorService worker=Executors.newSingleThreadScheduledExecutor(
        Thread.ofPlatform().daemon().name("dashboard-sync").factory());
    final SimpleStringProperty status=new SimpleStringProperty("Lokal · Cloud einrichten");
    private String uid,refresh;
    private long expiry;
    private volatile boolean active;
    private boolean remember;
    private boolean busy;

    Cloud(Path path,Runnable changed){
        this.file=path;this.changed=changed;vault=new Vault(path);
        active=vault.exists();remember=active;
        worker.scheduleWithFixedDelay(()->Platform.runLater(this::sync),60,60,TimeUnit.SECONDS);
    }
    void close(){worker.shutdownNow();}
    private String request(String path,String method,String body)throws Exception {
        var b=HttpRequest.newBuilder(URI.create(BASE+path)).timeout(Duration.ofSeconds(20))
            .header("apikey",KEY).header("Content-Type","application/json");
        if(token!=null && !path.startsWith("/auth/v1/token") && !path.startsWith("/auth/v1/signup"))
            b.header("Authorization","Bearer "+token);
        if(body!=null)b.method(method,HttpRequest.BodyPublishers.ofString(body));
        if(path.startsWith(TABLE)&&body!=null)b.header("Prefer","return=representation");
        var response=http.send(b.build(),HttpResponse.BodyHandlers.ofString());
        int code=response.statusCode();
        if(code==409 && path.startsWith(TABLE)) return "[]";
        if(code==401)expiry=0;
        if(code/100!=2)throw new IllegalStateException(path.startsWith("/auth/")?
            "Anmeldung prüfen. HTTP "+code+" · E-Mail, Passwort oder Sitzung prüfen.":
            "Cloud HTTP "+code+" · Sync.sql und Zugriffsrechte prüfen. Lokal gespeichert.");
        return response.body();
    }
    private static Connection memory()throws SQLException{return DriverManager.getConnection("jdbc:sqlite::memory:");}
    public String origin()throws Exception{
        try(var db=memory()){
            return json(db,"select json_extract(?,'$[0].history')",request(ORIGIN+"?select=history&user_id=eq."+uid,"GET",null));
        }
    }
    public void first(String history)throws Exception{
        try(var db=memory()){
            request(ORIGIN,"POST",json(db,"select json_object('history',?)",history));
        }
    }
    public Map<String,Sync.Remote> read()throws Exception{
        var rows=new TreeMap<String,Sync.Remote>();
        try(var db=memory();var p=db.prepareStatement("""
            select value->>'score_date', round((value->>'score')*100),
            value->>'clean',value->>'deep_work_minutes',value->>'stable',value->>'entry_form',value->>'sync_rev'
            from json_each(?)
            """)){
            while(true){
                String page=request(TABLE+"?select=score_date,score,clean,deep_work_minutes,stable,entry_form,sync_rev&user_id=eq."+uid+
                    "&order=score_date.asc&limit=500"+(rows.isEmpty()?"":"&score_date=gt."+rows.lastKey()),"GET",null);
                p.setString(1,page);
                int n=0;
                try(var r=p.executeQuery()){
                    while(r.next()){
                        String day=java.time.LocalDate.parse(r.getString(1)).toString();
                        var d=new Sync.Day(r.getInt(2),r.getInt(3),r.getInt(4),r.getInt(5),r.getString(6));
                        if(rows.put(day,new Sync.Remote(d,UUID.fromString(r.getString(7)).toString()))!=null)
                            throw new SQLException();
                        n++;
                    }
                }
                if(n==0) return rows;
            }
        }
    }
    static String payload(Connection db,String date,Sync.Day d)throws SQLException{
        return json(db,"""
            select json_object('score_date',?,'score',cast(? as integer)/100.0,
              'clean',json(?),'deep_work_minutes',cast(? as integer),'stable',json(?),'entry_form',?)
            """,date,""+d.score(),""+(d.clean()==1),""+d.minutes(),""+(d.stable()==1),d.form());
    }
    public boolean write(String date,Sync.Day value,String revision)throws Exception{
        try(var db=memory()){
            String path=TABLE+"?select=score_date"+(revision==null?"":"&user_id=eq."+uid+"&score_date=eq."+date+"&sync_rev=eq."+revision);
            String reply=request(path,revision==null?"POST":"PATCH",payload(db,date,value));
            return date.equals(json(db,"select json_extract(?,'$[0].score_date')",reply));
        }
    }

    private void session(Connection db,String response,boolean keep)throws Exception{
        String user=UUID.fromString(json(db,"select json_extract(?,'$.user.id')",response)).toString();
        String access=Objects.requireNonNull(json(db,"select json_extract(?,'$.access_token')",response));
        String next=Objects.requireNonNull(json(db,"select json_extract(?,'$.refresh_token')",response));
        int ttl=Integer.parseInt(json(db,"select json_extract(?,'$.expires_in')",response));
        if(uid!=null&&!uid.equals(user))throw new IllegalStateException("Zuerst lokal abmelden.");
        try(var local=DriverManager.getConnection("jdbc:sqlite:"+file)){Sync.bind(local,user);}
        if(keep){
            try{vault.save(next);}catch(Exception e){
                throw new IllegalStateException("Windows-Sitzung konnte nicht gespeichert werden. Ohne Häkchen anmelden.");
            }
        }else vault.clear();
        uid=user;token=access;refresh=next;remember=keep;active=true;
        expiry=System.currentTimeMillis()+Math.max(1,ttl-90)*1000L;
    }
    private String exchange()throws Exception{
        if(System.currentTimeMillis()>=expiry){
            try(var db=memory()){
                String key=refresh==null?vault.read():refresh;
                session(db,request("/auth/v1/token?grant_type=refresh_token","POST",
                    json(db,"select json_object('refresh_token',?)",key)),remember);
            }
        }
        var result=Sync.run(file,uid,this);
        if(result.down()>0||result.restored()) Platform.runLater(changed);
        if(!result.conflicts().isEmpty())return "Konflikt · "+String.join(", ",result.conflicts())+" · Beide Stände erhalten.";
        return "Cloud aktuell · "+java.time.LocalTime.now().withNano(0)+" · ↑ "+result.up()+"  ↓ "+result.down();
    }
    void sync(){
        if(!active)return;
        if(busy){again=true;return;}
        submit(this::exchange);
    }
    private boolean again;
    private void submit(Callable<String> action){
        if(busy)return;
        busy=true;status.set("Cloud wird geprüft …");
        worker.execute(()->{
            String msg;
            try{msg=action.call();}
            catch(IllegalStateException e){msg=e.getMessage();}
            catch(java.io.IOException e){msg="Offline oder Sitzung fehlt · Erneuter Versuch in 60 s";}
            catch(Exception e){msg="Abgleich gestoppt · Daten prüfen ("+e.getClass().getSimpleName()+")";}
            String display=msg;
            Platform.runLater(()->{busy=false;status.set(display);if(again){again=false;sync();}});
        });
    }
    void open(Stage owner){
        var dialog=new Dialog<Void>();
        dialog.initOwner(owner);
        dialog.setTitle("Cloud · Performance Dashboard");
        var pane=dialog.getDialogPane();
        pane.getButtonTypes().add(ButtonType.CLOSE);
        var email=new TextField();
        var password=new PasswordField();
        var keep=new CheckBox("Auf diesem Windows-Konto angemeldet bleiben");
        keep.setSelected(System.getProperty("os.name").startsWith("Windows"));
        var state=new Label();state.textProperty().bind(status);state.setWrapText(true);
        var info=new Label("Die erste Anmeldung verbindet diese Datei fest mit einem Konto. "
            +"Der Abgleich überträgt Tagesformulare einschließlich Schlafzeiten und Gewohnheiten, Scores und den alten Verlauf. "
            +"Bei Konflikten bleiben beide Versionen erhalten. Abmelden stoppt den Abgleich auf diesem PC.");
        info.setWrapText(true);
        var login=new Button("Anmelden & abgleichen");
        var register=new Button("Registrieren");
        var now=new Button("Jetzt abgleichen");
        var logout=new Button("Lokal abmelden");
        now.setOnAction(e->sync());
        logout.setOnAction(e->submit(()->{
            vault.clear();active=false;refresh=token=uid=null;expiry=0;
            return "Lokal abgemeldet · Daten bleiben auf diesem PC.";
        }));
        for(var b:List.of(login,register))b.setOnAction(e->{
            if(busy)return;
            String address=email.getText().strip(),secret=password.getText();
            if(address.isBlank()||secret.isEmpty()){status.set("Bitte E-Mail und Passwort eingeben.");return;}
            boolean signup=b==register,save=keep.isSelected();
            password.clear();
            submit(()->{
                try(var db=memory()){
                    String auth=request(signup?"/auth/v1/signup":"/auth/v1/token?grant_type=password","POST",
                        json(db,"select json_object('email',?,'password',?)",address,secret));
                    if(signup)return "Postfach prüfen und danach anmelden.";
                    session(db,auth,save);
                }
                return exchange();
            });
        });
        var box=new VBox(10,state,info,new Label("E-Mail"),email,new Label("Passwort"),password,keep,
            new javafx.scene.layout.HBox(10,login,register),new javafx.scene.layout.HBox(10,now,logout));
        box.setPrefWidth(490);box.setPadding(new Insets(16));pane.setContent(box);
        javafx.beans.InvalidationListener check=o->{
            for(var b:List.of(login,register))b.setDisable(busy);
            now.setDisable(busy||!active);logout.setDisable(busy||!active);
        };
        status.addListener(check);check.invalidated(status);
        dialog.showAndWait();status.removeListener(check);
    }
}
