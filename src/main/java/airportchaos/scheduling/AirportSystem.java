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

// I combine the hash registry (lookup by ID) with one BST per runway (lookup by time).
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

    public CsvLoader loadCsv(String path) throws AirportException {
        registry = new FlightHashTable();
        runways = new ArrayList<>();
        loadedFile = null;
        String resolvedPath = CsvLoader.resolvePath(path);
        CsvLoader loader = new CsvLoader();
        loader.load(resolvedPath, this);
        loadedFile = resolvedPath;
        return loader;
    }

    public RunwayBST findRunway(String name) {
        for (int i = 0; i < runways.size(); i++) {
            if (runways.get(i).getRunwayName().equals(name)) {
                return runways.get(i);
            }
        }
        return null;
    }

    public RunwayBST getOrCreateRunway(String name) throws AirportException {
        CsvLoader.validateRunway(name);
        RunwayBST runway = findRunway(name);
        if (runway != null) {
            return runway;
        }
        runway = new RunwayBST(name);
        // I keep runways ordered by number (R1, R2, ...) for consistent output.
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

    public ArrayList<Flight> getAllFlightsSortedById() {
        return SortingAlgorithms.radixSortByNumericKey(registry.getAllFlights());
    }

    public ArrayList<Flight> listRunway(String runwayName) throws AirportException {
        return requireRunway(runwayName).inorder();
    }

    public ArrayList<Flight> findConflicts(String runwayName, int startTime, int endTime) throws AirportException {
        CsvLoader.validateRunway(runwayName);
        RunwayBST runway = findRunway(runwayName);
        if (runway == null) {
            return new ArrayList<>();
        }
        return runway.findConflicts(startTime, endTime);
    }

    public boolean hasConflict(String runwayName, int startTime, int endTime) throws AirportException {
        CsvLoader.validateRunway(runwayName);
        RunwayBST runway = findRunway(runwayName);
        if (runway == null) {
            return false;
        }
        return runway.hasConflict(startTime, endTime);
    }

    // I scan forward in 5-minute steps and return the first conflict-free start, or -1.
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

    public void addFlight(Flight flight) throws AirportException {
        if (registry.contains(flight.getFlightId())) {
            throw new AirportException("Duplicate flight ID '" + flight.getFlightId() + "'");
        }
        // I only put active flights in a runway BST; cancelled ones live only in the registry.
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

    public void cancelFlight(String flightId) throws AirportException {
        Flight flight = requireFlight(flightId);
        if (!flight.isActive()) {
            throw new AirportException("Flight '" + flightId + "' is already CANCELLED");
        }
        removeFromTree(flight);
        flight.setStatus(FlightStatus.CANCELLED);
    }

    public void removeFromTree(Flight flight) throws AirportException {
        RunwayBST runway = requireRunway(flight.getRunway());
        boolean removed = runway.delete(flight.getStartTime(), flight.getFlightId());
        if (!removed) {
            throw new AirportException("Internal error: " + flight.getFlightId() + " missing from BST " + flight.getRunway());
        }
    }

    public void placeFlight(Flight flight, int newStart) throws AirportException {
        int duration = flight.getDuration();
        // I update the times before re-inserting, because start time is part of the BST key.
        flight.setTimes(newStart, newStart + duration);
        RunwayBST runway = getOrCreateRunway(flight.getRunway());
        if (!runway.insert(flight)) {
            throw new AirportException("Internal error: key already present for " + flight.getFlightId());
        }
    }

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

        // I take the flight out first so it does not conflict with itself.
        removeFromTree(flight);
        ArrayList<Flight> conflicts = findConflicts(targetRunway, newStart, newStart + duration);
        if (!conflicts.isEmpty()) {
            // I roll back to the old slot if the new one conflicts.
            placeFlight(flight, oldStart);
            throw new AirportException("Cannot reschedule " + flightId + ": conflicts with " + idList(conflicts));
        }
        flight.setRunway(targetRunway);
        placeFlight(flight, newStart);

        if (newStart > flight.getOriginalStart()) {
            flight.setStatus(FlightStatus.DELAYED);
        } else {
            flight.setStatus(FlightStatus.SCHEDULED);
        }
    }

    public Flight deleteFlight(String flightId) throws AirportException {
        Flight flight = requireFlight(flightId);
        if (flight.isActive()) {
            removeFromTree(flight);
        }
        registry.remove(flightId);
        return flight;
    }

    // I cross-check registry and BSTs: each active flight in exactly one tree, cancelled ones in none.
    public ArrayList<String> validateConsistency() {
        boolean traceWasOn = Trace.enabled;
        Trace.enabled = false;
        ArrayList<String> problems = new ArrayList<>();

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
