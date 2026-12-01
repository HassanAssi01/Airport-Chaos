package airportchaos.hashing;

import airportchaos.model.Flight;
import airportchaos.util.Trace;

import java.util.ArrayList;
import java.util.Random;

// I store flights by ID in a hash table; if a slot is taken, I try the next one (linear probing).
public class FlightHashTable {
    // I use the large prime 2^31 - 1 as p in the hash formula.
    public static final long PRIME = 2147483647L;
    public static final int ENCODING_BASE = 31;
    public static final int DEFAULT_CAPACITY = 16;
    public static final double DEFAULT_MAX_LOAD = 0.5;
    public static final long DEFAULT_SEED = 310L;

    // I mark removed slots as DELETED (tombstones) so the search for other keys does not stop early.
    private static final int EMPTY = 0;
    private static final int OCCUPIED = 1;
    private static final int DELETED = 2;

    private Flight[] entries;
    private int[] slotState;
    private int tableSize;
    private int size;
    private int tombstoneCount;
    private double maxLoadFactor;
    private long a;
    private long b;

    private long collisionCount;
    private long lookupCount;
    private long lookupProbeTotal;
    private int resizeCount;
    private int lastProbeCount;

    public FlightHashTable() {
        this(DEFAULT_CAPACITY, DEFAULT_MAX_LOAD, DEFAULT_SEED);
    }

    public FlightHashTable(int initialCapacity, double maxLoadFactor, long seed) {
        if (initialCapacity < 1) {
            initialCapacity = 1;
        }
        tableSize = initialCapacity;
        this.maxLoadFactor = maxLoadFactor;
        entries = new Flight[tableSize];
        slotState = new int[tableSize];
        Random random = new Random(seed);
        // I pick a and b at random (fixed seed): h(k) = ((a*k + b) mod p) mod m.
        a = 1 + (long) (random.nextDouble() * (PRIME - 1));
        b = (long) (random.nextDouble() * PRIME);
    }

    // I turn the ID into a number by combining its characters one by one (base 31), mod p.
    public static long encode(String flightId) {
        long key = 0;
        for (int i = 0; i < flightId.length(); i++) {
            key = (key * ENCODING_BASE + flightId.charAt(i)) % PRIME;
        }
        return key;
    }

    public int hash(String flightId) {
        long key = encode(flightId);
        // I map the number into a slot index between 0 and m - 1.
        return (int) (((a * key + b) % PRIME) % tableSize);
    }

    private String describeSlot(int slot) {
        if (slotState[slot] == EMPTY) {
            return "EMPTY";
        }
        if (slotState[slot] == DELETED) {
            return "TOMBSTONE";
        }
        return entries[slot].getFlightId();
    }

    private void traceProbe(int probes, int slot, String result) {
        if (Trace.enabled) {
            Trace.print("  probe " + probes + ": slot " + slot + " = " + describeSlot(slot) + " -> " + result);
        }
    }

    public boolean insert(Flight flight) {
        String flightId = flight.getFlightId();
        if (findSlot(flightId) != -1) {
            if (Trace.enabled) {
                Trace.print("HASH insert '" + flightId + "' refused: DUPLICATE");
            }
            return false;
        }
        // I count tombstones in the load, since they also make searches longer.
        if (size + tombstoneCount + 1 > maxLoadFactor * tableSize) {
            resize(tableSize * 2);
        }
        if (Trace.enabled) {
            Trace.print("HASH insert '" + flightId + "': k=" + encode(flightId) + ", h(k)=" + hash(flightId) + ", m=" + tableSize);
        }
        int slot = findFreeSlot(flightId);
        collisionCount += lastProbeCount - 1;
        if (slotState[slot] == DELETED) {
            tombstoneCount--;
        }
        entries[slot] = flight;
        slotState[slot] = OCCUPIED;
        size++;
        return true;
    }

    private int findFreeSlot(String flightId) {
        int slot = hash(flightId);
        int probes = 1;
        // I let an insert reuse a tombstone slot.
        while (slotState[slot] == OCCUPIED) {
            traceProbe(probes, slot, "occupied, try next");
            slot = (slot + 1) % tableSize;
            probes++;
        }
        traceProbe(probes, slot, "store here");
        lastProbeCount = probes;
        return slot;
    }

    private int findSlot(String flightId) {
        int slot = hash(flightId);
        if (Trace.enabled) {
            Trace.print("HASH lookup '" + flightId + "': k=" + encode(flightId) + ", h(k)=" + slot + ", m=" + tableSize);
        }
        int probes = 0;
        int foundSlot = -1;
        // I cap the probes at m so a table full of tombstones cannot loop forever.
        while (probes < tableSize) {
            probes++;
            // I stop at EMPTY but keep going past tombstones, the key may be further on.
            if (slotState[slot] == EMPTY) {
                traceProbe(probes, slot, "not found");
                break;
            }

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

    public Flight remove(String flightId) {
        int slot = findSlot(flightId);
        if (slot == -1) {
            return null;
        }
        Flight removed = entries[slot];
        entries[slot] = null;
        // I leave a tombstone instead of EMPTY so later keys stay reachable.
        slotState[slot] = DELETED;
        size--;
        tombstoneCount++;
        if (Trace.enabled) {
            Trace.print("  slot " + slot + " marked as TOMBSTONE");
        }
        return removed;
    }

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
        // I silence tracing while rehashing so the trace only shows the user's operation.
        Trace.enabled = false;
        // I rehash only live entries, which also clears every tombstone.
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

    public ArrayList<Flight> getAllFlights() {
        ArrayList<Flight> result = new ArrayList<>();
        for (int i = 0; i < tableSize; i++) {
            if (slotState[i] == OCCUPIED) {
                result.add(entries[i]);
            }
        }
        return result;
    }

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
