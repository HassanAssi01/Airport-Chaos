package airportchaos.scenarios;

import airportchaos.model.Flight;
import airportchaos.model.FlightStatus;
import airportchaos.scheduling.AirportSystem;
import airportchaos.sorting.SortingAlgorithms;
import airportchaos.trees.RunwayBST;
import airportchaos.util.AirportException;
import airportchaos.util.CsvLoader;
import airportchaos.util.TimeUtil;

import java.util.ArrayList;

// I implement the three crisis scenarios on top of AirportSystem.
public class CrisisManager {
    // I cancel a flight instead of delaying it more than 2 hours.
    public static final int MAX_DELAY_MINUTES = 120;
    public static final int STEP_MINUTES = 5;

    public static final int EMERGENCY_SEARCH_MINUTES = 24 * 60;

    private final AirportSystem system;

    public CrisisManager(AirportSystem system) {
        this.system = system;
    }

    public CrisisReport runwayClosure(String runwayName, int closeStart, int closeEnd) throws AirportException {
        if (closeStart >= closeEnd) {
            throw new AirportException("Closure start must be before closure end");
        }
        CrisisReport report = new CrisisReport("RUNWAY_CLOSURE " + runwayName + " ["
                + TimeUtil.format(closeStart) + ", " + TimeUtil.format(closeEnd) + ")");
        RunwayBST runway = system.findRunway(runwayName);
        if (runway == null) {
            report.addNote("Runway " + runwayName + " has no active flights; nothing to recover.");
            return report;
        }

        // I take every flight that overlaps the closure window.
        ArrayList<Flight> affected = runway.findConflicts(closeStart, closeEnd);
        report.addNote("Affected flights on " + runwayName + " (occupancy intersects the closure): " + affected.size());

        // I remove all affected flights first so they do not block each other's new slots.
        for (int i = 0; i < affected.size(); i++) {
            system.removeFromTree(affected.get(i));
        }
        // I re-place the most important flights first.
        ArrayList<Flight> ordered = SortingAlgorithms.sortForRecovery(affected);
        report.addNote("Recovery order (priority, original start, flight_id): " + AirportSystem.idList(ordered));
        for (int i = 0; i < ordered.size(); i++) {
            recoverFlight(ordered.get(i), closeEnd, report);
        }
        return report;
    }

    private void recoverFlight(Flight flight, int disruptionEnd, CrisisReport report) throws AirportException {
        int oldStart = flight.getStartTime();
        int oldEnd = flight.getEndTime();
        int duration = flight.getDuration();
        int latestAllowedStart = flight.getOriginalStart() + MAX_DELAY_MINUTES;

        // I search from the end of the disruption up to the 120-minute delay limit.
        int newStart = system.findEarliestFreeSlot(flight.getRunway(), disruptionEnd, duration, latestAllowedStart);
        if (newStart == -1) {
            flight.setStatus(FlightStatus.CANCELLED);
        } else {
            system.placeFlight(flight, newStart);
            if (newStart > flight.getOriginalStart()) {
                flight.setStatus(FlightStatus.DELAYED);
            } else {
                flight.setStatus(FlightStatus.SCHEDULED);
            }
        }
        report.addEntry(new ReportEntry(flight, oldStart, oldEnd));
    }

    public int planEmergencyInsert(Flight request, CrisisReport report) throws AirportException {
        if (system.findFlight(request.getFlightId()) != null) {
            throw new AirportException("Duplicate flight ID '" + request.getFlightId() + "'");
        }
        int requestedStart = request.getStartTime();
        int duration = request.getDuration();
        ArrayList<Flight> conflicts = system.findConflicts(request.getRunway(), requestedStart, requestedStart + duration);
        if (conflicts.isEmpty()) {
            report.addNote("Requested interval [" + TimeUtil.format(requestedStart) + ", "
                    + TimeUtil.formatClock(requestedStart + duration) + ") on " + request.getRunway() + " is FREE (no conflict).");
            return requestedStart;
        }
        for (int i = 0; i < conflicts.size(); i++) {
            report.addConflict(conflicts.get(i).getFlightId());
        }
        report.addNote("Requested interval [" + TimeUtil.format(requestedStart) + ", "
                + TimeUtil.formatClock(requestedStart + duration) + ") on " + request.getRunway()
                + " CONFLICTS with: " + AirportSystem.idList(conflicts));
        // I never move existing flights; I only offer the next free slot.
        int offered = system.findEarliestFreeSlot(request.getRunway(), requestedStart + STEP_MINUTES, duration,
                requestedStart + EMERGENCY_SEARCH_MINUTES);
        if (offered == -1) {
            report.addNote("No conflict-free slot found within 24 hours.");
        } else {
            report.addNote("Earliest feasible later slot: [" + TimeUtil.format(offered) + ", "
                    + TimeUtil.formatClock(offered + duration) + ") (" + (offered - requestedStart)
                    + " min after the request). Existing flights are NOT moved.");
        }
        return offered;
    }

    public Flight insertEmergency(Flight request, int chosenStart, CrisisReport report) throws AirportException {
        int duration = request.getDuration();
        // I re-check the slot right before inserting.
        if (system.hasConflict(request.getRunway(), chosenStart, chosenStart + duration)) {
            throw new AirportException("Chosen slot " + TimeUtil.format(chosenStart) + " is not conflict-free; not inserted");
        }
        Flight inserted = new Flight(request.getFlightId(), request.getAirline(), request.getOrigin(),
                request.getDestination(), request.getRunway(), chosenStart, chosenStart + duration,
                request.getPriority(), FlightStatus.SCHEDULED);
        system.addFlight(inserted);
        report.addEntry(new ReportEntry(inserted, request.getStartTime(), request.getEndTime()));
        report.addNote("Inserted " + inserted.getFlightId() + " at [" + TimeUtil.format(chosenStart) + ", "
                + TimeUtil.formatClock(chosenStart + duration) + ") on " + inserted.getRunway()
                + " (OLD column = requested interval).");
        return inserted;
    }

    public static Flight officialEmergencyFlight() throws AirportException {
        return CsvLoader.createFlight("EM90001", "EM", "JFK", "BOS", "R1",
                "2026-11-27 09:00", "2026-11-27 09:05", "1", "SCHEDULED");
    }

    public CrisisReport massCancel(int fromTime, int toTime) throws AirportException {
        if (fromTime >= toTime) {
            throw new AirportException("MASS_CANCEL start must be before end");
        }
        CrisisReport report = new CrisisReport("MASS_CANCEL [" + TimeUtil.format(fromTime) + ", "
                + TimeUtil.format(toTime) + ") on all runways");
        ArrayList<RunwayBST> runways = system.getRunways();
        for (int r = 0; r < runways.size(); r++) {
            RunwayBST runway = runways.get(r);
            // I use a BST range search to select exactly the flights that start inside the window.
            ArrayList<Flight> selected = runway.rangeSearch(fromTime, toTime);
            report.addNote("Runway " + runway.getRunwayName() + ": " + selected.size() + " flight(s) start in the window");
            for (int i = 0; i < selected.size(); i++) {
                Flight flight = selected.get(i);
                int oldStart = flight.getStartTime();
                int oldEnd = flight.getEndTime();
                system.cancelFlight(flight.getFlightId());
                report.addEntry(new ReportEntry(flight, oldStart, oldEnd));
            }
        }
        return report;
    }
}
