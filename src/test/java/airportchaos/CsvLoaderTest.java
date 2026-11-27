package airportchaos;

import airportchaos.model.Flight;
import airportchaos.scheduling.AirportSystem;
import airportchaos.util.CsvLoader;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CsvLoaderTest {

    @Test
    void invalidRowsAndDuplicateIdsAreRejected() throws Exception {
        AirportSystem system = new AirportSystem();
        CsvLoader loader = system.loadCsv(TestData.INVALID_CSV);
        assertEquals(3, loader.getLoadedCount());       // V001, V009, V010
        assertEquals(12, loader.getRejectedCount());
        assertNotNull(system.findFlight("V001"));
        assertNotNull(system.findFlight("V009"));        // starts exactly when V001 ends -> allowed
        assertNotNull(system.findFlight("V010"));        // same time as V001 but other runway -> allowed
        assertNull(system.findFlight("V008"));           // overlaps V001 on R1
        // the FIRST V001 (BA) is kept, the duplicate (AA) is rejected
        Flight kept = system.findFlight("V001");
        assertEquals("BA", kept.getAirline());
        boolean duplicateReported = false;
        for (String error : loader.getErrors()) {
            if (error.contains("Duplicate flight ID 'V001'")) {
                duplicateReported = true;
            }
        }
        assertTrue(duplicateReported);
    }
}
