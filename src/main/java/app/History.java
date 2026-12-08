package app;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.regex.Pattern;
import static java.nio.file.StandardCopyOption.*;

record History(List<Day> days, int best7, int best30, int streak) {
    record Day(int score, boolean clean, int minutes) {}
    record Stats(int mean, int median, int low, int deviation, int minutes) {}

    static String number(int n) { return String.format(Locale.ROOT,"%d.%02d",n/100,n%100); }
    static String pct(int n) { return number(n).replace('.', ',') + " %"; }
    static String time(int m) { return "%d h %02d min".formatted(m/60,m%60); }

    Stats stats(int n) {
        var window = days.subList(30-n,30);
        int[] a = window.stream().mapToInt(Day::score).sorted().toArray();
        int mean = Arrays.stream(a).sum()/n;
        long squares = 0;
        for (long x : a) squares += (x-mean)*(x-mean);
        return new Stats(mean,(a[(n-1)/2]+a[n/2])/2,a[0],(int)Math.sqrt(squares/n),
                window.stream().mapToInt(Day::minutes).sum());
    }

    History append(Day day, boolean stable) {
        var next = new ArrayList<>(days.subList(1,30));
        next.add(day);
        var h = new History(List.copyOf(next),best7,best30,stable? Math.incrementExact(streak) : streak/2);
        return new History(h.days, Math.max(best7,h.stats(7).mean), Math.max(best30,h.stats(30).mean),h.streak);
    }

    private static int points(String s) {
        return new java.math.BigDecimal(s.replace("%","").trim()).movePointRight(2).intValueExact();
    }

    static History read(Path path) throws IOException {
        if (Files.notExists(path)) return new History(Collections.nCopies(30,new Day(0,true,0)),0,0,0);
        var lines = Files.readAllLines(path).stream().map(String::strip).filter(s -> !s.isEmpty()).toList();
        if (lines.size()<30) throw new IOException("Es fehlen Tageswerte in scores30.txt.");
        var pattern = Pattern.compile("([0-9]{1,4}(?:[.][0-9]{1,2})?)%?\\s*(?:\\(([+-])\\))?\\s*(?:deep=([0-9]{1,5}))?");
        var rows = new ArrayList<Day>();
        for (int i=0;i<30;i++) {
            var match = pattern.matcher(lines.get(i));
            if (!match.matches()) throw new IOException("Ungültiger Tageswert in Zeile "+(i+1));
            rows.add(new Day(points(match.group(1)), !"-".equals(match.group(2)),
                    match.group(3)==null ? 0 : Integer.parseInt(match.group(3))));
        }
        var h = new History(List.copyOf(rows),0,0,0);
        int week=h.stats(7).mean, month=h.stats(30).mean, streak=0;
        for (String line : lines.subList(30,lines.size())) {
            String value=line.substring(line.indexOf(':')+1).strip();
            if (line.startsWith("BEST7:")) week=points(value);
            else if (line.startsWith("BEST30:")) month=points(value);
            else if (line.startsWith("STREAK:")) streak=Integer.parseInt(value);
            else throw new IOException("Unbekannte Zusatzzeile in scores30.txt");
        }
        return new History(h.days,week,month,streak);
    }

    void write(Path path) throws IOException {
        var lines = new ArrayList<String>();
        for (Day d : days) lines.add(number(d.score)+"% ("+(d.clean?"+":"-")+") deep="+d.minutes);
        lines.add("BEST7: "+number(best7)+"%");
        lines.add("BEST30: "+number(best30)+"%");
        lines.add("STREAK: "+streak);
        Path temp=Files.createTempFile(path.toAbsolutePath().getParent(),"scores30.txt",".tmp");
        try {
            Files.write(temp,lines);
            if (Files.exists(path)) Files.copy(path,path.resolveSibling("scores30.txt.bak"),REPLACE_EXISTING);
            try { Files.move(temp,path,ATOMIC_MOVE,REPLACE_EXISTING); }
            catch (AtomicMoveNotSupportedException e) { Files.move(temp,path,REPLACE_EXISTING); }
        } finally { Files.deleteIfExists(temp); }
    }
}
