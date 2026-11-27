package airportchaos.matrix;

import airportchaos.model.Flight;
import airportchaos.scheduling.AirportSystem;
import airportchaos.sorting.SortingAlgorithms;
import airportchaos.util.AirportException;

import java.util.ArrayList;

/**
 * Origin-to-destination flight-count matrix A (airports in alphabetical order) and A x A,
 * which counts two-leg routes. It does not represent passengers or real connections.
 */
public class RouteMatrix {

    private ArrayList<String> airports;
    private int[][] counts;

    public RouteMatrix(AirportSystem system) throws AirportException {
        ArrayList<Flight> flights = system.getRegistry().getAllFlights();
        if (flights.isEmpty()) {
            throw new AirportException("No flights loaded - run LOAD first");
        }
        // 1) collect every airport code once (linear search for duplicates; there are only a few airports)
        ArrayList<String> uniqueCodes = new ArrayList<>();
        for (int i = 0; i < flights.size(); i++) {
            addIfMissing(uniqueCodes, flights.get(i).getOrigin());
            addIfMissing(uniqueCodes, flights.get(i).getDestination());
        }
        // 2) put them in lexicographic order with our own insertion sort
        airports = SortingAlgorithms.insertionSortStrings(uniqueCodes);

        // 3) count the flights for every (origin, destination) pair
        int n = airports.size();
        counts = new int[n][n];
        for (int i = 0; i < flights.size(); i++) {
            int row = findIndex(airports, flights.get(i).getOrigin());
            int column = findIndex(airports, flights.get(i).getDestination());
            counts[row][column]++;
        }
    }

    private static void addIfMissing(ArrayList<String> list, String code) {
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).equals(code)) {
                return;
            }
        }
        list.add(code);
    }

    /** Binary search in the sorted airport list. Returns -1 if the code is not there. */
    private static int findIndex(ArrayList<String> sortedCodes, String code) {
        int low = 0;
        int high = sortedCodes.size() - 1;
        while (low <= high) {
            int middle = (low + high) / 2;
            int cmp = sortedCodes.get(middle).compareTo(code);
            if (cmp == 0) {
                return middle;
            }
            if (cmp < 0) {
                low = middle + 1;
            } else {
                high = middle - 1;
            }
        }
        return -1;
    }

    public String report() {
        int n = airports.size();
        String text = "===== MATRIX: origin-to-destination flight-count matrix =====\n";
        text += "N = " + n + " unique airports (lexicographic): " + String.join(" ", airports) + "\n";
        text += "A (row = origin, column = destination):\n";
        text += formatMatrix(counts);

        int[][] classical = MatrixOperations.classicalMultiply(counts, counts);
        int[][] strassen = MatrixOperations.strassenMultiply(counts, counts);
        int[][] strassenFull = MatrixOperations.strassenMultiply(counts, counts, 1);

        text += "A x A = two-leg route-count PROXY (not passengers, not guaranteed connections)\n";
        text += formatMatrix(classical);
        text += "Classical vs Strassen (cutoff " + MatrixOperations.STRASSEN_CUTOFF + "): " + sameText(classical, strassen) + "\n";
        text += "Classical vs Strassen (cutoff 1, full recursion, padded to " + MatrixOperations.nextPowerOfTwo(n)
                + "): " + sameText(classical, strassenFull);
        return text;
    }

    private static String sameText(int[][] first, int[][] second) {
        if (MatrixOperations.equal(first, second)) {
            return "IDENTICAL";
        }
        return "DIFFERENT";
    }

    private String formatMatrix(int[][] matrix) {
        String text = "      ";
        for (int i = 0; i < airports.size(); i++) {
            text += String.format("%6s", airports.get(i));
        }
        text += "\n";
        for (int i = 0; i < matrix.length; i++) {
            text += String.format("%6s", airports.get(i));
            for (int j = 0; j < matrix.length; j++) {
                text += String.format("%6d", matrix[i][j]);
            }
            text += "\n";
        }
        return text;
    }
}
