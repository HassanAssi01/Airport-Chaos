package airportchaos;

import airportchaos.model.Flight;
import airportchaos.trees.BSTNode;
import airportchaos.trees.RunwayBST;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;

import static airportchaos.TestData.at;
import static airportchaos.TestData.flight;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RunwayBSTTest {

    private static String ids(ArrayList<Flight> flights) {
        StringBuilder sb = new StringBuilder();
        for (Flight flight : flights) {
            sb.append(flight.getFlightId()).append(' ');
        }
        return sb.toString().trim();
    }

    /** Root 10:00 with children 09:00 / 11:00 and grandchildren. */
    private static RunwayBST sampleTree() {
        RunwayBST tree = new RunwayBST("R1");
        tree.insert(flight("M", "R1", "10:00", "10:05", 1));
        tree.insert(flight("D", "R1", "09:00", "09:05", 1));
        tree.insert(flight("T", "R1", "11:00", "11:05", 1));
        tree.insert(flight("B", "R1", "08:30", "08:35", 1));
        tree.insert(flight("G", "R1", "09:30", "09:35", 1));
        tree.insert(flight("P", "R1", "10:30", "10:35", 1));
        tree.insert(flight("X", "R1", "11:30", "11:35", 1));
        return tree;
    }

    @Test
    void deleteRootWithTwoChildrenUsesSuccessor() {
        RunwayBST tree = sampleTree();
        assertTrue(tree.delete(at("10:00"), "M"));
        assertEquals("P", tree.getRoot().getFlightId(), "in-order successor replaces the root");
        assertEquals("B D G P T X", ids(tree.inorder()));
        assertNull(tree.search(at("10:00"), "M"));
        assertNull(tree.checkInvariants());
    }

    @Test
    void predecessorAndSuccessor() {
        RunwayBST tree = sampleTree();
        assertEquals("G", tree.predecessor(at("10:00"), "M").getFlightId());
        assertEquals("P", tree.successor(at("10:00"), "M").getFlightId());
        assertEquals("M", tree.predecessor(at("10:15"), "").getFlightId());   // key not in tree
        assertEquals("P", tree.successor(at("10:15"), "").getFlightId());
        assertNull(tree.predecessor(at("08:30"), "B"));
        assertNull(tree.successor(at("11:30"), "X"));
        BSTNode[] around = tree.neighbors(at("09:30"));
        assertEquals("D", around[0].getFlightId());           // starts strictly before 09:30
        assertEquals("G", around[1].getFlightId());           // first start at/after 09:30
    }

    @Test
    void exactBoundaryIsNotAConflict() {
        RunwayBST tree = new RunwayBST("R1");
        tree.insert(flight("A", "R1", "09:15", "09:20", 1));
        tree.insert(flight("C", "R1", "09:30", "09:35", 1));
        assertFalse(tree.hasConflict(at("09:20"), at("09:25")), "[09:15,09:20) and [09:20,09:25) touch only");
        assertFalse(tree.hasConflict(at("09:25"), at("09:30")), "ends exactly when C starts");
        assertFalse(tree.hasConflict(at("09:10"), at("09:15")));
        assertTrue(tree.hasConflict(at("09:19"), at("09:24")));
        assertTrue(tree.hasConflict(at("09:26"), at("09:31")));
        assertTrue(tree.hasConflict(at("09:00"), at("10:00")), "interval covering both flights");
        assertEquals("A C", ids(tree.findConflicts(at("09:00"), at("10:00"))));
        assertEquals(0, tree.findConflicts(at("09:20"), at("09:30")).size());
    }
}
