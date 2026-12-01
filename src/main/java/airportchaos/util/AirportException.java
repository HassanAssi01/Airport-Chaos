package airportchaos.util;

// I use one checked exception for all user errors so the CLI can print them cleanly.
public class AirportException extends Exception {
    public AirportException(String message) {
        super(message);
    }
}
