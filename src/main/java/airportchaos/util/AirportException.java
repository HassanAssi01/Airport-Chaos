package airportchaos.util;

/** Error for invalid input or an operation that is not allowed. The message is shown to the user. */
public class AirportException extends Exception {
    public AirportException(String message) {
        super(message);
    }
}
