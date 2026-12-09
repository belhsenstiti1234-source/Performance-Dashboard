package app;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class GoalColorTest {
    @Test void thresholdsAndUpperLimit() {
        assertEquals("goal-red", Main.goalColor(49,100));
        assertEquals("goal-yellow", Main.goalColor(50,100));
        assertEquals("goal-yellow", Main.goalColor(75,100));
        assertEquals("goal-green", Main.goalColor(76,100));
        assertEquals("goal-green", Main.goalColor(1200,0));
        assertEquals("goal-green", Main.goalColor(1200,1052));
    }
}
