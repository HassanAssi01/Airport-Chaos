package airportchaos.util;

// I use one global switch so the algorithms can print their steps on demand.
public class Trace {
    public static boolean enabled = false;

    public static void print(String message) {
        System.out.println("  [TRACE] " + message);
    }
}
