package airportchaos.cli;

import java.util.Scanner;

/** Numbered menu. Each option asks for its arguments and runs the matching command. */
public class InteractiveMenu {

    private static final String DEFAULT_CSV = "data/airport_flights.csv";

    private CommandProcessor processor;
    private Scanner scanner;
    private boolean traceOn = false;

    public InteractiveMenu(CommandProcessor processor, Scanner scanner) {
        this.processor = processor;
        this.scanner = scanner;
    }

    public void run() {
        System.out.println("=== AIRPORT CHAOS - Flight Scheduling & Crisis Recovery Engine (CP3) ===");
        while (true) {
            printMenu();
            System.out.print("Choose an option: ");
            if (!scanner.hasNextLine()) {
                break;
            }
            String choiceText = scanner.nextLine().trim();
            int choice;
            try {
                choice = Integer.parseInt(choiceText);
            } catch (NumberFormatException e) {
                System.out.println("ERROR: please enter a number from the menu");
                continue;
            }
            if (choice == 0) {
                System.out.println("Goodbye.");
                break;
            }
            String command = buildCommand(choice);
            if (command == null) {
                continue;
            }
            System.out.println("> " + command);
            boolean keepGoing = processor.execute(command);   // false after an EXIT command
            if (!keepGoing) {
                break;
            }
        }
    }

    private void printMenu() {
        System.out.println();
        System.out.println(" 1) Load CSV file");
        System.out.println(" 2) Show statistics");
        System.out.println(" 3) List runway");
        System.out.println(" 4) Find flight");
        System.out.println(" 5) Add flight");
        System.out.println(" 6) Cancel flight");
        System.out.println(" 7) Reschedule flight");
        System.out.println(" 8) Check conflict");
        System.out.println(" 9) Runway closure (Scenario A)");
        System.out.println("10) Emergency insert (Scenario B, blank ID = official EM90001)");
        System.out.println("11) Mass cancel (Scenario C)");
        System.out.println("12) Sort by priority (counting sort)");
        System.out.println("13) Sort by flight ID (radix sort)");
        System.out.println("14) Analyze disruption (divide & conquer)");
        System.out.println("15) Route matrix (classical vs Strassen)");
        System.out.println("16) Perfect hashing demo");
        System.out.println("17) Run benchmarks");
        System.out.println("18) Toggle TRACE");
        System.out.println("19) Delete flight record (hash tombstone)");
        System.out.println(" 0) Exit");
    }

    /** Asks for the arguments of the chosen option and returns the command line (null = nothing to run). */
    private String buildCommand(int choice) {
        if (choice == 1) {
            String file = ask("CSV file [" + DEFAULT_CSV + "]");
            if (file.isEmpty()) {
                file = DEFAULT_CSV;
            }
            return "LOAD " + quote(file);
        } else if (choice == 2) {
            return "STATS";
        } else if (choice == 3) {
            return "LIST_RUNWAY " + quote(ask("Runway (e.g. R1)"));
        } else if (choice == 4) {
            return "FIND " + quote(ask("Flight ID"));
        } else if (choice == 5) {
            return "ADD " + quote(ask("Flight ID")) + " " + quote(ask("Airline")) + " " + quote(ask("Origin"))
                    + " " + quote(ask("Destination")) + " " + quote(ask("Runway"))
                    + " " + quote(ask("Start (YYYY-MM-DD HH:MM)")) + " " + quote(ask("End (YYYY-MM-DD HH:MM)"))
                    + " " + quote(ask("Priority (1-3)"));
        } else if (choice == 6) {
            return "CANCEL " + quote(ask("Flight ID"));
        } else if (choice == 7) {
            String command = "RESCHEDULE " + quote(ask("Flight ID")) + " " + quote(ask("New start (YYYY-MM-DD HH:MM)"));
            String runway = ask("New runway (blank = same)");
            if (!runway.isEmpty()) {
                command += " " + quote(runway);
            }
            return command;
        } else if (choice == 8) {
            return "CHECK_CONFLICT " + quote(ask("Runway")) + " " + quote(ask("Start (YYYY-MM-DD HH:MM)"))
                    + " " + quote(ask("End (YYYY-MM-DD HH:MM)"));
        } else if (choice == 9) {
            return "RUNWAY_CLOSURE " + quote(ask("Runway")) + " " + quote(ask("Closure start")) + " " + quote(ask("Closure end"));
        } else if (choice == 10) {
            return buildEmergencyCommand();
        } else if (choice == 11) {
            return "MASS_CANCEL " + quote(ask("Window start")) + " " + quote(ask("Window end"));
        } else if (choice == 12) {
            String limit = ask("How many to show (blank = 20)");
            if (limit.isEmpty()) {
                return "SORT_PRIORITY";
            }
            return "SORT_PRIORITY " + quote(limit);
        } else if (choice == 13) {
            String limit = ask("How many to show (blank = 20)");
            if (limit.isEmpty()) {
                return "SORT_ID";
            }
            return "SORT_ID " + quote(limit);
        } else if (choice == 14) {
            return "ANALYZE";
        } else if (choice == 15) {
            return "MATRIX";
        } else if (choice == 16) {
            return "PERFECT_HASH";
        } else if (choice == 17) {
            String mode = ask("QUICK or FULL (blank = QUICK)");
            if (mode.isEmpty()) {
                return "BENCHMARK";
            }
            return "BENCHMARK " + quote(mode);
        } else if (choice == 18) {
            traceOn = !traceOn;
            if (traceOn) {
                return "TRACE ON";
            }
            return "TRACE OFF";
        } else if (choice == 19) {
            return "DELETE " + quote(ask("Flight ID"));
        } else {
            System.out.println("ERROR: no option " + choice);
            return null;
        }
    }

    private String buildEmergencyCommand() {
        String flightId = ask("Flight ID (blank = official EM90001 JFK->BOS R1 2026-11-27 09:00-09:05 P1)");
        if (flightId.isEmpty()) {
            return "EMERGENCY_INSERT";
        }
        return "EMERGENCY_INSERT " + quote(flightId) + " " + quote(ask("Airline")) + " " + quote(ask("Origin"))
                + " " + quote(ask("Destination")) + " " + quote(ask("Runway"))
                + " " + quote(ask("Start (YYYY-MM-DD HH:MM)")) + " " + quote(ask("End (YYYY-MM-DD HH:MM)"))
                + " " + quote(ask("Priority (1-3)"));
    }

    /** Prints a prompt and reads one line (empty text if the input has ended). */
    private String ask(String prompt) {
        System.out.print(prompt + ": ");
        if (!scanner.hasNextLine()) {
            return "";
        }
        return scanner.nextLine().trim();
    }

    /** Puts double quotes around a value so that values with spaces (timestamps) stay one argument. */
    private static String quote(String value) {
        return "\"" + value + "\"";
    }
}
