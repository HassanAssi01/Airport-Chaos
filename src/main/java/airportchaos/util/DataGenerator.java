package airportchaos.util;

import airportchaos.hashing.FlightHashTable;
import airportchaos.model.Flight;
import airportchaos.model.FlightStatus;

import java.util.ArrayList;
import java.util.Random;

// I generate reproducible synthetic flights (fixed seed) for the benchmarks.
public class DataGenerator {
    private static final String[] AIRLINES = {"AA", "BA", "DL", "UA", "LH", "AF", "EK", "QR"};
    private static final String[] AIRPORTS = {"ATL", "BOS", "DEN", "DFW", "JFK", "LAX", "LHR", "MIA", "ORD", "SEA", "SFO", "CDG"};
    private static final int SLOT_MINUTES = 5;

    public static ArrayList<Flight> generate(int count, int runwayCount, long seed, String startDay) throws AirportException {
        if (count < 0 || runwayCount < 1) {
            throw new AirportException("count must be >= 0 and runways >= 1");
        }
        int dayStart = TimeUtil.parse(startDay + " 00:00");
        Random random = new Random(seed);
        FlightHashTable usedIds = new FlightHashTable();

        int digits = 6;
        int bound = 1000000;
        // I switch to 7-digit IDs for large runs so there are enough unique IDs.
        if (count > 400000) {
            digits = 7;
            bound = 10000000;
        }

        ArrayList<Flight> flights = new ArrayList<>();
        int[] nextSlot = new int[runwayCount];
        for (int i = 0; i < count; i++) {
            int runwayIndex = i % runwayCount;

            // I randomly skip slots so the schedule has gaps but never overlaps.
            while (random.nextInt(10) < 2) {
                nextSlot[runwayIndex]++;
            }
            int start = dayStart + nextSlot[runwayIndex] * SLOT_MINUTES;
            nextSlot[runwayIndex]++;

            String airline = AIRLINES[random.nextInt(AIRLINES.length)];
            String flightId = makeId(airline.charAt(0), random.nextInt(bound), digits);
            // I reuse my own hash table to guarantee unique flight IDs.
            while (usedIds.contains(flightId)) {
                flightId = makeId(airline.charAt(0), random.nextInt(bound), digits);
            }

            String origin = AIRPORTS[random.nextInt(AIRPORTS.length)];
            String destination = AIRPORTS[random.nextInt(AIRPORTS.length)];
            while (destination.equals(origin)) {
                destination = AIRPORTS[random.nextInt(AIRPORTS.length)];
            }

            int roll = random.nextInt(10);
            int priority = 3;
            if (roll < 2) {
                priority = 1;
            } else if (roll < 5) {
                priority = 2;
            }
            Flight flight = new Flight(flightId, airline, origin, destination, "R" + (runwayIndex + 1),
                    start, start + SLOT_MINUTES, priority, FlightStatus.SCHEDULED);
            usedIds.insert(flight);
            flights.add(flight);
        }
        return flights;
    }

    private static String makeId(char letter, int number, int digits) {
        String numberText = String.valueOf(number);
        while (numberText.length() < digits) {
            numberText = "0" + numberText;
        }
        return letter + numberText;
    }
}
