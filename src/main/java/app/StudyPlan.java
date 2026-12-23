package app;

import java.time.DayOfWeek;
import java.util.List;

record StudyPlan(int goal, String first, String second, String geminiFirst, String geminiSecond,
                 List<String> automations, String work) {
    static StudyPlan on(DayOfWeek day) {
        return on(day, false);
    }

    static StudyPlan on(DayOfWeek day, boolean historicalTargets) {
        return on(day, historicalTargets, null);
    }

    static StudyPlan on(DayOfWeek day, boolean historicalTargets, String form) {
        // Old W2 entries on Tue/Fri/Sat have 34 common fields and one automation.
        boolean previous = historicalTargets || (form != null && form.split(";", -1).length == 36);
        return switch(day) {
            case MONDAY -> new StudyPlan(120,"Betriebssysteme","Proseminar","Data Science","HCI",List.of("SWEETS+Exercism","Algebra"),"4,5 h");
            case TUESDAY -> new StudyPlan(180,"Lineare Algebra","DSA","GBS","SWT",previous ? List.of("Prog I") : List.of("Prog I","HCI"),"");
            case WEDNESDAY -> new StudyPlan(180,"Programmieren I","Software-Technik","Verteilte Systeme","Data Science",List.of("DSA","GBS"),"");
            case THURSDAY -> new StudyPlan(historicalTargets ? 120 : 90,"Programmieren I","Verteilte Systeme","SWT","HCI",List.of("SWEETS+Exercism","Algebra"),"7,5 h");
            case FRIDAY -> new StudyPlan(historicalTargets ? 120 : 90,"DSA","Verteilte Systeme","GBS","SWT",previous ? List.of("SWEETS+Exercism") : List.of("SWEETS+Exercism","HCI"),"8 h");
            case SATURDAY -> new StudyPlan(180,"Lineare Algebra","Betriebssysteme","Verteilte Systeme","HCI",previous ? List.of("Prog I") : List.of("Prog I","SWT"),"");
            case SUNDAY -> new StudyPlan(180,"Data Science","HCI","SWT","Proseminar",List.of("DSA","GBS"),"");
        };
    }

    // Exakter Bruch: Zähler / (100 * Zielminuten). Erst die Anzeige runden.
    int earned(int a, int b, int gemini, int automation) {
        return 40 * (Math.min(goal,a) + Math.min(goal,b))
                + goal * (5 * gemini + 10 * automation / automations.size());
    }

    // 0,60 + 0,50 × Ist/Soll. Nur die Summe begrenzen, den Faktor nie vorrunden.
    Score.Factor factor(int minutes) {
        int target = 2 * goal;
        return new Score.Factor(60 * target + 50 * Math.min(minutes, target), 100 * target);
    }

    Score apply(Score base, int mode, int earned) {
        int max = mode == 1 ? 6000 : 4200;
        int focus = (max * earned + 50 * goal) / (100 * goal);
        return new Score(focus,base.sleep(),base.sport(),base.clean(),base.routine(),base.recovery(),
                factor(base.minutes()),base.bonus(),base.penalty(),base.minutes());
    }
}
