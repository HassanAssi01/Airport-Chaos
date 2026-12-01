package airportchaos.analysis;

import airportchaos.hashing.FlightHashTable;
import airportchaos.matrix.MatrixOperations;
import airportchaos.model.Flight;
import airportchaos.model.FlightStatus;
import airportchaos.sorting.SortingAlgorithms;
import airportchaos.trees.RunwayBST;
import airportchaos.util.AirportException;
import airportchaos.util.DataGenerator;
import airportchaos.util.Trace;

import java.util.ArrayList;
import java.util.Random;

// I time each structure with fixed seeds, warm-up runs and the median of several repeats.
public class Benchmark {
    public static final int REPEATS = 5;
    public static final int WARMUP_RUNS = 3;
    private static final String DAY = "2026-11-27";

    private final boolean fullMode;
    private final StringBuilder out = new StringBuilder();

    public Benchmark(boolean fullMode) {
        this.fullMode = fullMode;
    }

    public String run() throws AirportException {
        boolean traceWasOn = Trace.enabled;
        Trace.enabled = false;
        String mode = "QUICK";
        if (fullMode) {
            mode = "FULL";
        }
        out.append("===== BENCHMARK (" + mode + " mode) =====\n");
        appendEnvironment();
        benchmarkHashing();
        benchmarkBst();
        benchmarkSorting();
        benchmarkMatrices();
        Trace.enabled = traceWasOn;
        return out.toString().trim();
    }

    private void appendEnvironment() {
        out.append("Environment: Java ").append(System.getProperty("java.version"))
                .append(" (").append(System.getProperty("java.vendor")).append("), ")
                .append(System.getProperty("os.name")).append(' ').append(System.getProperty("os.version"))
                .append(' ').append(System.getProperty("os.arch"))
                .append(", ").append(Runtime.getRuntime().availableProcessors()).append(" cores, max heap ")
                .append(Runtime.getRuntime().maxMemory() / (1024 * 1024)).append(" MB\n");
        out.append("Method: ").append(REPEATS).append(" repeats per measurement, median reported, " + WARMUP_RUNS + " untimed warm-up runs; fixed seeds.\n");
    }

    private void benchmarkHashing() throws AirportException {
        int tableSize = 16384;
        if (fullMode) {
            tableSize = 131072;
        }
        double[] loadFactors = {0.25, 0.50, 0.75, 0.90};
        out.append("\n--- 1. Hash table lookups (m = ").append(tableSize).append(", max load 0.95 so the table never resizes) ---\n");
        out.append(String.format("%-6s %-8s %-12s %-12s %-14s %-14s %-12s %-12s%n", "alpha", "n",
                "succ ns/op", "fail ns/op", "succ probes", "theory succ", "fail probes", "theory fail"));
        int maxKeys = (int) (0.90 * tableSize);
        ArrayList<Flight> pool = DataGenerator.generate(2 * maxKeys, 5, 11L, DAY);

        for (double alpha : loadFactors) {
            int n = (int) (alpha * tableSize);
            // I set max load 0.95 so the table never grows and I can test each fill level directly.
            FlightHashTable table = new FlightHashTable(tableSize, 0.95, FlightHashTable.DEFAULT_SEED);
            for (int i = 0; i < n; i++) {
                table.insert(pool.get(i));
            }
            String[] present = new String[n];
            String[] absent = new String[n];
            for (int i = 0; i < n; i++) {
                present[i] = pool.get(i).getFlightId();
                absent[i] = pool.get(maxKeys + i).getFlightId();
            }
            long[] successTimes = new long[REPEATS];
            long[] failTimes = new long[REPEATS];
            double successProbes = 0;
            double failProbes = 0;
            for (int run = 0; run < WARMUP_RUNS + REPEATS; run++) {
                table.resetLookupStatistics();
                long start = System.nanoTime();
                for (String id : present) {
                    table.get(id);
                }
                long middle = System.nanoTime();
                successProbes = table.getAverageLookupProbes();
                table.resetLookupStatistics();
                long middle2 = System.nanoTime();
                for (String id : absent) {
                    table.get(id);
                }
                long end = System.nanoTime();
                failProbes = table.getAverageLookupProbes();
                // I only time the runs after the warm-up, when Java has reached full speed.
                if (run >= WARMUP_RUNS) {
                    int r = run - WARMUP_RUNS;
                    successTimes[r] = middle - start;
                    failTimes[r] = end - middle2;
                }
            }
            // I compare the measured probes with the values expected from theory.
            double theorySuccess = 0.5 * (1 + 1 / (1 - alpha));
            double theoryFail = 0.5 * (1 + 1 / ((1 - alpha) * (1 - alpha)));
            out.append(String.format("%-6.2f %-8d %-12.1f %-12.1f %-14.3f %-14.3f %-12.3f %-12.3f%n", alpha, n,
                    (double) median(successTimes) / n, (double) median(failTimes) / n,
                    successProbes, theorySuccess, failProbes, theoryFail));
        }
        out.append("Interpretation: expected O(1) per operation while alpha stays bounded; probes grow like 1/(1-alpha)\n"
                + "(successful) and 1/(1-alpha)^2 (unsuccessful), which is why the registry resizes at alpha = 0.5.\n");
    }

    private void benchmarkBst() {
        int[] sizes = {1000, 2000, 4000};
        if (fullMode) {
            sizes = new int[]{1000, 2000, 4000, 8000};
        }
        out.append("\n--- 2. Runway BST: sorted vs shuffled insertion order ---\n");
        out.append(String.format("%-7s %-9s %-8s %-14s %-14s%n", "n", "order", "height", "insert ms", "search-all ms"));
        for (int n : sizes) {
            Flight[] sortedFlights = new Flight[n];
            for (int i = 0; i < n; i++) {
                sortedFlights[i] = new Flight(String.format("F%06d", i), "XX", "AAA", "BBB", "R1",
                        i * 5, i * 5 + 5, 1 + (i % 3), FlightStatus.SCHEDULED);
            }
            // I shuffle the flights randomly to compare a bushy tree with the long chain that sorted input builds.
            Flight[] shuffledFlights = sortedFlights.clone();
            Random random = new Random(42);
            for (int i = n - 1; i > 0; i--) {
                int j = random.nextInt(i + 1);
                Flight temp = shuffledFlights[i];
                shuffledFlights[i] = shuffledFlights[j];
                shuffledFlights[j] = temp;
            }
            runBstCase(n, "sorted", sortedFlights);
            runBstCase(n, "shuffled", shuffledFlights);
        }
        out.append("Interpretation: cost is O(h) per operation. Sorted keys build a degenerate chain (h = n-1, so\n"
                + "n inserts cost O(n^2)); shuffled keys give h = O(log n) on average.\n");
    }

    private void runBstCase(int n, String label, Flight[] flights) {
        long[] insertTimes = new long[REPEATS];
        long[] searchTimes = new long[REPEATS];
        int height = 0;
        for (int run = 0; run < WARMUP_RUNS + REPEATS; run++) {
            RunwayBST tree = new RunwayBST("R1");
            long start = System.nanoTime();
            for (Flight flight : flights) {
                tree.insert(flight);
            }
            long middle = System.nanoTime();
            for (Flight flight : flights) {
                tree.search(flight.getStartTime(), flight.getFlightId());
            }
            long end = System.nanoTime();
            height = tree.height();
            if (run >= WARMUP_RUNS) {
                int r = run - WARMUP_RUNS;
                insertTimes[r] = middle - start;
                searchTimes[r] = end - middle;
            }
        }
        out.append(String.format("%-7d %-9s %-8d %-14.3f %-14.3f%n", n, label, height,
                median(insertTimes) / 1e6, median(searchTimes) / 1e6));
    }

    private void benchmarkSorting() throws AirportException {
        int[] sizes = {10000, 100000};
        if (fullMode) {
            sizes = new int[]{10000, 100000, 1000000};
        }
        out.append("\n--- 3. Sorting: non-comparison sorts vs merge sort baseline (times in ms) ---\n");
        out.append(String.format("%-9s %-14s %-14s %-16s %-14s%n", "n", "counting(P)", "merge(P)",
                "radix ID", "merge(ID)"));
        for (int n : sizes) {
            ArrayList<Flight> data = DataGenerator.generate(n, 5, 7L, DAY);
            long[] counting = new long[REPEATS];
            long[] mergePriority = new long[REPEATS];
            long[] radixNumeric = new long[REPEATS];
            long[] mergeId = new long[REPEATS];
            for (int run = 0; run < WARMUP_RUNS + REPEATS; run++) {
                long t0 = System.nanoTime();
                SortingAlgorithms.countingSortByPriority(data);
                long t1 = System.nanoTime();
                SortingAlgorithms.mergeSortByPriority(data);
                long t2 = System.nanoTime();
                SortingAlgorithms.radixSortByNumericKey(data);
                long t4 = System.nanoTime();
                SortingAlgorithms.mergeSortById(data);
                long t5 = System.nanoTime();
                if (run >= WARMUP_RUNS) {
                    int r = run - WARMUP_RUNS;
                    counting[r] = t1 - t0;
                    mergePriority[r] = t2 - t1;
                    radixNumeric[r] = t4 - t2;
                    mergeId[r] = t5 - t4;
                }
            }
            out.append(String.format("%-9d %-14.3f %-14.3f %-16.3f %-14.3f%n", n,
                    median(counting) / 1e6, median(mergePriority) / 1e6,
                    median(radixNumeric) / 1e6, median(mergeId) / 1e6));
        }
        out.append("Interpretation: counting sort is O(n + k) with k = 3; radix sort is O(d(n + b)) with d passes\n"
                + "(d = 10 base-63 digits of the ID key) - both linear in n, while merge sort is\n"
                + "O(n log n) and must respect the Omega(n log n) comparison lower bound.\n");
    }

    private void benchmarkMatrices() {
        int[] sizes = {16, 32, 64, 128, 256};
        if (fullMode) {
            sizes = new int[]{16, 32, 64, 128, 256, 512};
        }
        out.append("\n--- 4. Matrix multiplication: classical vs Strassen (times in ms) ---\n");
        out.append(String.format("%-6s %-14s %-20s %-20s %-8s%n", "N", "classical",
                "Strassen cutoff " + MatrixOperations.STRASSEN_CUTOFF, "Strassen cutoff 1", "equal"));
        Random random = new Random(99);
        for (int n : sizes) {
            int[][] a = MatrixOperations.randomMatrix(n, 9, random);
            int[][] b = MatrixOperations.randomMatrix(n, 9, random);
            int repeats = REPEATS;
            if (n >= 256) {
                repeats = 3;
            }
            long[] classical = new long[repeats];
            long[] strassen = new long[repeats];
            long[] strassenNoCutoff = new long[repeats];
            boolean equal = true;
            for (int run = 0; run < WARMUP_RUNS + repeats; run++) {
                long t0 = System.nanoTime();
                int[][] c1 = MatrixOperations.classicalMultiply(a, b);
                long t1 = System.nanoTime();
                int[][] c2 = MatrixOperations.strassenMultiply(a, b);
                long t2 = System.nanoTime();
                long t3 = t2;
                // I only run full Strassen recursion (cutoff 1) for small N because it is very slow.
                if (n <= 64) {
                    int[][] c3 = MatrixOperations.strassenMultiply(a, b, 1);
                    t3 = System.nanoTime();
                    equal = equal && MatrixOperations.equal(c1, c3);
                }
                equal = equal && MatrixOperations.equal(c1, c2);
                if (run >= WARMUP_RUNS) {
                    int r = run - WARMUP_RUNS;
                    classical[r] = t1 - t0;
                    strassen[r] = t2 - t1;
                    strassenNoCutoff[r] = t3 - t2;
                }
            }
            String noCutoff = "(skipped)";
            if (n <= 64) {
                noCutoff = String.format("%.3f", median(strassenNoCutoff) / 1e6);
            }
            String equalText = "NO";
            if (equal) {
                equalText = "yes";
            }
            out.append(String.format("%-6d %-14.3f %-20.3f %-20s %-8s%n", n, median(classical) / 1e6,
                    median(strassen) / 1e6, noCutoff, equalText));
        }
        out.append("Interpretation: Strassen is O(n^2.807) but each level allocates and adds 18 sub-matrices, so the\n"
                + "constant factor is large; for small N (and with cutoff 1) the classical triple loop, which allocates nothing, wins.\n"
                + "The cutoff lets Strassen recurse only while the sub-problems are large enough to profit.");
    }

    // I report the median so one unusually slow or fast run does not skew the result.
    private static long median(long[] values) {
        long[] copy = values.clone();
        for (int i = 1; i < copy.length; i++) {
            long value = copy[i];
            int j = i - 1;
            while (j >= 0 && copy[j] > value) {
                copy[j + 1] = copy[j];
                j--;
            }
            copy[j + 1] = value;
        }
        return copy[copy.length / 2];
    }
}
