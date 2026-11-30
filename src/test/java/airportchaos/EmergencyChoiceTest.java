package airportchaos;

import airportchaos.cli.CommandProcessor;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.util.Scanner;

import static org.junit.jupiter.api.Assertions.assertTrue;

class EmergencyChoiceTest {
    private static final String EMERGENCY = "EMERGENCY_INSERT EM1 EM JFK BOS R1 \"2026-11-27 09:00\" \"2026-11-27 09:05\" 1";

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
        String output = run("maybe\nn\n");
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
