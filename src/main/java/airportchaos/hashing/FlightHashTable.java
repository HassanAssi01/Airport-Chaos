package airportchaos.hashing;

import airportchaos.model.Flight;
import airportchaos.util.Trace;

import java.util.ArrayList;
import java.util.Random;

/**
 * Flight registry: hash table with universal hashing and linear probing, keyed by flight_id.
 *
 * ID to integer:  k = (c0*31^(L-1) + ... + c(L-1)) mod p   (polynomial, Horner's rule)
 * Hash function:  h(k) = ((a*k + b) mod p) mod m
 *   p = 2147483647 (prime), a in [1, p-1], b in [0, p-1] (fixed seed), m = table size (starts at 16)
 * Different IDs can give the same k, so lookups always compare the full ID string.
 * Deleted slots become tombstones. The table doubles when (size + tombstones) / m > 0.5.
 */
public class FlightHashTable {

    public static final long PRIME = 2147483647L;
    public static final int ENCODING_BASE = 31;
    public static final int DEFAULT_CAPACITY = 16;
    public static final double DEFAULT_MAX_LOAD = 0.5;
    public static final long DEFAULT_SEED = 310L;

    // the three possible states of a slot
    private static final int EMPTY = 0;
    private static final int OCCUPIED = 1;
    private static final int DELETED = 2;   // tombstone

    private Flight[] entries;
    private int[] slotState;
    private int tableSize;
    private int size;
    private int tombstoneCount;
    private double maxLoadFactor;
    private long a;
    private long b;

    // statistics
    private long collisionCount;
    private long lookupCount;
    private long lookupProbeTotal;
    private int resizeCount;
    private int lastProbeCount;

    public FlightHashTable() {
        this(DEFAULT_CAPACITY, DEFAULT_MAX_LOAD, DEFAULT_SEED);
    }

    /** maxLoadFactor must be below 1.0 so the table always has a free slot. */
    public FlightHashTable(int initialCapacity, double maxLoadFactor, long seed) {
        if (initialCapacity < 1) {
            initialCapacity = 1;
        }
        tableSize = initialCapacity;
        this.maxLoadFactor = maxLoadFactor;
        entries = new Flight[tableSize];
        slotState = new int[tableSize];
        Random random = new Random(seed);
        a = 1 + (long) (random.nextDouble() * (PRIME - 1));   // 1 <= a <= p-1
        b = (long) (random.nextDouble() * PRIME);             // 0 <= b <= p-1
    }

    /** Polynomial encoding of an alphanumeric ID into an integer in [0, p) (Horner's rule). */
    public static long encode(String flightId) {
        long key = 0;
        for (int i = 0; i < flightId.length(); i++) {
            key = (key * ENCODING_BASE + flightId.charAt(i)) % PRIME;
        }
        return key;
    }

    /** Universal hash h(k) = ((a*k + b) mod p) mod m. a*k < 2^62, so a long never overflows. */
    public int hash(String flightId) {
        long key = encode(flightId);
        return (int) (((a * key + b) % PRIME) % tableSize);
    }

    /** What a slot contains, for TRACE output. */
    private String describeSlot(int slot) {
        if (slotState[slot] == EMPTY) {
            return "EMPTY";
        }
        if (slotState[slot] == DELETED) {
            return "TOMBSTONE";
        }
        return entries[slot].getFlightId();
    }

    /** TRACE line for one probe, e.g. "probe 2: slot 140 = EMPTY -> not found". */
    private void traceProbe(int probes, int slot, String result) {
        if (Trace.enabled) {
            Trace.print("  probe " + probes + ": slot " + slot + " = " + describeSlot(slot) + " -> " + result);
        }
    }

    // insert

    /**
     * Inserts a flight in two steps:
     *   1. if the ID is already in the table, refuse it (duplicate);
     *   2. otherwise walk from h(k) to the first free slot (EMPTY or TOMBSTONE) and store it there.
     */
    public boolean insert(Flight flight) {
        String flightId = flight.getFlightId();
        if (findSlot(flightId) != -1) {
            if (Trace.enabled) {
                Trace.print("HASH insert '" + flightId + "' refused: DUPLICATE");
            }
            return false;
        }
        if (size + tombstoneCount + 1 > maxLoadFactor * tableSize) {
            resize(tableSize * 2);
        }
        if (Trace.enabled) {
            Trace.print("HASH insert '" + flightId + "': k=" + encode(flightId) + ", h(k)=" + hash(flightId) + ", m=" + tableSize);
        }
        int slot = findFreeSlot(flightId);
        collisionCount += lastProbeCount - 1;   // every occupied slot we had to skip is a collision
        if (slotState[slot] == DELETED) {
            tombstoneCount--;                    // the tombstone is reused
        }
        entries[slot] = flight;
        slotState[slot] = OCCUPIED;
        size++;
        return true;
    }

    /** Walks from h(k) (linear probing) to the first slot that is EMPTY or a TOMBSTONE and returns it. */
    private int findFreeSlot(String flightId) {
        int slot = hash(flightId);
        int probes = 1;
        while (slotState[slot] == OCCUPIED) {
            traceProbe(probes, slot, "occupied, try next");
            slot = (slot + 1) % tableSize;
            probes++;
        }
        traceProbe(probes, slot, "store here");
        lastProbeCount = probes;
        return slot;
    }

    // lookup

    /**
     * Linear probing lookup: walk from h(k) one slot at a time.
     *   EMPTY slot       -> the ID is not in the table, stop
     *   same ID          -> found, stop
     *   other ID or TOMBSTONE -> keep probing
     * Returns the slot that holds the ID, or -1.
     */
    private int findSlot(String flightId) {
        int slot = hash(flightId);
        if (Trace.enabled) {
            Trace.print("HASH lookup '" + flightId + "': k=" + encode(flightId) + ", h(k)=" + slot + ", m=" + tableSize);
        }
        int probes = 0;
        int foundSlot = -1;
        while (probes < tableSize) {
            probes++;
            if (slotState[slot] == EMPTY) {
                traceProbe(probes, slot, "not found");
                break;
            }
            // compare the full string: different IDs can have the same k
            if (slotState[slot] == OCCUPIED && entries[slot].getFlightId().equals(flightId)) {
                traceProbe(probes, slot, "MATCH");
                foundSlot = slot;
                break;
            }
            traceProbe(probes, slot, "continue");
            slot = (slot + 1) % tableSize;
        }
        lastProbeCount = probes;
        lookupProbeTotal += probes;
        lookupCount++;
        return foundSlot;
    }

    public Flight get(String flightId) {
        int slot = findSlot(flightId);
        if (slot == -1) {
            return null;
        }
        return entries[slot];
    }

    public boolean contains(String flightId) {
        return findSlot(flightId) != -1;
    }

    // delete

    /** Deletes by marking the slot as a tombstone. Returns the removed flight, or null. */
    public Flight remove(String flightId) {
        int slot = findSlot(flightId);
        if (slot == -1) {
            return null;
        }
        Flight removed = entries[slot];
        entries[slot] = null;
        slotState[slot] = DELETED;
        size--;
        tombstoneCount++;
        if (Trace.enabled) {
            Trace.print("  slot " + slot + " marked as TOMBSTONE");
        }
        return removed;
    }

    // resize

    /** Builds a table twice as big and places every flight again (rehashing). Tombstones disappear. */
    private void resize(int newSize) {
        if (Trace.enabled) {
            Trace.print("HASH resize: m " + tableSize + " -> " + newSize + " (size=" + size + ", tombstones=" + tombstoneCount + ")");
        }
        Flight[] oldEntries = entries;
        int[] oldState = slotState;
        int oldSize = tableSize;

        tableSize = newSize;
        entries = new Flight[tableSize];
        slotState = new int[tableSize];
        size = 0;
        tombstoneCount = 0;
        resizeCount++;

        boolean traceWasOn = Trace.enabled;
        Trace.enabled = false;   // do not print a probe line for every rehashed flight
        for (int i = 0; i < oldSize; i++) {
            if (oldState[i] == OCCUPIED) {
                int slot = findFreeSlot(oldEntries[i].getFlightId());
                entries[slot] = oldEntries[i];
                slotState[slot] = OCCUPIED;
                size++;
            }
        }
        Trace.enabled = traceWasOn;
    }

    /** All live flights in slot order (callers sort them if they need an order). */
    public ArrayList<Flight> getAllFlights() {
        ArrayList<Flight> result = new ArrayList<>();
        for (int i = 0; i < tableSize; i++) {
            if (slotState[i] == OCCUPIED) {
                result.add(entries[i]);
            }
        }
        return result;
    }

    // statistics

    public int size() { return size; }
    public int getTableSize() { return tableSize; }
    public int getTombstoneCount() { return tombstoneCount; }
    public long getCollisionCount() { return collisionCount; }
    public int getResizeCount() { return resizeCount; }
    public int getLastProbeCount() { return lastProbeCount; }

    public double getLoadFactor() {
        return (double) size / tableSize;
    }

    public double getAverageLookupProbes() {
        if (lookupCount == 0) {
            return 0.0;
        }
        return (double) lookupProbeTotal / lookupCount;
    }

    /** Used by the benchmark to measure lookups separately. */
    public void resetLookupStatistics() {
        lookupProbeTotal = 0;
        lookupCount = 0;
    }

    public String getStatistics() {
        String text = "Hash registry (universal hashing + linear probing)\n";
        text += String.format("  h(k) = ((a*k + b) mod p) mod m, p = %d, a = %d, b = %d, m = %d%n", PRIME, a, b, tableSize);
        text += "  encoding k = polynomial base " + ENCODING_BASE + " over ASCII codes, mod p\n";
        text += String.format("  entries = %d, tombstones = %d, load factor = %.3f (max %.2f)%n",
                size, tombstoneCount, getLoadFactor(), maxLoadFactor);
        text += String.format("  collisions during inserts = %d, resizes = %d%n", collisionCount, resizeCount);
        text += String.format("  avg probes per lookup = %.3f over %d lookups, last operation probes = %d",
                getAverageLookupProbes(), lookupCount, lastProbeCount);
        return text;
    }
}
