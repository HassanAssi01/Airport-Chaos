package airportchaos.model;

import airportchaos.util.TimeUtil;

/**
 * One flight. Times are minutes since 2000-01-01 00:00 (see TimeUtil).
 * originalStart/originalEnd never change; startTime/endTime are the current slot.
 */
public class Flight {

    private final String flightId;
    private final String airline;
    private final String origin;
    private final String destination;
    private String runway;
    private final int originalStart;
    private final int originalEnd;
    private int startTime;
    private int endTime;
    private final int priority;
    private FlightStatus status;

    public Flight(String flightId, String airline, String origin, String destination, String runway,
                  int startTime, int endTime, int priority, FlightStatus status) {
        this.flightId = flightId;
        this.airline = airline;
        this.origin = origin;
        this.destination = destination;
        this.runway = runway;
        this.originalStart = startTime;
        this.originalEnd = endTime;
        this.startTime = startTime;
        this.endTime = endTime;
        this.priority = priority;
        this.status = status;
    }

    public String getFlightId() { return flightId; }
    public String getAirline() { return airline; }
    public String getOrigin() { return origin; }
    public String getDestination() { return destination; }
    public String getRunway() { return runway; }
    public int getOriginalStart() { return originalStart; }
    public int getOriginalEnd() { return originalEnd; }
    public int getStartTime() { return startTime; }
    public int getEndTime() { return endTime; }
    public int getPriority() { return priority; }
    public FlightStatus getStatus() { return status; }

    public void setRunway(String runway) { this.runway = runway; }
    public void setStatus(FlightStatus status) { this.status = status; }

    /** Moves the flight to a new interval (used only by the scheduler, which keeps the BST in sync). */
    public void setTimes(int newStart, int newEnd) {
        this.startTime = newStart;
        this.endTime = newEnd;
    }

    /** Duration is always computed from the data, never hard-coded. */
    public int getDuration() {
        return endTime - startTime;
    }

    /** Delay in minutes relative to the ORIGINAL scheduled start (0 if not later). */
    public int getDelayMinutes() {
        if (status == FlightStatus.CANCELLED) {
            return 0;
        }
        int delay = startTime - originalStart;
        if (delay < 0) {
            return 0;
        }
        return delay;
    }

    /** A flight is "active" (it occupies its runway BST) unless it is cancelled. */
    public boolean isActive() {
        return status != FlightStatus.CANCELLED;
    }

    @Override
    public String toString() {
        return String.format("%-9s %-3s %-4s->%-4s %-3s [%s, %s) P%d %-9s",
                flightId, airline, origin, destination, runway,
                TimeUtil.format(startTime), TimeUtil.formatClock(endTime), priority, status);
    }
}
