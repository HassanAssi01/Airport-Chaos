package airportchaos;

import airportchaos.model.Flight;
import airportchaos.sorting.SortingAlgorithms;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;

import static airportchaos.TestData.flight;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SortingTest {

    private static String ids(ArrayList<Flight> flights) {
        StringBuilder sb = new StringBuilder();
        for (Flight flight : flights) {
            sb.append(flight.getFlightId()).append(' ');
        }
        return sb.toString().trim();
    }

    @Test
    void countingSortIsStable() {
        ArrayList<Flight> input = new ArrayList<>();
        int[] priorities = {2, 1, 2, 3, 1, 2, 3};
        for (int i = 0; i < priorities.length; i++) {
            input.add(flight("S" + (i + 1), "R1", "09:00", "09:05", priorities[i]));
        }
        ArrayList<Flight> sorted = SortingAlgorithms.countingSortByPriority(input);
        assertEquals("S2 S5 S1 S3 S6 S4 S7", ids(sorted));
        assertTrue(SortingAlgorithms.isStableByPriority(input, sorted));
        assertEquals("S1 S2 S3 S4 S5 S6 S7", ids(input), "input list is not modified");
    }
}
