package airportchaos.scenarios;

import airportchaos.model.Flight;
import airportchaos.model.FlightStatus;

/** One affected flight in a crisis report (old and new times, status, delay). */
public class ReportEntry {

    private String flightId;
    private String runway;
    private int priority;
    private int oldStart;
    private int oldEnd;
    private int newStart;
    private int newEnd;
    private FlightStatus newStatus;
    private int delayMinutes;

    public ReportEntry(Flight flight, int oldStart, int oldEnd) {
        this.flightId = flight.getFlightId();
        this.runway = flight.getRunway();
        this.priority = flight.getPriority();
        this.oldStart = oldStart;
        this.oldEnd = oldEnd;
        this.newStart = flight.getStartTime();
        this.newEnd = flight.getEndTime();
        this.newStatus = flight.getStatus();
        this.delayMinutes = flight.getDelayMinutes();
    }

    public String getFlightId() { return flightId; }
    public String getRunway() { return runway; }
    public int getPriority() { return priority; }
    public int getOldStart() { return oldStart; }
    public int getOldEnd() { return oldEnd; }
    public int getNewStart() { return newStart; }
    public int getNewEnd() { return newEnd; }
    public FlightStatus getNewStatus() { return newStatus; }
    public int getDelayMinutes() { return delayMinutes; }
}
