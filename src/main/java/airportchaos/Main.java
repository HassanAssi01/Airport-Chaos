package airportchaos;

import airportchaos.cli.CommandProcessor;
import airportchaos.cli.InteractiveMenu;
import airportchaos.util.AirportException;

import java.util.Scanner;

/**
 * Starts the program.
 *   no arguments       -> interactive menu
 *   --batch <file>     -> run a command file
 *   --cmd "<command>"  -> run one or more commands
 */
public class Main {

    public static void main(String[] args) {
        CommandProcessor processor = new CommandProcessor(System.out);

        if (args.length == 0) {
            Scanner scanner = new Scanner(System.in);
            processor.setUserInput(scanner);   // lets EMERGENCY_INSERT ask "accept the offered slot? (y/n)"
            new InteractiveMenu(processor, scanner).run();
            return;
        }
        if (args[0].equals("--batch") && args.length == 2) {
            try {
                processor.runBatchFile(args[1]);
            } catch (AirportException e) {
                System.out.println("ERROR: " + e.getMessage());
                System.exit(2);
            }
            return;
        }
        if (args[0].equals("--cmd") && args.length >= 2) {
            for (int i = 1; i < args.length; i++) {
                System.out.println("> " + args[i]);
                if (!processor.execute(args[i])) {
                    break;
                }
            }
            return;
        }
        System.out.println("Usage:");
        System.out.println("  java -cp out airportchaos.Main                     (interactive menu)");
        System.out.println("  java -cp out airportchaos.Main --batch <file>      (command file)");
        System.out.println("  java -cp out airportchaos.Main --cmd \"<command>\"   (single command(s))");
        System.out.println();
        System.out.println(CommandProcessor.helpText());
        System.exit(1);
    }
}
