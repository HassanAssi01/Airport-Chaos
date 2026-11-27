package airportchaos.cli;

import airportchaos.analysis.Benchmark;
import airportchaos.analysis.DisruptionAnalyzer;
import airportchaos.hashing.PerfectHashTable;
import airportchaos.matrix.MatrixOperations;
import airportchaos.matrix.RouteMatrix;
import airportchaos.model.Flight;
import airportchaos.scenarios.CrisisManager;
import airportchaos.scenarios.CrisisReport;
import airportchaos.scheduling.AirportSystem;
import airportchaos.sorting.SortingAlgorithms;
import airportchaos.trees.BSTNode;
import airportchaos.trees.RunwayBST;
import airportchaos.util.AirportException;
import airportchaos.util.CsvLoader;
import airportchaos.util.TimeUtil;
import airportchaos.util.Trace;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.Scanner;

/**
 * Reads a command line, splits it into tokens and runs the command.
 * Used by the menu, batch mode and the tests. Errors are printed as "ERROR: ...".
 */
public class CommandProcessor {

    private static final int DEFAULT_LIST_LIMIT = 20;

    private final AirportSystem system;
    private final CrisisManager crisisManager;
    private final PrintStream out;
    /** Where to read the user's yes/no answer for EMERGENCY_INSERT. null = batch mode (no user to ask). */
    private Scanner userInput = null;

    public CommandProcessor(PrintStream out) {
        this.out = out;
        this.system = new AirportSystem();
        this.crisisManager = new CrisisManager(system);
    }

    /** Called by the interactive menu so EMERGENCY_INSERT can ask the user to accept or decline an offered slot. */
    public void setUserInput(Scanner userInput) {
        this.userInput = userInput;
    }

    // tokenizing

    /** Splits a line into tokens. "quoted text" is one token; an unquoted date + time is joined into one. */
    public static ArrayList<String> tokenize(String line) throws AirportException {
        ArrayList<String> raw = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;
        boolean hasToken = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '"') {
                inQuotes = !inQuotes;
                hasToken = true;
            } else if (Character.isWhitespace(c) && !inQuotes) {
                if (hasToken) {
                    raw.add(current.toString());
                    current.setLength(0);
                    hasToken = false;
                }
            } else {
                current.append(c);
                hasToken = true;
            }
        }
        if (inQuotes) {
            throw new AirportException("Unclosed quote in command");
        }
        if (hasToken) {
            raw.add(current.toString());
        }
        ArrayList<String> tokens = new ArrayList<>();
        for (int i = 0; i < raw.size(); i++) {
            String token = raw.get(i);
            if (TimeUtil.looksLikeDate(token) && i + 1 < raw.size() && TimeUtil.looksLikeClock(raw.get(i + 1))) {
                tokens.add(token + " " + raw.get(i + 1));
                i++;
            } else {
                tokens.add(token);
            }
        }
        return tokens;
    }

    // batch mode

    /** Runs every line of a command file. Blank lines and lines starting with '#' are skipped. */
    public void runBatchFile(String path) throws AirportException {
        ArrayList<String> lines = new ArrayList<>();
        try {
            BufferedReader reader = new BufferedReader(new FileReader(path));
            String line = reader.readLine();
            while (line != null) {
                lines.add(line);
                line = reader.readLine();
            }
            reader.close();
        } catch (IOException e) {
            throw new AirportException("Cannot read command file '" + path + "': " + e.getMessage());
        }
        for (int i = 0; i < lines.size(); i++) {
            String trimmed = lines.get(i).trim();
            if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                continue;
            }
            out.println();
            out.println("> " + trimmed);
            boolean keepGoing = execute(trimmed);
            if (!keepGoing) {
                break;   // the file contained EXIT
            }
        }
    }

    // dispatcher

    /** Executes one command line. Returns false when the user asked to exit. */
    public boolean execute(String line) {
        try {
            ArrayList<String> tokens = tokenize(line);
            if (tokens.isEmpty()) {
                return true;
            }
            String command = tokens.get(0).toUpperCase();
            if (command.equals("LOAD")) {
                load(tokens);
            } else if (command.equals("STATS")) {
                out.println(system.getStatistics());
            } else if (command.equals("LIST_RUNWAY")) {
                listRunway(tokens);
            } else if (command.equals("FIND")) {
                find(tokens);
            } else if (command.equals("ADD")) {
                add(tokens);
            } else if (command.equals("CANCEL")) {
                cancel(tokens);
            } else if (command.equals("DELETE")) {
                delete(tokens);
            } else if (command.equals("RESCHEDULE")) {
                reschedule(tokens);
            } else if (command.equals("CHECK_CONFLICT")) {
                checkConflict(tokens);
            } else if (command.equals("RUNWAY_CLOSURE")) {
                runwayClosure(tokens);
            } else if (command.equals("EMERGENCY_INSERT")) {
                emergencyInsert(tokens);
            } else if (command.equals("MASS_CANCEL")) {
                massCancel(tokens);
            } else if (command.equals("SORT_PRIORITY")) {
                sortPriority(tokens);
            } else if (command.equals("SORT_ID")) {
                sortId(tokens);
            } else if (command.equals("ANALYZE")) {
                analyze();
            } else if (command.equals("MATRIX")) {
                matrix();
            } else if (command.equals("PERFECT_HASH")) {
                perfectHash(tokens);
            } else if (command.equals("BENCHMARK")) {
                benchmark(tokens);
            } else if (command.equals("TRACE")) {
                trace(tokens);
            } else if (command.equals("HELP")) {
                out.println(helpText());
            } else if (command.equals("EXIT")) {
                return false;
            } else {
                throw new AirportException("Unknown command '" + tokens.get(0) + "'. Type HELP for the list of commands.");
            }
        } catch (AirportException e) {
            out.println("ERROR: " + e.getMessage());
        } catch (RuntimeException e) {
            // safety net: a programming mistake must not crash the whole session
            out.println("ERROR: unexpected problem: " + e);
        }
        return true;
    }

    // argument helpers

    private static void expectArgs(ArrayList<String> tokens, int min, int max, String usage) throws AirportException {
        int args = tokens.size() - 1;
        if (args < min || args > max) {
            throw new AirportException("Wrong number of arguments. Usage: " + usage);
        }
    }

    private static int parseInt(String text, String what) throws AirportException {
        try {
            return Integer.parseInt(text.trim());
        } catch (NumberFormatException e) {
            throw new AirportException(what + " must be an integer (got '" + text + "')");
        }
    }

    private void requireLoaded() throws AirportException {
        if (system.getRegistry().size() == 0) {
            throw new AirportException("No flights loaded - run LOAD <file> first");
        }
    }

    private String interval(int start, int end) {
        return "[" + TimeUtil.format(start) + ", " + TimeUtil.formatClock(end) + ")";
    }

    // commands

    private void load(ArrayList<String> tokens) throws AirportException {
        expectArgs(tokens, 1, 1, "LOAD <csv_file>");
        CsvLoader loader = system.loadCsv(tokens.get(1));
        out.println("LOAD " + tokens.get(1) + " (all previous state was reset)");
        out.println(loader.getSummary());
        out.println("Runways: " + system.getRunways().size() + ", registry size: " + system.getRegistry().size()
                + ", hash table size m = " + system.getRegistry().getTableSize());
    }

    private void listRunway(ArrayList<String> tokens) throws AirportException {
        expectArgs(tokens, 1, 1, "LIST_RUNWAY <runway>");
        ArrayList<Flight> flights = system.listRunway(tokens.get(1));
        out.println("Runway " + tokens.get(1) + " - " + flights.size() + " active flight(s), in-order (start_time, flight_id):");
        for (Flight flight : flights) {
            out.println("  " + flight);
        }
    }

    private void find(ArrayList<String> tokens) throws AirportException {
        expectArgs(tokens, 1, 1, "FIND <flight_id>");
        String flightId = tokens.get(1);
        Flight flight = system.findFlight(flightId);
        int probes = system.getRegistry().getLastProbeCount();
        if (flight == null) {
            throw new AirportException("Flight '" + flightId + "' not found (" + probes + " probe(s))");
        }
        out.println("FOUND in " + probes + " probe(s): " + flight);
        out.println("  original slot " + interval(flight.getOriginalStart(), flight.getOriginalEnd())
                + ", duration " + flight.getDuration() + " min, delay " + flight.getDelayMinutes() + " min");
        if (flight.isActive()) {
            RunwayBST runway = system.findRunway(flight.getRunway());
            BSTNode node = runway.search(flight.getStartTime(), flight.getFlightId());
            if (node != null) {
                out.println("  BST " + flight.getRunway() + ": present");
            } else {
                out.println("  BST " + flight.getRunway() + ": MISSING");
            }
        } else {
            out.println("  CANCELLED: kept in registry, not in any runway BST");
        }
    }

    private void add(ArrayList<String> tokens) throws AirportException {
        String usage = "ADD <flight_id> <airline> <origin> <destination> <runway> \"<start>\" \"<end>\" <priority>";
        expectArgs(tokens, 8, 8, usage);
        Flight flight = CsvLoader.createFlight(tokens.get(1), tokens.get(2), tokens.get(3), tokens.get(4),
                tokens.get(5), tokens.get(6), tokens.get(7), tokens.get(8), "SCHEDULED");
        system.addFlight(flight);
        out.println("ADDED " + flight);
    }

    private void cancel(ArrayList<String> tokens) throws AirportException {
        expectArgs(tokens, 1, 1, "CANCEL <flight_id>");
        system.cancelFlight(tokens.get(1));
        out.println("CANCELLED " + system.findFlight(tokens.get(1)) + " (removed from BST, kept in registry)");
    }

    private void delete(ArrayList<String> tokens) throws AirportException {
        expectArgs(tokens, 1, 1, "DELETE <flight_id>");
        Flight removed = system.deleteFlight(tokens.get(1));
        out.println("DELETED record " + removed.getFlightId() + " (registry slot is now a tombstone; tombstones = "
                + system.getRegistry().getTombstoneCount() + ")");
    }

    private void reschedule(ArrayList<String> tokens) throws AirportException {
        expectArgs(tokens, 2, 3, "RESCHEDULE <flight_id> \"<new_start>\" [<runway>]");
        Flight flight = system.requireFlight(tokens.get(1));
        int oldStart = flight.getStartTime();
        int oldEnd = flight.getEndTime();
        String oldRunway = flight.getRunway();
        int newStart = TimeUtil.parse(tokens.get(2));
        String newRunway = null;   // null = keep the same runway
        if (tokens.size() == 4) {
            newRunway = tokens.get(3);
        }
        system.rescheduleFlight(flight.getFlightId(), newStart, newRunway);
        out.println("RESCHEDULED " + flight.getFlightId() + ": " + oldRunway + " " + interval(oldStart, oldEnd)
                + " -> " + flight.getRunway() + " " + interval(flight.getStartTime(), flight.getEndTime())
                + ", status " + flight.getStatus() + ", delay " + flight.getDelayMinutes() + " min");
    }

    private void checkConflict(ArrayList<String> tokens) throws AirportException {
        expectArgs(tokens, 3, 3, "CHECK_CONFLICT <runway> \"<start>\" \"<end>\"");
        String runway = tokens.get(1);
        int start = TimeUtil.parse(tokens.get(2));
        int end = TimeUtil.parse(tokens.get(3));
        if (start >= end) {
            throw new AirportException("start must be before end");
        }
        boolean conflict = system.hasConflict(runway, start, end);   // O(h): predecessor + successor only
        if (!conflict) {
            out.println("CHECK_CONFLICT " + runway + " " + interval(start, end) + ": NO conflict (slot is free)");
            return;
        }
        ArrayList<Flight> conflicts = system.findConflicts(runway, start, end);
        out.println("CHECK_CONFLICT " + runway + " " + interval(start, end) + ": CONFLICT with " + AirportSystem.idList(conflicts));
    }

    private void runwayClosure(ArrayList<String> tokens) throws AirportException {
        expectArgs(tokens, 3, 3, "RUNWAY_CLOSURE <runway> \"<start>\" \"<end>\"");
        CsvLoader.validateRunway(tokens.get(1));
        int start = TimeUtil.parse(tokens.get(2));
        int end = TimeUtil.parse(tokens.get(3));
        CrisisReport report = crisisManager.runwayClosure(tokens.get(1), start, end);
        out.println(report.format());
    }

    private void emergencyInsert(ArrayList<String> tokens) throws AirportException {
        Flight request;
        if (tokens.size() == 1) {
            request = CrisisManager.officialEmergencyFlight();
        } else {
            expectArgs(tokens, 8, 8, "EMERGENCY_INSERT [<flight_id> <airline> <origin> <destination> <runway> \"<start>\" \"<end>\" <priority>]");
            request = CsvLoader.createFlight(tokens.get(1), tokens.get(2), tokens.get(3), tokens.get(4),
                    tokens.get(5), tokens.get(6), tokens.get(7), tokens.get(8), "SCHEDULED");
        }
        CrisisReport report = new CrisisReport("EMERGENCY_INSERT " + request.getFlightId() + " on " + request.getRunway());
        int offered = crisisManager.planEmergencyInsert(request, report);
        if (offered == -1) {
            report.addNote("Flight NOT inserted.");
        } else if (offered == request.getStartTime()) {
            crisisManager.insertEmergency(request, offered, report);
        } else if (userAcceptsSlot(request, offered, report)) {
            // the requested slot is taken: insert at the offered free slot (existing flights are not moved)
            crisisManager.insertEmergency(request, offered, report);
        } else {
            report.addNote("Flight NOT inserted.");
        }
        out.println(report.format());
    }

    /**
     * The requested slot is taken, so the earliest conflict-free slot is offered.
     * Interactive menu: the user answers y or n. Batch mode: nobody can answer, so the slot is accepted automatically.
     */
    private boolean userAcceptsSlot(Flight request, int offered, CrisisReport report) {
        if (userInput == null) {
            report.addNote("Batch mode: the offered slot is accepted automatically (no user to ask).");
            return true;
        }
        String slot = "[" + TimeUtil.format(offered) + ", " + TimeUtil.formatClock(offered + request.getDuration()) + ")";
        out.println("Requested slot on " + request.getRunway() + " conflicts with: " + String.join(", ", report.getConflictIds()));
        out.println("Earliest conflict-free slot: " + slot);
        while (true) {
            out.print("Insert " + request.getFlightId() + " at " + slot + "? (y/n): ");
            if (!userInput.hasNextLine()) {
                report.addNote("No answer given: the offered slot is declined.");
                return false;
            }
            String answer = userInput.nextLine().trim().toLowerCase();
            if (answer.equals("y") || answer.equals("yes")) {
                report.addNote("The user ACCEPTED the offered slot.");
                return true;
            }
            if (answer.equals("n") || answer.equals("no")) {
                report.addNote("The user DECLINED the offered slot.");
                return false;
            }
            out.println("Please answer y or n.");
        }
    }

    private void massCancel(ArrayList<String> tokens) throws AirportException {
        expectArgs(tokens, 2, 2, "MASS_CANCEL \"<start>\" \"<end>\"");
        int start = TimeUtil.parse(tokens.get(1));
        int end = TimeUtil.parse(tokens.get(2));
        out.println(crisisManager.massCancel(start, end).format());
    }

    private void sortPriority(ArrayList<String> tokens) throws AirportException {
        expectArgs(tokens, 0, 1, "SORT_PRIORITY [limit]");
        requireLoaded();
        int limit = DEFAULT_LIST_LIMIT;
        if (tokens.size() == 2) {
            limit = parseInt(tokens.get(1), "limit");
        }
        // input: flights in exact ID order, so stability is visible (IDs stay ascending inside each priority)
        ArrayList<Flight> input = system.getAllFlightsSortedById();
        ArrayList<Flight> sorted = SortingAlgorithms.countingSortByPriority(input);
        int[] perPriority = new int[4];
        for (Flight flight : sorted) {
            perPriority[flight.getPriority()]++;
        }
        out.println("SORT_PRIORITY (stable counting sort, k = 3) on " + sorted.size() + " flights; input order = flight_id order");
        out.println("  P1: " + perPriority[1] + ", P2: " + perPriority[2] + ", P3: " + perPriority[3]);
        printFlights(sorted, limit);
        if (SortingAlgorithms.isStableByPriority(input, sorted)) {
            out.println("  stability check (equal priorities keep input order): STABLE");
        } else {
            out.println("  stability check (equal priorities keep input order): NOT STABLE");
        }
    }

    private void sortId(ArrayList<String> tokens) throws AirportException {
        expectArgs(tokens, 0, 1, "SORT_ID [limit]");
        requireLoaded();
        int limit = DEFAULT_LIST_LIMIT;
        if (tokens.size() == 2) {
            limit = parseInt(tokens.get(1), "limit");
        }
        ArrayList<Flight> input = system.getRegistry().getAllFlights();   // hash-slot order = unsorted
        ArrayList<Flight> sorted = SortingAlgorithms.radixSortByNumericKey(input);
        out.println("SORT_ID: LSD radix sort (one base-63 digit per pass) on numericKey(id) = first "
                + SortingAlgorithms.NUMERIC_KEY_LENGTH + " chars in base " + SortingAlgorithms.NUMERIC_KEY_BASE
                + " (numeric-key order; equal keys fixed by full-string comparison, so the result is the exact ID order)");
        int shown = Math.min(limit, sorted.size());
        for (int i = 0; i < shown; i++) {
            Flight flight = sorted.get(i);
            out.println("  " + flight + "  key=" + SortingAlgorithms.numericKey(flight.getFlightId()));
        }
        if (sorted.size() > shown) {
            out.println("  ... (" + (sorted.size() - shown) + " more)");
        }
        ArrayList<Flight> baseline = SortingAlgorithms.mergeSortById(input);
        if (sameOrder(sorted, baseline)) {
            out.println("  matches merge-sort (comparison) baseline: YES");
        } else {
            out.println("  matches merge-sort (comparison) baseline: NO");
        }
    }

    /** True if both lists hold the same flight objects in the same order. */
    private static boolean sameOrder(ArrayList<Flight> first, ArrayList<Flight> second) {
        if (first.size() != second.size()) {
            return false;
        }
        for (int i = 0; i < first.size(); i++) {
            if (first.get(i) != second.get(i)) {
                return false;
            }
        }
        return true;
    }

    private void printFlights(ArrayList<Flight> flights, int limit) {
        int shown = Math.min(limit, flights.size());
        for (int i = 0; i < shown; i++) {
            out.println("  " + flights.get(i));
        }
        if (flights.size() > shown) {
            out.println("  ... (" + (flights.size() - shown) + " more)");
        }
    }

    private void analyze() throws AirportException {
        requireLoaded();
        out.println(new DisruptionAnalyzer(system).analyze());
    }

    /** MATRIX: the route-count matrix A and A x A, then the odd/even random-matrix correctness check. */
    private void matrix() throws AirportException {
        requireLoaded();
        out.println(new RouteMatrix(system).report());
        out.println(MatrixOperations.randomCorrectnessReport());
    }

    private void perfectHash(ArrayList<String> tokens) throws AirportException {
        PerfectHashTable table = new PerfectHashTable();
        out.println(table.getReport());
        // the IDs to look up: the ones typed after the command, or a default mix of present/absent IDs
        int[] queries = {101, 173, 283, 100, 102, 200, 284, 1000};
        if (tokens.size() > 1) {
            queries = new int[tokens.size() - 1];
            for (int i = 1; i < tokens.size(); i++) {
                queries[i - 1] = parseInt(tokens.get(i), "rule ID");
            }
        }
        out.println("Lookups:");
        for (int key : queries) {
            out.println("  " + table.explainLookup(key));
        }
        int present = 0;
        for (int key : PerfectHashTable.RULE_IDS) {
            if (table.contains(key)) {
                present++;
            }
        }
        if (present == PerfectHashTable.RULE_IDS.length) {
            out.println("All " + PerfectHashTable.RULE_IDS.length + " rule IDs found: YES");
        } else {
            out.println("All " + PerfectHashTable.RULE_IDS.length + " rule IDs found: NO");
        }
    }

    private void benchmark(ArrayList<String> tokens) throws AirportException {
        expectArgs(tokens, 0, 1, "BENCHMARK [QUICK|FULL]");
        boolean full = tokens.size() == 2 && tokens.get(1).equalsIgnoreCase("FULL");
        if (tokens.size() == 2 && !full && !tokens.get(1).equalsIgnoreCase("QUICK")) {
            throw new AirportException("BENCHMARK mode must be QUICK or FULL");
        }
        out.println("Running benchmarks (this can take a while)...");
        out.println(new Benchmark(full).run());
    }

    private void trace(ArrayList<String> tokens) throws AirportException {
        expectArgs(tokens, 1, 1, "TRACE ON|OFF");
        String mode = tokens.get(1).toUpperCase();
        if (!mode.equals("ON") && !mode.equals("OFF")) {
            throw new AirportException("Usage: TRACE ON|OFF");
        }
        Trace.enabled = mode.equals("ON");
        out.println("TRACE is now " + mode + " (hash probes, BST paths/neighbors, sorting passes)");
    }

    public static String helpText() {
        return String.join("\n",
                "Commands (timestamps: \"YYYY-MM-DD HH:MM\", quotes optional):",
                "  LOAD <csv_file>                                   reset everything and load a CSV",
                "  STATS                                             counts, BST heights, hash statistics",
                "  LIST_RUNWAY <runway>                              in-order listing of a runway BST",
                "  FIND <flight_id>                                  registry lookup (shows probes)",
                "  ADD <id> <airline> <origin> <dest> <runway> \"<start>\" \"<end>\" <priority>",
                "  CANCEL <flight_id>                                cancel (kept in registry)",
                "  DELETE <flight_id>                                remove record completely (tombstone)",
                "  RESCHEDULE <flight_id> \"<new_start>\" [<runway>]   move a flight, duration preserved",
                "  CHECK_CONFLICT <runway> \"<start>\" \"<end>\"         predecessor/successor conflict test",
                "  RUNWAY_CLOSURE <runway> \"<start>\" \"<end>\"         Scenario A",
                "  EMERGENCY_INSERT [<id> <airline> <origin> <dest> <runway> \"<start>\" \"<end>\" <priority>]",
                "                                                    Scenario B (no arguments = official EM90001)",
                "  MASS_CANCEL \"<start>\" \"<end>\"                      Scenario C",
                "  SORT_PRIORITY [limit]                             stable counting sort by priority",
                "  SORT_ID [limit]                                   LSD radix sort by flight ID",
                "  ANALYZE                                           divide & conquer max disruption window",
                "  MATRIX                                            route matrix, classical vs Strassen",
                "  PERFECT_HASH [rule_id ...]                        FKS perfect hashing demo",
                "  BENCHMARK [QUICK|FULL]                            experiment suite",
                "  TRACE ON|OFF                                      show probes, BST paths, sort passes",
                "  HELP | EXIT");
    }
}
