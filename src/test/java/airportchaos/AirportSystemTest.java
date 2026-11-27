package airportchaos;

import airportchaos.model.Flight;
import airportchaos.model.FlightStatus;
import airportchaos.scheduling.AirportSystem;
import airportchaos.util.AirportException;
import org.junit.jupiter.api.Test;

import static airportchaos.TestData.at;
import static airportchaos.TestData.flight;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

class AirportSystemTest {

    @Test
    void differentRunwaysNeverConflict() throws AirportException {
        AirportSystem system = new AirportSystem();
        system.addFlight(flight("A1", "R1", "09:00", "09:05", 1));
        system.addFlight(flight("A2", "R2", "09:00", "09:05", 1));   // same interval, other runway
        system.addFlight(flight("A3", "R3", "09:02", "09:07", 1));
        assertFalse(system.hasConflict("R4", at("09:00"), at("09:05")), "empty runway has no conflicts");
        assertTrue(system.hasConflict("R1", at("09:00"), at("09:05")));
        assertEquals(3, system.getRegistry().size());
        assertTrue(system.validateConsistency().isEmpty());
    }

    @Test
    void conflictingInsertIsRejectedAndReported() throws AirportException {
        AirportSystem system = new AirportSystem();
        system.addFlight(flight("A1", "R1", "09:00", "09:05", 1));
        system.addFlight(flight("A2", "R1", "09:10", "09:15", 1));
        try {
            system.addFlight(flight("NEW", "R1", "09:03", "09:12", 1));
            fail("a conflicting flight must be rejected");
        } catch (AirportException error) {
            assertTrue(error.getMessage().contains("A1") && error.getMessage().contains("A2"));
        }
        assertNull(system.findFlight("NEW"), "a rejected flight must not reach the registry");
        system.addFlight(flight("FIT", "R1", "09:05", "09:10", 2));       // fits exactly in the gap
        try {
            system.addFlight(flight("A1", "R5", "13:00", "13:05", 1));
            fail("a duplicate ID must be rejected");
        } catch (AirportException expected) {
            // expected: duplicate flight ID
        }
        assertTrue(system.validateConsistency().isEmpty());
    }

    @Test
    void registryAndBstStayConsistentAfterUpdates() throws AirportException {
        AirportSystem system = new AirportSystem();
        system.loadCsv(TestData.SMALL_CSV);

        system.cancelFlight("T106");
        Flight cancelled = system.findFlight("T106");
        assertEquals(FlightStatus.CANCELLED, cancelled.getStatus());
        assertNull(system.getRunways().get(0).search(cancelled.getStartTime(), "T106"));
        try {
            system.cancelFlight("T106");
            fail("cancelling twice must be rejected");
        } catch (AirportException expected) {
            // expected: already cancelled
        }

        system.rescheduleFlight("T107", at("13:00"), null);
        Flight moved = system.findFlight("T107");
        assertEquals(at("13:00"), moved.getStartTime());
        assertEquals(at("13:05"), moved.getEndTime(), "duration preserved");
        assertEquals(FlightStatus.DELAYED, moved.getStatus());
        assertEquals(30, moved.getDelayMinutes());

        system.rescheduleFlight("T200", at("09:40"), "R3");                 // move to another runway
        assertEquals("R3", system.findFlight("T200").getRunway());

        // reschedule into a conflict: nothing may change
        try {
            system.rescheduleFlight("T107", at("11:02"), null);
            fail("a conflicting reschedule must be rejected");
        } catch (AirportException expected) {
            // expected: conflict with T105/T106
        }
        assertEquals(at("13:00"), system.findFlight("T107").getStartTime());

        system.addFlight(flight("NEW1", "R2", "15:00", "15:10", 3));
        system.deleteFlight("T100");
        assertNull(system.findFlight("T100"));
        assertEquals(1, system.getRegistry().getTombstoneCount());

        assertTrue(system.validateConsistency().isEmpty(), system.validateConsistency().toString());
        assertSame(moved, system.listRunway("R1").get(system.listRunway("R1").size() - 1));
    }
}
