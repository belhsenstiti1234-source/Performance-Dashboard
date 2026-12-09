package app;
import java.time.DayOfWeek;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class StudyPlanTest {
    @Test void thresholds() {
        var p=StudyPlan.on(DayOfWeek.MONDAY);
        int[] factors={60,70,80,90,100,105,110};
        for(int i=0;i<6;i++) {
            assertEquals(factors[i],p.factor(2000*i));
            assertEquals(factors[i+1],p.factor(2000*i+1));
        }
    }
    @Test void mondayAndSpecialModes() {
        var p=StudyPlan.on(DayOfWeek.MONDAY);
        int earned=p.earned(120,60,2,1);
        var base=new Score(0,0,0,1800,0,0,100,0,0,180);
        var s=p.apply(base,8,earned);
        assertEquals(3150,s.focus());
        assertEquals(180,s.minutes());
        assertEquals(105,s.factor());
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
            assertEquals(105,p.factor(p.earned(90,90,0,0)));
        }
    }

    @Test void allDays() {
        for(var day:DayOfWeek.values()){
            var p=StudyPlan.on(day);
            assertEquals(100*p.goal(),p.earned(p.goal(),p.goal(),2,p.automations().size()));
        }
    }
}
