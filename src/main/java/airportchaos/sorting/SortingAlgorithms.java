package airportchaos.sorting;

import airportchaos.model.Flight;
import airportchaos.util.Trace;

import java.util.ArrayList;

/**
 * Sorting algorithms (no library sorts): counting sort by priority, LSD radix sort on a numeric
 * key from the flight ID, merge sort as the comparison baseline, and insertion sort for small lists.
 */
public class SortingAlgorithms {

    public static final int MAX_PRIORITY = 3;
    public static final int NUMERIC_KEY_LENGTH = 10;   // characters packed into the numeric key
    public static final int NUMERIC_KEY_BASE = 63;     // digit 0 = padding, 1..62 = [0-9A-Za-z]

    // counting sort

    /** Stable counting sort on priority (1 = highest). Returns a new list; the input is not changed. */
    public static ArrayList<Flight> countingSortByPriority(ArrayList<Flight> input) {
        int n = input.size();

        // 1) count how many flights have each priority
        int[] priorityCount = new int[MAX_PRIORITY + 1];
        for (int i = 0; i < n; i++) {
            priorityCount[input.get(i).getPriority()]++;
        }
        if (Trace.enabled) {
            Trace.print("COUNTING SORT counts: P1=" + priorityCount[1] + ", P2=" + priorityCount[2] + ", P3=" + priorityCount[3]);
        }

        // 2) cumulative counts: priorityCount[p] = number of flights with priority <= p
        for (int p = 1; p <= MAX_PRIORITY; p++) {
            priorityCount[p] += priorityCount[p - 1];
        }
        if (Trace.enabled) {
            Trace.print("COUNTING SORT cumulative counts: P1=" + priorityCount[1] + ", P2=" + priorityCount[2]
                    + ", P3=" + priorityCount[3]);
        }

        // 3) place each flight; walk BACKWARDS so equal keys keep their relative order (stability)
        Flight[] output = new Flight[n];
        for (int i = n - 1; i >= 0; i--) {
            int priority = input.get(i).getPriority();
            output[priorityCount[priority] - 1] = input.get(i);
            priorityCount[priority]--;
        }
        return toList(output);
    }

    // numeric-key LSD radix sort

    /** Digit value of one ID character: '0'-'9' -> 1..10, 'A'-'Z' -> 11..36, 'a'-'z' -> 37..62. */
    private static int characterCode(char c) {
        if (c >= '0' && c <= '9') {
            return 1 + (c - '0');
        }
        if (c >= 'A' && c <= 'Z') {
            return 11 + (c - 'A');
        }
        if (c >= 'a' && c <= 'z') {
            return 37 + (c - 'a');
        }
        return 0;
    }

    /**
     * Numeric key of an ID: its first 10 characters as a base-63 number (0 = padding).
     * The digit codes follow ASCII order, so for IDs up to 10 characters the key order equals the string order.
     */
    public static long numericKey(String flightId) {
        long key = 0;
        for (int i = 0; i < NUMERIC_KEY_LENGTH; i++) {
            int code = 0;
            if (i < flightId.length()) {
                code = characterCode(flightId.charAt(i));
            }
            key = key * NUMERIC_KEY_BASE + code;
        }
        return key;
    }

    /**
     * LSD radix sort on numericKey(id): one stable counting sort per base-63 digit,
     * least significant digit first (exp = 1, 63, 63^2, ..., 63^9).
     * IDs longer than 10 characters can share a key; those ties are then sorted by the full string.
     */
    public static ArrayList<Flight> radixSortByNumericKey(ArrayList<Flight> input) {
        int n = input.size();
        Flight[] flights = toArray(input);
        long[] keys = new long[n];
        for (int i = 0; i < n; i++) {
            keys[i] = numericKey(flights[i].getFlightId());
        }

        long exp = 1;
        for (int pass = 1; pass <= NUMERIC_KEY_LENGTH; pass++) {
            countingSortByDigit(flights, keys, exp);
            if (Trace.enabled) {
                Trace.print("RADIX(numeric) pass " + pass + " on base-63 digit " + (pass - 1) + ": " + preview(flights));
            }
            exp = exp * NUMERIC_KEY_BASE;
        }

        // collision-safe tie strategy: sort each run of equal keys by the full original string
        int runStart = 0;
        while (runStart < n) {
            int runEnd = runStart + 1;
            while (runEnd < n && keys[runEnd] == keys[runStart]) {
                runEnd++;
            }
            if (runEnd - runStart > 1) {
                insertionSortRunById(flights, runStart, runEnd);
            }
            runStart = runEnd;
        }
        return toList(flights);
    }

    /**
     * One radix pass: stable counting sort of the flights by the base-63 digit (key / exp) % 63.
     * keys[i] is the numeric key of flights[i]; both arrays are reordered together.
     */
    private static void countingSortByDigit(Flight[] flights, long[] keys, long exp) {
        int n = flights.length;
        Flight[] output = new Flight[n];
        long[] outputKeys = new long[n];
        int[] count = new int[NUMERIC_KEY_BASE];

        // 1. count digit occurrences
        for (int i = 0; i < n; i++) {
            int digit = (int) ((keys[i] / exp) % NUMERIC_KEY_BASE);
            count[digit]++;
        }

        // 2. cumulative counts
        for (int digit = 1; digit < NUMERIC_KEY_BASE; digit++) {
            count[digit] += count[digit - 1];
        }

        // 3. place elements, walking BACKWARDS for stability
        for (int i = n - 1; i >= 0; i--) {
            int digit = (int) ((keys[i] / exp) % NUMERIC_KEY_BASE);
            output[count[digit] - 1] = flights[i];
            outputKeys[count[digit] - 1] = keys[i];
            count[digit]--;
        }

        // 4. copy output back
        for (int i = 0; i < n; i++) {
            flights[i] = output[i];
            keys[i] = outputKeys[i];
        }
    }

    /** Insertion sort of flights[from .. to-1] by full flight ID. */
    private static void insertionSortRunById(Flight[] flights, int from, int to) {
        for (int i = from + 1; i < to; i++) {
            Flight value = flights[i];
            int j = i - 1;
            while (j >= from && flights[j].getFlightId().compareTo(value.getFlightId()) > 0) {
                flights[j + 1] = flights[j];
                j--;
            }
            flights[j + 1] = value;
        }
    }

    // crisis recovery order

    /** Recovery order: priority (1 first), then ORIGINAL start time, then flight ID. Negative = first comes first. */
    public static int compareForRecovery(Flight first, Flight second) {
        if (first.getPriority() != second.getPriority()) {
            return first.getPriority() - second.getPriority();
        }
        if (first.getOriginalStart() != second.getOriginalStart()) {
            return first.getOriginalStart() - second.getOriginalStart();
        }
        return first.getFlightId().compareTo(second.getFlightId());
    }

    /** Insertion sort into recovery order (the list of affected flights is short). */
    public static ArrayList<Flight> sortForRecovery(ArrayList<Flight> input) {
        ArrayList<Flight> items = new ArrayList<>(input);   // sort a copy
        for (int i = 1; i < items.size(); i++) {
            Flight value = items.get(i);
            int j = i - 1;
            while (j >= 0 && compareForRecovery(items.get(j), value) > 0) {
                items.set(j + 1, items.get(j));
                j--;
            }
            items.set(j + 1, value);
        }
        return items;
    }

    // airport codes

    /** Insertion sort for a short list of strings (the unique airport codes). Returns a new list. */
    public static ArrayList<String> insertionSortStrings(ArrayList<String> input) {
        ArrayList<String> items = new ArrayList<>(input);   // sort a copy
        for (int i = 1; i < items.size(); i++) {
            String value = items.get(i);
            int j = i - 1;
            while (j >= 0 && items.get(j).compareTo(value) > 0) {
                items.set(j + 1, items.get(j));
                j--;
            }
            items.set(j + 1, value);
        }
        return items;
    }

    // comparison baseline (merge sort)

    public static ArrayList<Flight> mergeSortByPriority(ArrayList<Flight> input) {
        Flight[] items = toArray(input);
        mergeSort(items, new Flight[items.length], 0, items.length - 1, true);
        return toList(items);
    }

    public static ArrayList<Flight> mergeSortById(ArrayList<Flight> input) {
        Flight[] items = toArray(input);
        mergeSort(items, new Flight[items.length], 0, items.length - 1, false);
        return toList(items);
    }

    /** Compares by priority (byPriority = true) or by flight ID (byPriority = false). */
    private static int compareFlights(Flight first, Flight second, boolean byPriority) {
        if (byPriority) {
            return first.getPriority() - second.getPriority();
        }
        return first.getFlightId().compareTo(second.getFlightId());
    }

    /** Classic top-down merge sort, O(n log n), stable (it takes from the left half on ties). */
    private static void mergeSort(Flight[] items, Flight[] buffer, int low, int high, boolean byPriority) {
        if (low >= high) {
            return;
        }
        int middle = (low + high) / 2;
        mergeSort(items, buffer, low, middle, byPriority);
        mergeSort(items, buffer, middle + 1, high, byPriority);

        // merge the two sorted halves into the buffer, then copy back
        int left = low;
        int right = middle + 1;
        int index = low;
        while (left <= middle && right <= high) {
            if (compareFlights(items[left], items[right], byPriority) <= 0) {
                buffer[index] = items[left];
                left++;
            } else {
                buffer[index] = items[right];
                right++;
            }
            index++;
        }
        while (left <= middle) {
            buffer[index] = items[left];
            left++;
            index++;
        }
        while (right <= high) {
            buffer[index] = items[right];
            right++;
            index++;
        }
        for (int i = low; i <= high; i++) {
            items[i] = buffer[i];
        }
    }

    // helpers

    /** True if, among flights with equal priority, the output keeps the input order. */
    public static boolean isStableByPriority(ArrayList<Flight> input, ArrayList<Flight> output) {
        for (int i = 1; i < output.size(); i++) {
            Flight previous = output.get(i - 1);
            Flight next = output.get(i);
            if (previous.getPriority() == next.getPriority()
                    && positionIn(input, previous) > positionIn(input, next)) {
                return false;
            }
        }
        return true;
    }

    /** Linear search for the position of this exact object in the list (-1 if absent). */
    private static int positionIn(ArrayList<Flight> list, Flight target) {
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i) == target) {
                return i;
            }
        }
        return -1;
    }

    private static Flight[] toArray(ArrayList<Flight> list) {
        Flight[] items = new Flight[list.size()];
        for (int i = 0; i < items.length; i++) {
            items[i] = list.get(i);
        }
        return items;
    }

    private static ArrayList<Flight> toList(Flight[] items) {
        ArrayList<Flight> result = new ArrayList<>();
        for (int i = 0; i < items.length; i++) {
            result.add(items[i]);
        }
        return result;
    }

    /** First few IDs of an array, for TRACE output. */
    private static String preview(Flight[] items) {
        String text = "";
        int shown = items.length;
        if (shown > 6) {
            shown = 6;
        }
        for (int i = 0; i < shown; i++) {
            text += items[i].getFlightId() + " ";
        }
        if (items.length > shown) {
            text += "... (" + items.length + " items)";
        }
        return text.trim();
    }
}
