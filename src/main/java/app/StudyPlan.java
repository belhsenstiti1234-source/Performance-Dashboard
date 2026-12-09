package app;

import java.time.DayOfWeek;
import java.util.List;

record StudyPlan(int goal, String first, String second, String geminiFirst, String geminiSecond,
                 List<String> automations, String work) {
    static StudyPlan on(DayOfWeek day) {
        return on(day, false);
    }

    static StudyPlan on(DayOfWeek day, boolean historicalTargets) {
        return switch(day) {
            case MONDAY -> new StudyPlan(120,"Betriebssysteme","Proseminar","Data Science","HCI",List.of("SWEETS+Exercism","Algebra"),"4,5 h");
            case TUESDAY -> new StudyPlan(180,"Lineare Algebra","DSA","GBS","SWT",List.of("Prog I"),"");
            case WEDNESDAY -> new StudyPlan(180,"Programmieren I","Software-Technik","Verteilte Systeme","Data Science",List.of("DSA","GBS"),"");
            case THURSDAY -> new StudyPlan(historicalTargets ? 120 : 90,"Programmieren I","Verteilte Systeme","SWT","HCI",List.of("SWEETS+Exercism","Algebra"),"7,5 h");
            case FRIDAY -> new StudyPlan(historicalTargets ? 120 : 90,"DSA","Verteilte Systeme","GBS","SWT",List.of("SWEETS+Exercism"),"8 h");
            case SATURDAY -> new StudyPlan(180,"Lineare Algebra","Betriebssysteme","Verteilte Systeme","HCI",List.of("Prog I"),"");
            case SUNDAY -> new StudyPlan(180,"Data Science","HCI","SWT","Proseminar",List.of("DSA","GBS"),"");
        };
    }

    // Exakter Bruch: Zähler / (100 * Zielminuten). Erst die Anzeige runden.
    int earned(int a, int b, int gemini, int automation) {
        return 40 * (Math.min(goal,a) + Math.min(goal,b))
                + goal * (5 * gemini + 10 * automation / automations.size());
    }

    int factor(int earned) {
        if (earned == 0) return 60;
        int sixths = (6 * earned + 100 * goal - 1) / (100 * goal);
        return switch(sixths) {
            case 1 -> 70;
            case 2 -> 80;
            case 3 -> 90;
            case 4 -> 100;
            case 5 -> 105;
            case 6 -> 110;
            default -> throw new IllegalArgumentException("Ungültige Planerfüllung");
        };
    }

    Score apply(Score base, int mode, int earned) {
        int max = mode == 1 ? 6000 : 4200;
        int focus = (max * earned + 50 * goal) / (100 * goal);
        return new Score(focus,base.sleep(),base.sport(),base.clean(),base.routine(),base.recovery(),
                factor(earned),base.bonus(),base.penalty(),base.minutes());
    }
}
