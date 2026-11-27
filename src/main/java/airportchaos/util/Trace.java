package airportchaos.util;

/**
 * TRACE ON/OFF switch. When it is on, the hash table, the BSTs and the sorts print their steps.
 * Callers check "if (Trace.enabled)" first so the message is only built when needed.
 */
public class Trace {

    public static boolean enabled = false;

    public static void print(String message) {
        System.out.println("  [TRACE] " + message);
    }
}
