package airportchaos.analysis;

import airportchaos.model.Flight;
import airportchaos.model.FlightStatus;
import airportchaos.scheduling.AirportSystem;
import airportchaos.util.AirportException;
import airportchaos.util.TimeUtil;

import java.util.ArrayList;

// I count disrupted flights per 5-minute bucket and find the worst window with max subarray.
public class DisruptionAnalyzer {
    public static final int BUCKET_MINUTES = 5;
    public static final int BUCKETS_PER_DAY = TimeUtil.MINUTES_PER_DAY / BUCKET_MINUTES;

    private final AirportSystem system;
    private int simulationDay;
    private int[] buckets;
    private SubarrayResult divideAndConquerResult;
    private SubarrayResult bruteForceResult;

    public DisruptionAnalyzer(AirportSystem system) {
        this.system = system;
    }

    public int[] buildBuckets() throws AirportException {
        ArrayList<Flight> flights = system.getRegistry().getAllFlights();
        if (flights.isEmpty()) {
            throw new AirportException("No flights loaded - run LOAD first");
        }
        int earliest = Integer.MAX_VALUE;
        for (int i = 0; i < flights.size(); i++) {
            if (flights.get(i).getOriginalStart() < earliest) {
                earliest = flights.get(i).getOriginalStart();
            }
        }
        // I use the day of the earliest flight as the simulation day.
        simulationDay = TimeUtil.startOfDay(earliest);
        buckets = new int[BUCKETS_PER_DAY];
        for (int i = 0; i < flights.size(); i++) {
            Flight flight = flights.get(i);
            // I bucket by ORIGINAL start so a moved flight counts where the disruption happened.
            boolean disrupted = flight.getStatus() == FlightStatus.DELAYED || flight.getStatus() == FlightStatus.CANCELLED;
            int offset = flight.getOriginalStart() - simulationDay;
            if (disrupted && offset >= 0 && offset < TimeUtil.MINUTES_PER_DAY) {
                buckets[offset / BUCKET_MINUTES]++;
            }
        }
        return buckets;
    }

    public String analyze() throws AirportException {
        buildBuckets();
        divideAndConquerResult = MaxSubarray.findMaxSubarray(buckets);
        // I also run the O(n^2) version to verify the divide & conquer answer.
        bruteForceResult = MaxSubarray.bruteForce(buckets);

        String text = "===== ANALYZE: disruption load (DELAYED + CANCELLED flights by ORIGINAL start) =====\n";
        String date = TimeUtil.format(simulationDay).substring(0, 10);
        text += "Simulation date: " + date + ", " + BUCKETS_PER_DAY + " buckets of " + BUCKET_MINUTES + " minutes\n";

        int totalLoad = 0;
        String nonZeroBuckets = "";
        for (int i = 0; i < buckets.length; i++) {
            totalLoad += buckets[i];
            if (buckets[i] > 0) {
                nonZeroBuckets += String.format("  bucket %3d [%s-%s) load=%d%n", i,
                        TimeUtil.formatClock(bucketStart(i)), TimeUtil.formatClock(bucketStart(i) + BUCKET_MINUTES), buckets[i]);
            }
        }
        text += "Total disrupted flights on this date: " + totalLoad + "\n";
        if (nonZeroBuckets.isEmpty()) {
            text += "  (all buckets are zero)\n";
        } else {
            text += nonZeroBuckets;
        }

        SubarrayResult best = divideAndConquerResult;
        text += String.format("Divide & conquer result: buckets %d..%d, [%s, %s), total load = %d%n",
                best.getLeft(), best.getRight(), TimeUtil.format(bucketStart(best.getLeft())),
                TimeUtil.formatClock(bucketStart(best.getRight()) + BUCKET_MINUTES), best.getSum());
        String matchText = "MISMATCH";
        if (best.sameAs(bruteForceResult)) {
            matchText = "MATCH";
        }
        text += String.format("O(n^2) reference result : buckets %d..%d, total load = %d -> %s%n",
                bruteForceResult.getLeft(), bruteForceResult.getRight(), bruteForceResult.getSum(), matchText);
        if (best.getSum() == 0) {
            text += "All buckets are zero: no disruption. By the tie rule (shortest, then earliest) the reported range is bucket 0 with total 0.\n";
        }
        text += "Tie rule: maximum total, then shortest range, then earliest start.";
        return text;
    }

    public int bucketStart(int index) {
        return simulationDay + index * BUCKET_MINUTES;
    }
}
