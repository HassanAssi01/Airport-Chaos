package airportchaos;

import airportchaos.model.Flight;
import airportchaos.model.FlightStatus;
import airportchaos.scenarios.CrisisManager;
import airportchaos.scenarios.CrisisReport;
import airportchaos.scenarios.ReportEntry;
import airportchaos.scheduling.AirportSystem;
import airportchaos.trees.RunwayBST;
import airportchaos.util.AirportException;
import airportchaos.util.TimeUtil;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Fresh-load regression tests of the three
 * official scenarios on data/airport_flights.csv (checked through invariants, so they stay valid
 * for any file with the official schema).
 */
class CrisisScenarioTest {

    private static AirportSystem freshLoad(String path) throws AirportException {
        AirportSystem system = new AirportSystem();
        system.loadCsv(path);
        return system;
    }

    /** Snapshot "id start end status" of every flight, to detect unwanted movements. */
    private static String[] snapshot(AirportSystem system) {
        ArrayList<Flight> flights = system.getAllFlightsSortedById();
        String[] rows = new String[flights.size()];
        for (int i = 0; i < flights.size(); i++) {
            Flight f = flights.get(i);
            rows[i] = f.getFlightId() + " " + f.getRunway() + " " + f.getStartTime() + " " + f.getEndTime() + " " + f.getStatus();
        }
        return rows;
    }

    // official file: fresh-load regressions

    @Test
    void officialScenarioARegression() throws AirportException {
        AirportSystem system = freshLoad(TestData.OFFICIAL_CSV);
        String[] before = snapshot(system);
        int closeStart = TimeUtil.parse("2026-11-27 09:00");
        int closeEnd = TimeUtil.parse("2026-11-27 11:00");
        CrisisReport report = new CrisisManager(system).runwayClosure("R1", closeStart, closeEnd);

        assertEquals(report.getAffectedCount(), report.getDelayedCount() + report.getCancelledCount());
        int delaySum = 0;
        for (ReportEntry entry : report.getEntries()) {
            Flight f = system.findFlight(entry.getFlightId());
            assertEquals("R1", f.getRunway(), "original runway kept");
            assertTrue(entry.getOldStart() < closeEnd);
            if (f.getStatus() == FlightStatus.DELAYED) {
                assertTrue(f.getStartTime() >= closeEnd, "never inside the closure");
                assertTrue(f.getStartTime() - f.getOriginalStart() <= CrisisManager.MAX_DELAY_MINUTES);
                assertEquals(0, (f.getStartTime() - closeEnd) % 5, "5-minute increments from the closure end");
                assertEquals(f.getOriginalEnd() - f.getOriginalStart(), f.getDuration(), "duration preserved");
                delaySum += f.getDelayMinutes();
            }
        }
        assertEquals(report.getTotalDelayMinutes(), delaySum);
        // every flight NOT in the report is exactly where it was
        String[] after = snapshot(system);
        ArrayList<String> affected = report.getAffectedIds();
        for (int i = 0; i < before.length; i++) {
            String id = before[i].substring(0, before[i].indexOf(' '));
            if (!affected.contains(id)) {
                assertEquals(before[i], after[i]);
            }
        }
        // nothing active remains in the closure window on R1
        assertFalse(system.hasConflict("R1", closeStart, closeEnd));
        assertTrue(system.validateConsistency().isEmpty());
    }

    @Test
    void officialScenarioBRegression() throws AirportException {
        AirportSystem system = freshLoad(TestData.OFFICIAL_CSV);
        int sizeBefore = system.getRegistry().size();
        CrisisManager manager = new CrisisManager(system);
        Flight request = CrisisManager.officialEmergencyFlight();
        CrisisReport report = new CrisisReport("B");
        int offered = manager.planEmergencyInsert(request, report);
        boolean requestedFree = !system.hasConflict("R1", request.getStartTime(), request.getEndTime());
        assertEquals(requestedFree, report.getConflictIds().isEmpty());
        if (!requestedFree) {
            assertTrue(offered > request.getStartTime());
            // every earlier 5-minute candidate really is blocked
            for (int t = request.getStartTime(); t < offered; t += 5) {
                assertTrue(system.hasConflict("R1", t, t + 5));
            }
        }
        manager.insertEmergency(request, offered, report);
        assertEquals(sizeBefore + 1, system.getRegistry().size());
        assertTrue(system.validateConsistency().isEmpty());
    }

    @Test
    void officialScenarioCRegression() throws AirportException {
        AirportSystem system = freshLoad(TestData.OFFICIAL_CSV);
        int from = TimeUtil.parse("2026-11-27 14:00");
        int to = TimeUtil.parse("2026-11-27 15:00");
        int expected = 0;
        for (RunwayBST runway : system.getRunways()) {
            for (Flight f : runway.inorder()) {
                if (f.getStartTime() >= from && f.getStartTime() < to) {
                    expected++;
                }
            }
        }
        int registrySize = system.getRegistry().size();
        CrisisReport report = new CrisisManager(system).massCancel(from, to);
        assertEquals(expected, report.getCancelledCount());
        assertEquals(registrySize, system.getRegistry().size(), "cancelled records stay in the registry");
        for (RunwayBST runway : system.getRunways()) {
            assertEquals(0, runway.rangeSearch(from, to).size());
        }
        assertTrue(system.validateConsistency().isEmpty());
    }
}
