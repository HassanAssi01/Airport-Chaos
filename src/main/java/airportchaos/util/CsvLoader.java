package airportchaos.util;

import airportchaos.model.Flight;
import airportchaos.model.FlightStatus;
import airportchaos.scheduling.AirportSystem;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;

// I load the CSV row by row; a bad row is rejected with a reason, not a crash.
public class CsvLoader {
    public static final String EXPECTED_HEADER =
            "flight_id,airline,origin,destination,runway,start_time,end_time,priority,status";
    private static final int FIELD_COUNT = 9;

    private int loadedCount;
    private int rejectedCount;
    private final ArrayList<String> errors = new ArrayList<>();

    public void load(String path, AirportSystem system) throws AirportException {
        ArrayList<String> lines = readLines(path);
        if (lines.isEmpty()) {
            throw new AirportException("CSV file '" + path + "' is empty");
        }
        // I remove a hidden marker some editors put at the start of a file before checking the header.
        String header = lines.get(0).replace("\uFEFF", "").trim();
        if (!header.equalsIgnoreCase(EXPECTED_HEADER)) {
            throw new AirportException("Unexpected CSV header in '" + path + "'. Expected: " + EXPECTED_HEADER);
        }

        for (int i = 1; i < lines.size(); i++) {
            String line = lines.get(i);
            int lineNumber = i + 1;
            if (line.trim().isEmpty()) {
                continue;
            }
            try {
                Flight flight = parseLine(line);
                system.addFlight(flight);
                loadedCount++;
            } catch (AirportException e) {
                rejectedCount++;
                errors.add("line " + lineNumber + ": " + e.getMessage());
            }
        }
    }

    // I fall back to the data/ folder so the user can type just the file name.
    public static String resolvePath(String path) {
        if (!new File(path).exists() && new File("data", path).exists()) {
            return new File("data", path).getPath();
        }
        return path;
    }

    private static ArrayList<String> readLines(String path) throws AirportException {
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
            throw new AirportException("Cannot read file '" + path + "': " + e.getMessage());
        }
        return lines;
    }

    public static Flight parseLine(String line) throws AirportException {
        // I use limit -1 so empty trailing fields are still counted.
        String[] fields = line.split(",", -1);
        if (fields.length != FIELD_COUNT) {
            throw new AirportException("expected " + FIELD_COUNT + " fields but found " + fields.length);
        }
        for (int i = 0; i < fields.length; i++) {
            fields[i] = fields[i].trim();
        }
        return createFlight(fields[0], fields[1], fields[2], fields[3], fields[4],
                fields[5], fields[6], fields[7], fields[8]);
    }

    // I validate here so CSV rows, ADD and EMERGENCY_INSERT all follow the same rules.
    public static Flight createFlight(String flightId, String airline, String origin, String destination,
                                      String runway, String startText, String endText,
                                      String priorityText, String statusText) throws AirportException {
        validateFlightId(flightId);
        validateCode(airline, "airline");
        validateCode(origin, "origin");
        validateCode(destination, "destination");
        validateRunway(runway);
        int startTime = TimeUtil.parse(startText);
        int endTime = TimeUtil.parse(endText);
        if (startTime >= endTime) {
            throw new AirportException("start_time must be before end_time for " + flightId);
        }
        int priority;
        try {
            priority = Integer.parseInt(priorityText.trim());
        } catch (NumberFormatException e) {
            throw new AirportException("priority '" + priorityText + "' is not an integer");
        }
        if (priority < 1 || priority > 3) {
            throw new AirportException("priority must be 1, 2 or 3 (got " + priority + ")");
        }
        FlightStatus status;
        String statusUpper = statusText.trim().toUpperCase();
        if (statusUpper.equals("SCHEDULED")) {
            status = FlightStatus.SCHEDULED;
        } else if (statusUpper.equals("DELAYED")) {
            status = FlightStatus.DELAYED;
        } else if (statusUpper.equals("CANCELLED")) {
            status = FlightStatus.CANCELLED;
        } else {
            throw new AirportException("unknown status '" + statusText + "'");
        }
        return new Flight(flightId, airline, origin, destination, runway, startTime, endTime, priority, status);
    }

    public static void validateFlightId(String flightId) throws AirportException {
        if (flightId == null || flightId.isEmpty()) {
            throw new AirportException("flight_id is empty");
        }
        for (int i = 0; i < flightId.length(); i++) {
            char c = flightId.charAt(i);
            boolean ok = (c >= '0' && c <= '9') || (c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z');
            if (!ok) {
                throw new AirportException("flight_id '" + flightId + "' is not alphanumeric");
            }
        }
    }

    private static void validateCode(String code, String fieldName) throws AirportException {
        if (code == null || code.isEmpty()) {
            throw new AirportException(fieldName + " is empty");
        }
    }

    public static void validateRunway(String runway) throws AirportException {
        if (runway == null || runway.length() < 2 || runway.length() > 4 || runway.charAt(0) != 'R') {
            throw new AirportException("invalid runway '" + runway + "' (expected R1, R2, ...)");
        }
        for (int i = 1; i < runway.length(); i++) {
            if (runway.charAt(i) < '0' || runway.charAt(i) > '9') {
                throw new AirportException("invalid runway '" + runway + "' (expected R1, R2, ...)");
            }
        }
        if (Integer.parseInt(runway.substring(1)) < 1) {
            throw new AirportException("invalid runway '" + runway + "' (number must be >= 1)");
        }
    }

    public int getLoadedCount() { return loadedCount; }
    public int getRejectedCount() { return rejectedCount; }
    public ArrayList<String> getErrors() { return errors; }

    public String getSummary() {
        StringBuilder sb = new StringBuilder();
        sb.append("Loaded ").append(loadedCount).append(" flight(s), rejected ").append(rejectedCount).append(" row(s).");
        int shown = Math.min(errors.size(), 20);
        for (int i = 0; i < shown; i++) {
            sb.append("\n  rejected ").append(errors.get(i));
        }
        if (errors.size() > shown) {
            sb.append("\n  ... ").append(errors.size() - shown).append(" more");
        }
        return sb.toString();
    }
}
