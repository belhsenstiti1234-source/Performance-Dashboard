package app;
import java.time.DayOfWeek;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class StudyPlanTest {
    @Test void linearForEveryMinute() {
        for(var day:DayOfWeek.values()){
            var p=StudyPlan.on(day);
            int target=2*p.goal();
            for(int m=0;m<=1440;m++) {
                var f=p.factor(m);
                assertEquals(0.60+0.50*Math.min(1.0,(double)m/target),
                        (double)f.numerator()/f.denominator(),1e-12);
            }
            assertEquals(6000,p.factor(0).apply(10000));
            assertEquals(8500,p.factor(p.goal()).apply(10000));
            assertEquals(11000,p.factor(target).apply(10000));
        }
    }
    @Test void tasksAndSplitOnlyChangeFocus(){
        var p=StudyPlan.on(DayOfWeek.MONDAY);
        var base=Score.calculate(8,240,0,0,0,1395,420,2,false,true,4,false,0,0);
        var one=p.apply(base,8,p.earned(240,0,0,0));
        var both=p.apply(base,8,p.earned(120,120,2,2));
        assertEquals(1680,one.focus());
        assertEquals(4200,both.focus());
        assertEquals(one.factor(),both.factor());
        assertEquals(11000,both.corrected());
        assertEquals(6020,p.factor(1).apply(10000));
        assertEquals(6029,p.factor(1).apply(10015));
    }
    @Test void mondayAndSpecialModes() {
        var p=StudyPlan.on(DayOfWeek.MONDAY);
        int earned=p.earned(120,60,2,1);
        var base=new Score(0,0,0,1800,0,0,new Score.Factor(1,1),0,0,180);
        var s=p.apply(base,8,earned);
        assertEquals(3150,s.focus());
        assertEquals(180,s.minutes());
        assertEquals(9750,s.factor().apply(10000));
        assertEquals(4500,p.apply(base,1,earned).focus());
        assertEquals(p.earned(120,0,0,0),p.earned(180,0,0,0));
    }
    @Test void shorterWorkDays() {
        for(var day:java.util.List.of(DayOfWeek.THURSDAY,DayOfWeek.FRIDAY)) {
            var p=StudyPlan.on(day);
            assertEquals(90,p.goal());
            assertEquals(120,StudyPlan.on(day,true).goal());
            assertEquals(40*p.goal(),p.earned(120,0,0,0));
            assertEquals(80*p.goal(),p.earned(90,90,0,0));
            assertEquals(11000,p.factor(180).apply(10000));
        }
    }

    @Test void newAndSavedAutomations() {
        for (var day : java.util.List.of(DayOfWeek.TUESDAY, DayOfWeek.FRIDAY, DayOfWeek.SATURDAY)) {
            var current = StudyPlan.on(day);
            var old = StudyPlan.on(day, false, "W2;" + "0;".repeat(34) + "1");
            assertEquals(day == DayOfWeek.SATURDAY ? "SWT" : "HCI", current.automations().get(1));
            assertEquals(java.util.List.of(current.automations().getFirst()), old.automations());
            assertEquals(current, StudyPlan.on(day, false, "W2;" + "0;".repeat(35) + "1"));
            assertEquals(5 * current.goal(), current.earned(0,0,0,1));
            assertEquals(old.earned(0,0,0,1), current.earned(0,0,0,2));
        }
    }

    @Test void allDays() {
        for(var day:DayOfWeek.values()){
            var p=StudyPlan.on(day);
            assertEquals(2,p.automations().size());
            assertEquals(100*p.goal(),p.earned(p.goal(),p.goal(),2,p.automations().size()));
        }
    }
}
