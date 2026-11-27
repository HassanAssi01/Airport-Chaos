package airportchaos.scheduling;

import airportchaos.hashing.FlightHashTable;
import airportchaos.model.Flight;
import airportchaos.model.FlightStatus;
import airportchaos.sorting.SortingAlgorithms;
import airportchaos.trees.BSTNode;
import airportchaos.trees.RunwayBST;
import airportchaos.util.AirportException;
import airportchaos.util.CsvLoader;
import airportchaos.util.TimeUtil;
import airportchaos.util.Trace;

import java.util.ArrayList;

/**
 * Keeps the registry (all flights, including cancelled ones) and one BST per runway
 * (active flights only) in sync. Every change to a flight goes through this class.
 */
public class AirportSystem {

    public static final int SLOT_STEP_MINUTES = 5;

    private FlightHashTable registry;
    private ArrayList<RunwayBST> runways;
    private String loadedFile;

    public AirportSystem() {
        registry = new FlightHashTable();
        runways = new ArrayList<>();
        loadedFile = null;
    }

    /** Clears everything and loads a CSV file (so each scenario starts from a fresh load). */
    public CsvLoader loadCsv(String path) throws AirportException {
        registry = new FlightHashTable();
        runways = new ArrayList<>();
        loadedFile = null;
        String resolvedPath = CsvLoader.resolvePath(path);   // "airport_flights.csv" also finds data/airport_flights.csv
        CsvLoader loader = new CsvLoader();
        loader.load(resolvedPath, this);
        loadedFile = resolvedPath;
        return loader;
    }

    // runways

    /** Returns the runway tree with this name, or null. Linear search: there are only a few runways. */
    public RunwayBST findRunway(String name) {
        for (int i = 0; i < runways.size(); i++) {
            if (runways.get(i).getRunwayName().equals(name)) {
                return runways.get(i);
            }
        }
        return null;
    }

    /** Returns the runway tree, creating it if it is new (the list is kept in order R1, R2, ..., R10). */
    public RunwayBST getOrCreateRunway(String name) throws AirportException {
        CsvLoader.validateRunway(name);
        RunwayBST runway = findRunway(name);
        if (runway != null) {
            return runway;
        }
        runway = new RunwayBST(name);
        int position = 0;
        while (position < runways.size() && runways.get(position).getRunwayNumber() < runway.getRunwayNumber()) {
            position++;
        }
        runways.add(position, runway);
        return runway;
    }

    private RunwayBST requireRunway(String name) throws AirportException {
        CsvLoader.validateRunway(name);
        RunwayBST runway = findRunway(name);
        if (runway == null) {
            throw new AirportException("Unknown runway '" + name + "' (no flights loaded on it)");
        }
        return runway;
    }

    public ArrayList<RunwayBST> getRunways() {
        return runways;
    }

    // queries

    public Flight findFlight(String flightId) {
        return registry.get(flightId);
    }

    public Flight requireFlight(String flightId) throws AirportException {
        Flight flight = registry.get(flightId);
        if (flight == null) {
            throw new AirportException("Flight '" + flightId + "' not found in the registry");
        }
        return flight;
    }

    public FlightHashTable getRegistry() {
        return registry;
    }

    /** All registry flights in exact flight-ID order (gives deterministic output). */
    public ArrayList<Flight> getAllFlightsSortedById() {
        return SortingAlgorithms.radixSortByNumericKey(registry.getAllFlights());
    }

    /** Active flights of one runway in (start, id) order. */
    public ArrayList<Flight> listRunway(String runwayName) throws AirportException {
        return requireRunway(runwayName).inorder();
    }

    /** Flights on the runway that overlap [start, end). A runway with no flights has no conflicts. */
    public ArrayList<Flight> findConflicts(String runwayName, int startTime, int endTime) throws AirportException {
        CsvLoader.validateRunway(runwayName);
        RunwayBST runway = findRunway(runwayName);
        if (runway == null) {
            return new ArrayList<>();
        }
        return runway.findConflicts(startTime, endTime);
    }

    /** O(h) yes/no conflict check using predecessor/successor. */
    public boolean hasConflict(String runwayName, int startTime, int endTime) throws AirportException {
        CsvLoader.validateRunway(runwayName);
        RunwayBST runway = findRunway(runwayName);
        if (runway == null) {
            return false;
        }
        return runway.hasConflict(startTime, endTime);
    }

    /** First start >= fromTime (5-minute steps) where [start, start + duration) is free, or -1 after latestStart. */
    public int findEarliestFreeSlot(String runwayName, int fromTime, int duration, int latestStart) throws AirportException {
        int candidate = fromTime;
        while (candidate <= latestStart) {
            if (!hasConflict(runwayName, candidate, candidate + duration)) {
                return candidate;
            }
            candidate += SLOT_STEP_MINUTES;
        }
        return -1;
    }

    // changes (always keep both structures in sync)

    /** Adds a flight. Rejects duplicate IDs and runway conflicts. Cancelled flights go into the registry only. */
    public void addFlight(Flight flight) throws AirportException {
        if (registry.contains(flight.getFlightId())) {
            throw new AirportException("Duplicate flight ID '" + flight.getFlightId() + "'");
        }
        if (flight.isActive()) {
            RunwayBST runway = getOrCreateRunway(flight.getRunway());
            ArrayList<Flight> conflicts = runway.findConflicts(flight.getStartTime(), flight.getEndTime());
            if (!conflicts.isEmpty()) {
                throw new AirportException("Runway conflict for " + flight.getFlightId() + " on " + flight.getRunway()
                        + " [" + TimeUtil.format(flight.getStartTime()) + ", " + TimeUtil.formatClock(flight.getEndTime())
                        + ") with " + idList(conflicts));
            }
            runway.insert(flight);
        }
        registry.insert(flight);
    }

    /** Cancels an active flight: removed from its BST, kept in the registry as CANCELLED. */
    public void cancelFlight(String flightId) throws AirportException {
        Flight flight = requireFlight(flightId);
        if (!flight.isActive()) {
            throw new AirportException("Flight '" + flightId + "' is already CANCELLED");
        }
        removeFromTree(flight);
        flight.setStatus(FlightStatus.CANCELLED);
    }

    /** Removes the flight from its runway BST (the registry is not touched). */
    public void removeFromTree(Flight flight) throws AirportException {
        RunwayBST runway = requireRunway(flight.getRunway());
        boolean removed = runway.delete(flight.getStartTime(), flight.getFlightId());
        if (!removed) {
            throw new AirportException("Internal error: " + flight.getFlightId() + " missing from BST " + flight.getRunway());
        }
    }

    /** Puts a flight that is not in any tree at a new start time (same duration). The slot must be free. */
    public void placeFlight(Flight flight, int newStart) throws AirportException {
        int duration = flight.getDuration();
        flight.setTimes(newStart, newStart + duration);
        RunwayBST runway = getOrCreateRunway(flight.getRunway());
        if (!runway.insert(flight)) {
            throw new AirportException("Internal error: key already present for " + flight.getFlightId());
        }
    }

    /** Moves an active flight (same duration, optionally another runway). Nothing changes if the new slot conflicts. */
    public void rescheduleFlight(String flightId, int newStart, String newRunwayName) throws AirportException {
        Flight flight = requireFlight(flightId);
        if (!flight.isActive()) {
            throw new AirportException("Flight '" + flightId + "' is CANCELLED and cannot be rescheduled");
        }
        String targetRunway = newRunwayName;
        if (targetRunway == null) {
            targetRunway = flight.getRunway();
        }
        CsvLoader.validateRunway(targetRunway);
        int duration = flight.getDuration();
        int oldStart = flight.getStartTime();

        removeFromTree(flight);   // take it out first so it does not conflict with itself
        ArrayList<Flight> conflicts = findConflicts(targetRunway, newStart, newStart + duration);
        if (!conflicts.isEmpty()) {
            placeFlight(flight, oldStart);   // put it back exactly where it was
            throw new AirportException("Cannot reschedule " + flightId + ": conflicts with " + idList(conflicts));
        }
        flight.setRunway(targetRunway);
        placeFlight(flight, newStart);
        // a flight that now leaves later than originally planned counts as DELAYED
        if (newStart > flight.getOriginalStart()) {
            flight.setStatus(FlightStatus.DELAYED);
        } else {
            flight.setStatus(FlightStatus.SCHEDULED);
        }
    }

    /** Removes a flight record completely (registry tombstone + BST delete). */
    public Flight deleteFlight(String flightId) throws AirportException {
        Flight flight = requireFlight(flightId);
        if (flight.isActive()) {
            removeFromTree(flight);
        }
        registry.remove(flightId);
        return flight;
    }

    // consistency

    /**
     * Checks that the registry and the BSTs agree. Returns the list of problems (empty = consistent).
     *   1. every active flight is in its own runway BST, and no cancelled flight is;
     *   2. the BSTs together hold exactly as many nodes as there are active flights
     *      (together with 1, this means no BST holds an extra, duplicate or foreign flight);
     *   3. every BST is in key order with no overlapping intervals.
     */
    public ArrayList<String> validateConsistency() {
        boolean traceWasOn = Trace.enabled;
        Trace.enabled = false;   // this check performs many searches; keep the trace readable
        ArrayList<String> problems = new ArrayList<>();

        // 1. registry -> BSTs
        int activeCount = 0;
        ArrayList<Flight> allFlights = registry.getAllFlights();
        for (int i = 0; i < allFlights.size(); i++) {
            Flight flight = allFlights.get(i);
            RunwayBST runway = findRunway(flight.getRunway());
            BSTNode node = null;
            if (runway != null) {
                node = runway.search(flight.getStartTime(), flight.getFlightId());
            }
            if (flight.isActive()) {
                activeCount++;
                if (node == null) {
                    problems.add("active flight " + flight.getFlightId() + " missing from BST " + flight.getRunway());
                } else if (node.getFlight() != flight || node.getEndTime() != flight.getEndTime()) {
                    problems.add("BST node for " + flight.getFlightId() + " is out of date");
                }
            } else if (node != null) {
                problems.add("cancelled flight " + flight.getFlightId() + " still in BST " + flight.getRunway());
            }
        }

        // 2. node count and 3. order / no overlap
        int treeCount = 0;
        for (int r = 0; r < runways.size(); r++) {
            RunwayBST runway = runways.get(r);
            treeCount += runway.size();
            String invariantError = runway.checkInvariants();
            if (invariantError != null) {
                problems.add("runway " + runway.getRunwayName() + ": " + invariantError);
            }
        }
        if (treeCount != activeCount) {
            problems.add("BST node count " + treeCount + " != active flights " + activeCount);
        }

        Trace.enabled = traceWasOn;
        return problems;
    }

    // statistics

    public int countByStatus(FlightStatus status) {
        int count = 0;
        ArrayList<Flight> allFlights = registry.getAllFlights();
        for (int i = 0; i < allFlights.size(); i++) {
            if (allFlights.get(i).getStatus() == status) {
                count++;
            }
        }
        return count;
    }

    public int totalDelayMinutes() {
        int total = 0;
        ArrayList<Flight> allFlights = registry.getAllFlights();
        for (int i = 0; i < allFlights.size(); i++) {
            total += allFlights.get(i).getDelayMinutes();
        }
        return total;
    }

    public String getStatistics() {
        String fileName = loadedFile;
        if (fileName == null) {
            fileName = "(none)";
        }
        String text = "===== STATS =====\n";
        text += "Loaded file: " + fileName + "\n";
        text += String.format("Flights in registry: %d  (SCHEDULED %d, DELAYED %d, CANCELLED %d)%n",
                registry.size(), countByStatus(FlightStatus.SCHEDULED), countByStatus(FlightStatus.DELAYED),
                countByStatus(FlightStatus.CANCELLED));
        text += "Total delay minutes: " + totalDelayMinutes() + "\n";
        text += "Runways (active flights in BST):\n";
        for (int r = 0; r < runways.size(); r++) {
            RunwayBST runway = runways.get(r);
            ArrayList<Flight> ordered = runway.inorder();
            String first = "-";
            String last = "-";
            if (!ordered.isEmpty()) {
                first = TimeUtil.format(ordered.get(0).getStartTime());
                last = TimeUtil.format(ordered.get(ordered.size() - 1).getStartTime());
            }
            text += String.format("  %-4s active=%4d  height=%4d  first=%s  last=%s%n",
                    runway.getRunwayName(), runway.size(), runway.height(), first, last);
        }
        text += registry.getStatistics() + "\n";
        ArrayList<String> problems = validateConsistency();
        if (problems.isEmpty()) {
            text += "Registry/BST consistency: OK";
        } else {
            text += "Registry/BST consistency: " + problems.size() + " problem(s)";
            for (int i = 0; i < problems.size(); i++) {
                text += "\n  " + problems.get(i);
            }
        }
        return text;
    }

    /** "A1, B2, C3" - the IDs of a list of flights, separated by commas. */
    public static String idList(ArrayList<Flight> flights) {
        String text = "";
        for (int i = 0; i < flights.size(); i++) {
            if (i > 0) {
                text += ", ";
            }
            text += flights.get(i).getFlightId();
        }
        return text;
    }
}
