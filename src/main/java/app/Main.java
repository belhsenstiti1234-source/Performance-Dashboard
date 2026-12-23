package app;

import javafx.application.Application;
import javafx.geometry.*;
import javafx.scene.*;
import javafx.scene.chart.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Stage;
import java.nio.file.*;
import java.util.*;
import java.time.LocalDate;
import static app.History.*;

public class Main extends Application {
    private final Path file = Path.of("dashboard.db").toAbsolutePath();
    private final BorderPane root = new BorderPane();
    private History history, previous;
    private int period=30;
    private Stage stage;
    private Store store;
    private Cloud cloud;
    private boolean editing;
    private Updates updates;
    private final Properties names=new Properties();

    @Override public void stop() throws Exception { if(cloud!=null) cloud.close(); if(store!=null) store.close(); }
    private void export() {
        try {
            history.write(Path.of("scores30.txt"));
            new Alert(Alert.AlertType.INFORMATION,"Die letzten 30 Einträge wurden in scores30.txt exportiert.").showAndWait();
        } catch(Exception e) { error(e); }
    }

    public static void main(String[] args) { launch(args); }

    static Label label(String text, String style) {
        var l = new Label(text);
        l.getStyleClass().add(style);
        return l;
    }
    static Button button(String text, Runnable action, String style) {
        var b = new Button(text);
        b.getStyleClass().add(style);
        b.setOnAction(e -> action.run());
        return b;
    }
    static Region gap() {
        var r = new Region();
        HBox.setHgrow(r,Priority.ALWAYS);
        return r;
    }
    static HBox row(Node... nodes) {
        var box=new HBox(14,nodes);
        box.setAlignment(Pos.CENTER_LEFT);
        return box;
    }
    static VBox card(Node... nodes) {
        var box=new VBox(9,nodes);
        box.getStyleClass().add("card");
        HBox.setHgrow(box,Priority.ALWAYS);
        return box;
    }
    static ScrollPane scroll(Node content) {
        var s=new ScrollPane(content);
        s.setFitToWidth(true);
        s.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        return s;
    }
    private void error(Exception e) {
        var alert=new Alert(Alert.AlertType.ERROR,e.getMessage()+"\n"+file);
        alert.initOwner(stage);
        alert.setHeaderText("Datei konnte nicht verarbeitet werden");
        alert.showAndWait();
    }

    @Override public void start(Stage window) {
        stage=window;
        try {
            if(Boolean.getBoolean("dashboard.installed") && !ImportData.prepare(window,file)) { javafx.application.Platform.exit(); return; }
            var config=Path.of("private.properties");
            if(Files.exists(config)) try(var reader=Files.newBufferedReader(config)) { names.load(reader); }
            store=new Store(file,Path.of("scores30.txt"));
            history=store.load();
        }
        catch(Exception e) { error(e); javafx.application.Platform.exit(); return; }
        var scene=new Scene(root,1100,800);
        scene.getStylesheets().add(Objects.requireNonNull(getClass().getResource("/style.css")).toExternalForm());
        stage.setScene(scene);
        stage.getIcons().add(new javafx.scene.image.Image(getClass().getResourceAsStream("/icon.png")));
        stage.setTitle("Performance Dashboard " + Updates.VERSION+" · Cloud Sync");
        updates = new Updates(stage);
        stage.setMinWidth(930);
        stage.setMinHeight(600);
        cloud=new Cloud(file,()->{try{history=store.load();previous=null;if(!editing)dashboard();}catch(Exception e){error(e);}});
        var syncLabel=label("","muted");syncLabel.textProperty().bind(cloud.status);
        syncLabel.setPadding(new Insets(5,20,7,30));root.setBottom(syncLabel);cloud.sync();
        dashboard();
        stage.show();
        updates.check(false);
    }

    private void header(String action, Runnable callback) {
        var top=row(label("P","logo"),label("Performance Dashboard","brand"),gap(),
                button("Cloud",()->cloud.open(stage),"soft"),button("TXT exportieren",this::export,"soft"),updates.button(),button(action,callback,"primary"));
        top.getStyleClass().add("header");
        root.setTop(top);
    }

    static String goalColor(int achieved, int target) {
        if (2L * achieved < target) return "goal-red";
        if (4L * achieved <= 3L * target) return "goal-yellow";
        return "goal-green";
    }

    private VBox metric(String title, String value, String caption, String color, String explanation) {
        Label number=label(value,"value");
        if(color!=null) number.getStyleClass().add(color);
        Label heading=label(title,"muted");
        Tooltip tip=new Tooltip(explanation);
        tip.setWrapText(true);
        tip.setMaxWidth(360);
        heading.setTooltip(tip);
        number.setTooltip(tip);
        var tile=card(heading,number,label(caption,"muted"));
        tile.setPrefWidth(240);
        return tile;
    }

    private void dashboard() {
        editing=false;
        header("+   Tag erfassen",()->new Entry().open(LocalDate.now()));
        var s=history.stats(period);
        boolean week=period==7;
        var last=history.days().getLast();
        Boolean stable=store.latestStable();
        String status=stable==null?"Status unbekannt":stable?"Stabil":"Instabil";
        var cards=row(metric("Letzter Score",pct(last.score()),status+" · "+time(last.minutes())+" Fokus",stable==null?null:stable?"goal-green":"goal-red",
                        "Score des letzten Eintrags inklusive Bonus und Malus. Stabil ab 60 % korrigiertem Score, 60 Minuten Fokus und Clean. Bei alten TXT-Werten fehlt dieser Status."),
                metric("Durchschnitt",pct(s.mean()),week?"Ziel   75–80 %":"Ziel   72–75 %",goalColor(s.mean(),week?7500:7200),"Arithmetischer Mittelwert der Tages-Scores im ausgewählten Zeitraum."),
                metric("Deep Work",time(s.minutes()),week?"Ziel   25 h":"Ziel   100 h",goalColor(s.minutes(),week?1500:6000),"Summe der gespeicherten Fokusminuten im Zeitraum. Im Wochenplan zählen die tatsächlichen Selbststudiumsminuten beider Fächer."),
                metric("Stable Streak",""+history.streak(),"Ziel   20",goalColor(history.streak(),20),"Ein stabiler Tag erhöht den Zähler um eins. Ein instabiler Tag halbiert ihn, abgerundet. Tage ohne Eintrag zählen nicht."));

        var heading=row(label("Deine Übersicht","title"),gap(),
                button("7 Tage",()->{ period=7; dashboard(); },week?"active":"soft"),
                button("30 Tage",()->{ period=30; dashboard(); },week?"soft":"active"));
        var x=new NumberAxis(1,period,week?1:3);
        x.setMinorTickVisible(false);
        var fmt=java.time.format.DateTimeFormatter.ofPattern("dd.MM.");
        if(store.dated()) {
            var dates=java.util.stream.IntStream.range(30-period,30).mapToObj(store::date).toList();
            x.setTickLabelFormatter(new javafx.util.StringConverter<Number>(){
                public String toString(Number n){int i=n.intValue()-1;return i>=0&&i<dates.size()?dates.get(i).format(fmt):"";}
                public Number fromString(String value){return 0;}
            });
        }
        var y=new NumberAxis();
        y.setMinorTickVisible(false);
        var chart=new AreaChart<Number,Number>(x,y);
        chart.setAnimated(false);
        chart.setLegendVisible(false);
        chart.setCreateSymbols(true);
        chart.setPrefHeight(228);
        var series=new XYChart.Series<Number,Number>();
        for(int i=1;i<=period;i++) {
            Day d=history.days().get(29-period+i);
            var point=new XYChart.Data<Number,Number>(i,d.score()/100.0);
            var dot=new StackPane();
            Tooltip.install(dot,new Tooltip((store.dated()?store.date(29-period+i).format(fmt)+"   •   ":"")+pct(d.score())+"   •   "+time(d.minutes())+"   •   Clean "+(d.clean()?"+":"−")));
            point.setNode(dot);
            series.getData().add(point);
        }
        chart.getData().add(series);
        var graph=card(row(label("Score-Verlauf in %","section"),gap(),label(store.dated()?store.date(30-period).format(fmt)+" → "+store.date(29).format(fmt):"Ältester → neuester Eintrag","muted")),chart);
        var details=row(metric("Median",pct(s.median()),week?"Ziel   75 %":"Ziel   72 %",goalColor(s.median(),week?7500:7200),"Mittlerer Score der sortierten Tageswerte. Bei gerader Anzahl zählt der Mittelwert der beiden mittleren Werte."),
                metric("Minimum",pct(s.low()),week?"Ziel   60 %":"Ziel   55 %",goalColor(s.low(),week?6000:5500),"Niedrigster Tages-Score im ausgewählten Zeitraum."),
                metric("Standardabweichung",pct(s.deviation()),week?"Ziel   < 12 %":"Ziel   < 10 %",goalColor(week?1200:1000,s.deviation()),"Streuung der Tages-Scores um ihren Durchschnitt in Prozentpunkten. Kleine Werte bedeuten gleichmäßigere Tage. Die Ampel vergleicht Zielgrenze geteilt durch Streuung mit 50 % und 75 %."),
                metric("Bester Durchschnitt",pct(week?history.best7():history.best30()),week?"Ziel   95 %":"Ziel   90 %",goalColor(week?history.best7():history.best30(),week?9500:9000),"Höchster bisher gespeicherter Durchschnitt für ein Fenster dieser Länge."));
        var body=new VBox(14,heading,cards,graph,details);
        if(previous!=null) {
            var p=previous.stats(period);
            var delta=label("Gespeichert   •   Änderung zum vorherigen Fenster in Prozentpunkten","section");
            body.getChildren().add(1,card(delta,label("Ø %+.2f    Median %+.2f    Minimum %+.2f    σ %+.2f    Fokus %+d min    Rekord %+.2f    Streak %+d".formatted(
                    (s.mean()-p.mean())/100.,(s.median()-p.median())/100.,(s.low()-p.low())/100.,
                    (s.deviation()-p.deviation())/100.,s.minutes()-p.minutes(),
                    (week?history.best7()-previous.best7():history.best30()-previous.best30())/100.,
                    history.streak()-previous.streak()),"muted")));
        }
        body.getChildren().add(label(file.toString(),"muted"));
        body.setPadding(new Insets(24,34,32,34));
        root.setCenter(scroll(body));
    }

    private class Entry {
        final ComboBox<String> mode=choice("Klausurenphase","Sonntag","Frühschicht","Spätschicht","Besuch","Vorlesungszeit","Semesterferien");
        final ComboBox<String> sport=choice("Kein Sport","Leicht / Dehnen","Intensiv");
        final ComboBox<String> early=choice("0","60","90","120");
        final ComboBox<String> late=choice("0","30","60","90","120");
        final TextField minutes=new TextField("0"), bed=new TextField("23:15"), wake=new TextField("07:00"),
                units=new TextField("0"), lectures=new TextField("0"), active=new TextField("0");
        final CheckBox clean=new CheckBox("Clean • kein Nikotin, Rauchen oder Vapen");
        final CheckBox recent=new CheckBox("Gestern oder vorgestern intensiv trainiert");
        final CheckBox nap=new CheckBox("Geduscht und Power-Nap nach der Schicht (30–90 min)");
        final VBox habits=checks("Kleidung, Rucksack und Frühstück vorbereitet","Journal und Lernplan für morgen aktualisiert","Geschirr gespült","Körperpflege erledigt");
        final VBox bonus=checks("Informatik-Skill geübt (1 h)   +5","Abendliche Deep-Work-Wiederholung (1 h)   +5",
                "Hörbuch-Zusammenfassung und NotebookLM-Quiz (1 h)   +5","Mathe- oder Logikaufgabe komplett gelöst (Schritte 1–6)   +5",
                "Wirtschaft, Politik oder Allgemeinwissen mit Quiz   +3",names.getProperty("exercise","Zusatzübung   +3"),"Sauna   +3",
                "Networking • 10 min Gespräch oder Kontakt erhalten   +3",names.getProperty("supplements","Persönliche Routine   +1"));
        final VBox malus=checks("Über 30 min mit Planen oder Optimieren verloren",
                names.getProperty("personal","Persönliche Grenze überschritten"),
                "Zeit durch Scrollen oder Medienkonsum verloren","Impulsiv oder unnötig Geld ausgegeben");
        final VBox fields=new VBox(12), preview=card();
        final Button save=button("Tag speichern",this::save,"primary");
        Score result;
        StudyPlan plan;
        boolean weekly, historical, ready;
        final TextField firstMinutes=new TextField("0"), secondMinutes=new TextField("0");
        VBox gemini, automations;
        final List<String> weeklyModes=List.of("Wochenplan","Klausurenphase","Besuch","Semesterferien");

        ComboBox<String> choice(String... items) {
            var c=new ComboBox<String>();
            c.getItems().addAll(items);
            c.getSelectionModel().selectFirst();
            return c;
        }
        VBox checks(String... names) {
            var group=new VBox(10);
            for(String name:names) {
                var c=new CheckBox(name);
                c.setWrapText(true);
                c.selectedProperty().addListener(o->update());
                group.getChildren().add(c);
            }
            return group;
        }
        int count(VBox group) {
            return (int)group.getChildren().stream().filter(n->((CheckBox)n).isSelected()).count();
        }
        int modeId() { if(!weekly) return mode.getSelectionModel().getSelectedIndex()+1;
            return switch(mode.getValue()) {
                case "Klausurenphase" -> 1;
                case "Besuch" -> 5;
                case "Semesterferien" -> 7;
                default -> 8;
            }; }
        HBox field(String name, Control input) {
            input.setPrefWidth(184);
            return row(label(name,"plain"),gap(),input);
        }
        void rebuild() {
            int id=modeId();
            fields.getChildren().setAll(label(historical ? "Gespeicherter Tagesplan · "+mode.getValue() : "Wochenplantag","section"));
            if(weekly) {
                if(!plan.work().isEmpty()) fields.getChildren().add(label("Arbeitstag · "+plan.work()+" · flexibler Beginn","muted"));
                String target=" (Ziel "+plan.goal()+" min)";
                fields.getChildren().addAll(field(plan.first()+target,firstMinutes),field(plan.second()+target,secondMinutes),
                        label("Gemini · je 5 %","section"),gemini,label("Automationen · insgesamt 10 %","section"),automations);
            } else fields.getChildren().add(
                    field(id==4?"Fokus am Morgen (min)":"Deep Work (min)",id==3?early:id==4?late:minutes));
            if(id==3 && early.getValue().equals("0")) fields.getChildren().add(field("NotebookLM-Einheiten (0–3)",units));
            if(id==6) fields.getChildren().addAll(field("Veranstaltungen (0–20)",lectures),field("Davon aktiv",active));
            if(id!=5) fields.getChildren().add(field("Einschlafzeit (HH:mm)",bed));
            fields.getChildren().addAll(field("Aufgestanden (HH:mm)",wake),field("Sport",sport),recent,clean);
            if(id==3) fields.getChildren().add(nap);
            update();
        }
        final DatePicker date=new DatePicker();
        String original;
        List<CheckBox> boxes() {
            var list=new ArrayList<>(List.of(clean,recent,nap));
            for(var group:List.of(habits,bonus,malus))
                for(var node:group.getChildren()) list.add((CheckBox)node);
            return list;
        }
        String encode() {
            var data=new StringJoiner(";");
            for(var c:List.of(mode,sport,early,late)) data.add(""+c.getSelectionModel().getSelectedIndex());
            for(var f:List.of(minutes,bed,wake,units,lectures,active)) data.add(f.getText().replace(";",""));
            for(var c:boxes()) data.add(c.isSelected()?"1":"0");
            if(weekly) {
                data.add(firstMinutes.getText()).add(secondMinutes.getText());
                for(var group:List.of(gemini,automations))
                    for(var node:group.getChildren()) data.add(((CheckBox)node).isSelected()?"1":"0");
                return (historical?"W1;":"W2;")+data;
            }
            return data.toString();
        }
        void open(LocalDate day) {
            date.setEditable(false);
            date.setValue(day);
            try {
                original=store.form(day);
                historical=original!=null && !original.startsWith("W2;");
                weekly=!historical || original.startsWith("W1;");
                if(weekly) {
                    plan=StudyPlan.on(day.getDayOfWeek(),historical,original);
                    mode.getItems().setAll(weeklyModes);
                    mode.getSelectionModel().selectFirst();
                    gemini=checks(plan.geminiFirst(),plan.geminiSecond());
                    automations=checks(plan.automations().toArray(String[]::new));
                }
                if(original!=null) {
                    var values=Arrays.asList((weekly?original.substring(3):original).split(";",-1)).iterator();
                    for(var c:List.of(mode,sport,early,late)) c.getSelectionModel().select(Integer.parseInt(values.next()));
                    for(var f:List.of(minutes,bed,wake,units,lectures,active)) f.setText(values.next());
                    for(var c:boxes()) c.setSelected(values.next().equals("1"));
                    if(weekly) {
                        firstMinutes.setText(values.next());
                        secondMinutes.setText(values.next());
                        for(var group:List.of(gemini,automations))
                            for(var node:group.getChildren()) ((CheckBox)node).setSelected(values.next().equals("1"));
                    }
                    save.setText("Änderungen speichern");
                }
            } catch(Exception e) { error(e); return; }
            ready=true;
            date.setOnAction(e->{
                LocalDate chosen=date.getValue();
                if(chosen==null || chosen.equals(day)) return;
                date.setValue(day);
                if(chosen.isAfter(LocalDate.now())) {
                    new Alert(Alert.AlertType.WARNING,"Bitte heute oder einen früheren Tag wählen.").showAndWait();
                    return;
                }
                if(store.dated()&&!chosen.isAfter(Store.END)){
                    new Alert(Alert.AlertType.INFORMATION,"Der Verlauf bis 11.12.2026 ist archiviert. Neue Formulare sind ab 12.12.2026 möglich.").showAndWait();
                    return;
                }
                new Entry().open(chosen);
            });
            editing=true;
            header("Zur Übersicht",Main.this::dashboard);
            early.setOnAction(e->rebuild());
            late.setOnAction(e->update());
            sport.setOnAction(e->update());
            for(var f:List.of(minutes,bed,wake,units,lectures,active,firstMinutes,secondMinutes)) f.textProperty().addListener(o->update());
            for(var c:List.of(clean,recent,nap)) c.selectedProperty().addListener(o->update());
            var form=new VBox(16,row(label(original==null?"Tag erfassen":"Tag bearbeiten","title"),gap(),date),card(label("Fokus & Erholung","section"),fields),
                    card(label("Abendroutine","section"),habits),card(label("Bonus  ·  maximal +10 Punkte","section"),bonus),
                    card(label("Malus  ·  je −3 Punkte","section"),malus));
            form.setPadding(new Insets(24,20,30,34));
            var side=new VBox(16,preview,save);
            side.setPadding(new Insets(28,34,28,4));
            side.setPrefWidth(350);
            save.setMaxWidth(Double.MAX_VALUE);
            var layout=new BorderPane(scroll(form));
            layout.setRight(scroll(side));
            root.setCenter(layout);
            rebuild();
        }
        int read(TextField f,int max,String name) {
            if(!f.getText().matches("[0-9]{1,4}") || Integer.parseInt(f.getText())>max)
                throw new IllegalArgumentException(name+" bitte von 0 bis "+max+" eingeben.");
            return Integer.parseInt(f.getText());
        }
        int clock(TextField f) {
            if(!f.getText().matches("([01]?[0-9]|2[0-3]):[0-5][0-9]"))
                throw new IllegalArgumentException("Uhrzeit im Format HH:mm eingeben.");
            String[] parts=f.getText().split(":");
            return Integer.parseInt(parts[0])*60+Integer.parseInt(parts[1]);
        }
        HBox item(String name,int value) { return row(label(name,"muted"),gap(),label(pct(value),"plain")); }
        void update() {
            if(!ready) return;
            try {
                int id=modeId();
                int a=weekly?read(firstMinutes,1440,plan.first()):0;
                int b=weekly?read(secondMinutes,1440,plan.second()):0;
                if(a+b>1440) throw new IllegalArgumentException("Zusammen maximal 1440 Minuten pro Tag.");
                int m=weekly?a+b:id==3?Integer.parseInt(early.getValue()):id==4?Integer.parseInt(late.getValue()):read(minutes,1000,"Fokus");
                int events=id==6?read(lectures,20,"Veranstaltungen"):0;
                int extra=0;
                for(int i=0;i<9;i++) if(((CheckBox)bonus.getChildren().get(i)).isSelected())
                    extra+=i<4?500:i<8?300:100;
                result=Score.calculate(id,m,id==3 && m==0?read(units,3,"Einheiten"):0,events,
                        id==6?read(active,events,"Aktive Termine"):0,id==5?0:clock(bed),clock(wake),
                        sport.getSelectionModel().getSelectedIndex(),recent.isSelected(),clean.isSelected(),
                        count(habits),nap.isSelected(),extra,count(malus));
                int earned=weekly?plan.earned(a,b,count(gemini),count(automations)):0;
                if(weekly) result=plan.apply(result,id,earned);
                Score r=result;
                bonus.setDisable(!r.stable());
                save.setDisable(false);
                preview.getChildren().setAll(label("TAGES-SCORE","muted"),label(pct(r.total()),"title"),
                        label(r.stable()?"●   Stabil  ·  Bonus aktiv":"○   Bonus gesperrt","accent"),
                        item("Deep Work",r.focus()),item("Schlaf",r.sleep()),item("Sport",r.sport()),
                        item("Clean",r.clean()),item("Struktur",r.routine()),item("Recovery",r.recovery()),
                        new Separator(),item("Basis",r.raw()),item("Korrigiert  × "+r.factor().display(),r.corrected()),
                        item("+ Bonus",r.extra()),item("− Malus",r.penalty()),
                        label("Stabil ab 60 % korrigiert,\n60 min Fokus und Clean.","muted"));
                if(weekly) preview.getChildren().add(2,label("Wochenplan erfüllt · "+pct((earned*100+plan.goal()/2)/plan.goal()),"accent"));
            } catch(IllegalArgumentException ex) {
                save.setDisable(true);
                bonus.setDisable(true);
                var warning=label(ex.getMessage(),"plain");
                warning.setWrapText(true);
                preview.getChildren().setAll(warning);
            }
        }
        void save() {
            var confirm=new Alert(Alert.AlertType.CONFIRMATION,"Eine Sicherung des bisherigen Verlaufs bleibt erhalten.",ButtonType.CANCEL,ButtonType.OK);
            confirm.initOwner(stage);
            confirm.setHeaderText(pct(result.total())+" für "+date.getValue()+" speichern?");
            if(confirm.showAndWait().orElse(ButtonType.CANCEL)!=ButtonType.OK) return;
            try {
                if(store.dated()&&!date.getValue().isAfter(Store.END))throw new IllegalArgumentException("Archivierter Tag");
                store.save(date.getValue(),result,encode(),original);
                cloud.sync();
                var next=store.load();
                previous=history;
                history=next;
                dashboard();
            } catch(Exception e) { error(e); }
        }
    }
}
