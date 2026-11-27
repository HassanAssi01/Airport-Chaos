package airportchaos.scenarios;

import airportchaos.model.FlightStatus;
import airportchaos.util.TimeUtil;

import java.util.ArrayList;

/** Result of a crisis command: one entry per affected flight, conflicts, notes and totals. */
public class CrisisReport {

    private String title;
    private ArrayList<ReportEntry> entries = new ArrayList<>();
    private ArrayList<String> conflictIds = new ArrayList<>();
    private ArrayList<String> notes = new ArrayList<>();

    public CrisisReport(String title) {
        this.title = title;
    }

    public void addEntry(ReportEntry entry) { entries.add(entry); }
    public void addConflict(String flightId) { conflictIds.add(flightId); }
    public void addNote(String note) { notes.add(note); }

    public ArrayList<ReportEntry> getEntries() { return entries; }
    public ArrayList<String> getConflictIds() { return conflictIds; }

    public int getAffectedCount() {
        return entries.size();
    }

    public int getDelayedCount() {
        return countStatus(FlightStatus.DELAYED);
    }

    public int getCancelledCount() {
        return countStatus(FlightStatus.CANCELLED);
    }

    private int countStatus(FlightStatus status) {
        int count = 0;
        for (int i = 0; i < entries.size(); i++) {
            if (entries.get(i).getNewStatus() == status) {
                count++;
            }
        }
        return count;
    }

    public int getTotalDelayMinutes() {
        int total = 0;
        for (int i = 0; i < entries.size(); i++) {
            total += entries.get(i).getDelayMinutes();
        }
        return total;
    }

    public ArrayList<String> getAffectedIds() {
        ArrayList<String> ids = new ArrayList<>();
        for (int i = 0; i < entries.size(); i++) {
            ids.add(entries.get(i).getFlightId());
        }
        return ids;
    }

    /** The full printable report. */
    public String format() {
        String text = "===== " + title + " =====\n";
        for (int i = 0; i < notes.size(); i++) {
            text += notes.get(i) + "\n";
        }
        if (!conflictIds.isEmpty()) {
            text += "Conflicting flight IDs: " + String.join(", ", conflictIds) + "\n";
        }
        if (!entries.isEmpty()) {
            text += String.format("%-4s %-9s %-4s %-2s %-29s %-29s %-9s %s%n",
                    "#", "FLIGHT", "RWY", "P", "OLD [start, end)", "NEW [start, end)", "STATUS", "DELAY");
            for (int i = 0; i < entries.size(); i++) {
                ReportEntry entry = entries.get(i);
                String oldInterval = "[" + TimeUtil.format(entry.getOldStart()) + ", " + TimeUtil.formatClock(entry.getOldEnd()) + ")";
                String newInterval = "-";
                if (entry.getNewStatus() != FlightStatus.CANCELLED) {
                    newInterval = "[" + TimeUtil.format(entry.getNewStart()) + ", " + TimeUtil.formatClock(entry.getNewEnd()) + ")";
                }
                text += String.format("%-4d %-9s %-4s %-2d %-29s %-29s %-9s %d min%n",
                        i + 1, entry.getFlightId(), entry.getRunway(), entry.getPriority(), oldInterval, newInterval,
                        entry.getNewStatus(), entry.getDelayMinutes());
            }
        }
        if (entries.isEmpty()) {
            text += "Affected IDs: (none)\n";
        } else {
            text += "Affected IDs: " + String.join(", ", getAffectedIds()) + "\n";
        }
        text += String.format("TOTALS: affected=%d, delayed=%d, cancelled=%d, total delay=%d minutes",
                getAffectedCount(), getDelayedCount(), getCancelledCount(), getTotalDelayMinutes());
        return text;
    }
}
