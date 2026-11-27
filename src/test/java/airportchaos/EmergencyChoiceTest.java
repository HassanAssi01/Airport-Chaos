package airportchaos;

import airportchaos.cli.CommandProcessor;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.util.Scanner;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * EMERGENCY_INSERT when the requested slot is taken: the user chooses whether to accept the offered slot.
 * On small_scenarios.csv, R1 09:00-09:05 conflicts with T101, and the earliest free slot is 09:10-09:15.
 */
class EmergencyChoiceTest {

    private static final String EMERGENCY = "EMERGENCY_INSERT EM1 EM JFK BOS R1 \"2026-11-27 09:00\" \"2026-11-27 09:05\" 1";

    /** Loads the small file, runs the emergency insert (answering with the given text, or batch mode if null), then FIND EM1. */
    private static String run(String userAnswer) {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        CommandProcessor processor = new CommandProcessor(new PrintStream(buffer));
        if (userAnswer != null) {
            processor.setUserInput(new Scanner(userAnswer));
        }
        processor.execute("LOAD " + TestData.SMALL_CSV);
        processor.execute(EMERGENCY);
        processor.execute("FIND EM1");
        return buffer.toString();
    }

    @Test
    void userAcceptsOfferedSlot() {
        String output = run("y\n");
        assertTrue(output.contains("Earliest conflict-free slot: [2026-11-27 09:10, 09:15)"));
        assertTrue(output.contains("The user ACCEPTED the offered slot."));
        assertTrue(output.contains("FOUND"));
    }

    @Test
    void userDeclinesOfferedSlot() {
        String output = run("maybe\nn\n");   // an invalid answer is asked again
        assertTrue(output.contains("Please answer y or n."));
        assertTrue(output.contains("The user DECLINED the offered slot."));
        assertTrue(output.contains("Flight NOT inserted."));
        assertTrue(output.contains("ERROR: Flight 'EM1' not found"));
    }

    @Test
    void batchModeAcceptsAutomatically() {
        String output = run(null);
        assertTrue(output.contains("Batch mode: the offered slot is accepted automatically"));
        assertTrue(output.contains("FOUND"));
    }
}
