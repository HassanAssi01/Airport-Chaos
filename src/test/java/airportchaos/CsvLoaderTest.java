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
        assertEquals(3, loader.getLoadedCount());
        assertEquals(12, loader.getRejectedCount());
        assertNotNull(system.findFlight("V001"));
        assertNotNull(system.findFlight("V009"));
        assertNotNull(system.findFlight("V010"));
        assertNull(system.findFlight("V008"));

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
