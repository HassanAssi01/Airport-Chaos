package airportchaos.trees;

import airportchaos.model.Flight;

/** BST node: key (startTime, flightId), the end time and the flight. */
public class BSTNode {

    int startTime;
    String flightId;
    int endTime;
    Flight flight;
    BSTNode leftChild;
    BSTNode rightChild;

    BSTNode(Flight flight) {
        this.startTime = flight.getStartTime();
        this.flightId = flight.getFlightId();
        this.endTime = flight.getEndTime();
        this.flight = flight;
    }

    public int getStartTime() { return startTime; }
    public String getFlightId() { return flightId; }
    public int getEndTime() { return endTime; }
    public Flight getFlight() { return flight; }
}
