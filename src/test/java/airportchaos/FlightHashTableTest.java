package airportchaos;

import airportchaos.hashing.FlightHashTable;
import airportchaos.model.Flight;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlightHashTableTest {

    private static Flight make(String id) {
        return TestData.flight(id, "R1", "09:00", "09:05", 1);
    }

    @Test
    void collisionsAndTombstonesKeepProbeChainsWorking() {
        // small table (only 2 flights, so it never resizes) to force two IDs onto the same home slot
        FlightHashTable table = new FlightHashTable(16, 0.5, FlightHashTable.DEFAULT_SEED);
        String firstId = null;
        String secondId = null;
        for (int i = 0; i < 1000 && secondId == null; i++) {
            for (int j = i + 1; j < 1000; j++) {
                if (table.hash("C" + i) == table.hash("C" + j)) {
                    firstId = "C" + i;
                    secondId = "C" + j;
                    break;
                }
            }
        }
        assertNotNull(secondId, "expected two IDs with the same home slot");

        assertTrue(table.insert(make(firstId)));
        assertTrue(table.insert(make(secondId)));
        assertEquals(1, table.getCollisionCount(), "second insert meets the first one");
        assertEquals(2, table.getLastProbeCount());

        // delete the first: its slot becomes a tombstone, the second must still be reachable
        assertNotNull(table.remove(firstId));
        assertEquals(1, table.getTombstoneCount());
        assertNotNull(table.get(secondId), "lookup must probe past the tombstone");
        assertEquals(2, table.getLastProbeCount());
        assertNull(table.get(firstId));

        // re-inserting reuses the tombstone slot
        assertTrue(table.insert(make(firstId)));
        assertEquals(0, table.getTombstoneCount());
        assertFalse(table.insert(make(secondId)), "duplicate detection must look past tombstones");
    }

    @Test
    void resizeRehashesEverything() {
        FlightHashTable table = new FlightHashTable();
        assertEquals(16, table.getTableSize());
        for (int i = 0; i < 300; i++) {
            assertTrue(table.insert(make("F" + i)));
        }
        assertTrue(table.getResizeCount() >= 5);
        assertTrue(table.getLoadFactor() <= FlightHashTable.DEFAULT_MAX_LOAD);
        assertEquals(1024, table.getTableSize());
        for (int i = 0; i < 300; i++) {
            assertNotNull(table.get("F" + i));
        }
        for (int i = 0; i < 300; i += 2) {
            assertNotNull(table.remove("F" + i));
        }
        assertEquals(150, table.size());
        assertEquals(150, table.getTombstoneCount());
        for (int i = 1; i < 300; i += 2) {
            assertNotNull(table.get("F" + i));
        }
    }
}
