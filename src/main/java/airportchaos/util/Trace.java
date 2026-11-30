package airportchaos.util;

public class Trace {
    public static boolean enabled = false;

    public static void print(String message) {
        System.out.println("  [TRACE] " + message);
    }
}
