package airportchaos;

import airportchaos.model.Flight;
import airportchaos.model.FlightStatus;
import airportchaos.util.AirportException;
import airportchaos.util.TimeUtil;

/** Small helpers shared by the tests. */
public class TestData {

    public static final String OFFICIAL_CSV = "data/airport_flights.csv";
    public static final String SMALL_CSV = "data/test/small_scenarios.csv";
    public static final String INVALID_CSV = "data/test/invalid_rows.csv";

    /** Minutes value of "2026-11-27 HH:MM". */
    public static int at(String clock) {
        try {
            return TimeUtil.parse("2026-11-27 " + clock);
        } catch (AirportException e) {
            throw new IllegalArgumentException(e);
        }
    }

    public static Flight flight(String id, String runway, String startClock, String endClock, int priority) {
        return new Flight(id, "XX", "AAA", "BBB", runway, at(startClock), at(endClock), priority, FlightStatus.SCHEDULED);
    }
}
