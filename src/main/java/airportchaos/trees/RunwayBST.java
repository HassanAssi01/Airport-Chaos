package airportchaos.trees;

import airportchaos.model.Flight;
import airportchaos.util.TimeUtil;
import airportchaos.util.Trace;

import java.util.ArrayList;

// I keep one BST per runway, ordered by (start_time, flight_id).
public class RunwayBST {
    private BSTNode root;
    private int size;
    private String runwayName;

    public RunwayBST(String runwayName) {
        this.runwayName = runwayName;
    }

    public BSTNode getRoot() { return root; }
    public int size() { return size; }
    public String getRunwayName() { return runwayName; }

    public int getRunwayNumber() {
        return Integer.parseInt(runwayName.substring(1));
    }

    // I break start-time ties with the flight ID so every key is unique.
    public static int compareKeys(int startA, String idA, int startB, String idB) {
        if (startA < startB) {
            return -1;
        }
        if (startA > startB) {
            return 1;
        }
        return idA.compareTo(idB);
    }

    private static String describe(BSTNode node) {
        return node.flightId + "@" + TimeUtil.formatClock(node.startTime);
    }

    public boolean insert(Flight flight) {
        BSTNode newNode = new BSTNode(flight);
        if (Trace.enabled) {
            Trace.print("BST[" + runwayName + "] insert " + describe(newNode));
        }
        if (root == null) {
            root = newNode;
            size++;
            if (Trace.enabled) {
                Trace.print("  tree was empty -> new ROOT");
            }
            return true;
        }
        // I go left for smaller keys and right for larger ones until I find a free spot.
        BSTNode current = root;
        while (true) {
            int cmp = compareKeys(newNode.startTime, newNode.flightId, current.startTime, current.flightId);
            // I refuse a duplicate key instead of inserting it twice.
            if (cmp == 0) {
                if (Trace.enabled) {
                    Trace.print("  visit " + describe(current) + " -> same key already exists");
                }
                return false;
            }
            if (cmp < 0) {
                if (Trace.enabled) {
                    Trace.print("  visit " + describe(current) + " -> go LEFT");
                }
                if (current.leftChild == null) {
                    current.leftChild = newNode;
                    break;
                }
                current = current.leftChild;
            } else {
                if (Trace.enabled) {
                    Trace.print("  visit " + describe(current) + " -> go RIGHT");
                }
                if (current.rightChild == null) {
                    current.rightChild = newNode;
                    break;
                }
                current = current.rightChild;
            }
        }
        size++;
        return true;
    }

    public BSTNode search(int startTime, String flightId) {
        if (Trace.enabled) {
            Trace.print("BST[" + runwayName + "] search " + flightId + "@" + TimeUtil.formatClock(startTime));
        }
        BSTNode current = root;
        while (current != null) {
            int cmp = compareKeys(startTime, flightId, current.startTime, current.flightId);
            if (cmp == 0) {
                if (Trace.enabled) {
                    Trace.print("  visit " + describe(current) + " -> FOUND");
                }
                return current;
            }
            if (cmp < 0) {
                if (Trace.enabled) {
                    Trace.print("  visit " + describe(current) + " -> go LEFT");
                }
                current = current.leftChild;
            } else {
                if (Trace.enabled) {
                    Trace.print("  visit " + describe(current) + " -> go RIGHT");
                }
                current = current.rightChild;
            }
        }
        if (Trace.enabled) {
            Trace.print("  reached null -> NOT FOUND");
        }
        return null;
    }

    public boolean delete(int startTime, String flightId) {
        BSTNode parent = null;
        BSTNode current = root;
        while (current != null) {
            int cmp = compareKeys(startTime, flightId, current.startTime, current.flightId);
            if (cmp == 0) {
                break;
            }
            parent = current;
            if (cmp < 0) {
                current = current.leftChild;
            } else {
                current = current.rightChild;
            }
        }
        if (current == null) {
            if (Trace.enabled) {
                Trace.print("BST[" + runwayName + "] delete " + flightId + ": key not found");
            }
            return false;
        }

        // I handle the three delete cases: leaf, one child, two children.
        if (current.leftChild != null && current.rightChild != null) {
            deleteNodeWithTwoChildren(current);
        } else {
            deleteNodeWithAtMostOneChild(current, parent);
        }
        size--;
        return true;
    }

    private void deleteNodeWithAtMostOneChild(BSTNode node, BSTNode parent) {
        BSTNode child;
        if (node.leftChild != null) {
            child = node.leftChild;
        } else {
            child = node.rightChild;
        }
        if (Trace.enabled) {
            if (child == null) {
                Trace.print("BST[" + runwayName + "] delete " + describe(node) + ": leaf");
            } else {
                Trace.print("BST[" + runwayName + "] delete " + describe(node) + ": one child, replaced by " + describe(child));
            }
        }
        if (parent == null) {
            root = child;
        } else if (parent.leftChild == node) {
            parent.leftChild = child;
        } else {
            parent.rightChild = child;
        }
    }

    private void deleteNodeWithTwoChildren(BSTNode node) {
        BSTNode successorParent = node;
        BSTNode successor = node.rightChild;
        // I find the next larger key: the leftmost node of the right subtree.
        while (successor.leftChild != null) {
            successorParent = successor;
            successor = successor.leftChild;
        }
        if (Trace.enabled) {
            Trace.print("BST[" + runwayName + "] delete " + describe(node)
                    + ": two children, replace with successor " + describe(successor));
        }

        // I copy the successor up, then unlink it (it has no left child).
        node.startTime = successor.startTime;
        node.flightId = successor.flightId;
        node.endTime = successor.endTime;
        node.flight = successor.flight;

        if (successorParent == node) {
            successorParent.rightChild = successor.rightChild;
        } else {
            successorParent.leftChild = successor.rightChild;
        }
    }

    // I walk down once and remember the last smaller key: O(h).
    public BSTNode predecessor(int startTime, String flightId) {
        BSTNode current = root;
        BSTNode candidate = null;
        while (current != null) {
            if (compareKeys(current.startTime, current.flightId, startTime, flightId) < 0) {
                candidate = current;
                current = current.rightChild;
            } else {
                current = current.leftChild;
            }
        }
        return candidate;
    }

    public BSTNode successor(int startTime, String flightId) {
        BSTNode current = root;
        BSTNode candidate = null;
        while (current != null) {
            if (compareKeys(current.startTime, current.flightId, startTime, flightId) > 0) {
                candidate = current;
                current = current.leftChild;
            } else {
                current = current.rightChild;
            }
        }
        return candidate;
    }

    public BSTNode[] neighbors(int startTime) {
        // I use an empty ID so my search key comes before any real flight with the same start.
        BSTNode before = predecessor(startTime, "");
        BSTNode after = successor(startTime, "");
        if (Trace.enabled) {
            String beforeText = "none";
            if (before != null) {
                beforeText = describe(before) + "-" + TimeUtil.formatClock(before.endTime);
            }
            String afterText = "none";
            if (after != null) {
                afterText = describe(after) + "-" + TimeUtil.formatClock(after.endTime);
            }
            Trace.print("BST[" + runwayName + "] neighbors of " + TimeUtil.formatClock(startTime)
                    + ": predecessor = " + beforeText + ", successor = " + afterText);
        }
        BSTNode[] result = new BSTNode[2];
        result[0] = before;
        result[1] = after;
        return result;
    }

    public boolean hasConflict(int startTime, int endTime) {
        BSTNode[] around = neighbors(startTime);
        BSTNode before = around[0];
        BSTNode after = around[1];
        // I only check the two neighbours: flights on a runway never overlap, so nothing else can intersect.
        boolean conflictBefore = before != null && before.endTime > startTime;
        boolean conflictAfter = after != null && after.startTime < endTime;
        return conflictBefore || conflictAfter;
    }

    // I return the predecessor if it runs into the window, plus every flight starting inside it.
    public ArrayList<Flight> findConflicts(int startTime, int endTime) {
        ArrayList<Flight> conflicts = new ArrayList<>();
        BSTNode before = neighbors(startTime)[0];
        if (before != null && before.endTime > startTime) {
            conflicts.add(before.flight);
        }
        ArrayList<Flight> inside = rangeSearch(startTime, endTime);
        for (int i = 0; i < inside.size(); i++) {
            conflicts.add(inside.get(i));
        }
        return conflicts;
    }

    // I use a loop with my own stack instead of recursion, so a very tall tree cannot crash the program.
    public ArrayList<Flight> inorder() {
        ArrayList<Flight> result = new ArrayList<>();
        ArrayList<BSTNode> stack = new ArrayList<>();
        BSTNode current = root;
        while (current != null || !stack.isEmpty()) {
            while (current != null) {
                stack.add(current);
                current = current.leftChild;
            }
            current = stack.remove(stack.size() - 1);
            result.add(current.flight);
            current = current.rightChild;
        }
        return result;
    }

    // I skip subtrees left of the range and stop as soon as a start reaches toTime.
    public ArrayList<Flight> rangeSearch(int fromTime, int toTime) {
        ArrayList<Flight> result = new ArrayList<>();
        ArrayList<BSTNode> stack = new ArrayList<>();
        BSTNode current = root;
        boolean finished = false;
        while (!finished && (current != null || !stack.isEmpty())) {
            while (current != null) {
                if (current.startTime >= fromTime) {
                    stack.add(current);
                    current = current.leftChild;
                } else {
                    current = current.rightChild;
                }
            }
            if (!stack.isEmpty()) {
                current = stack.remove(stack.size() - 1);
                if (current.startTime >= toTime) {
                    finished = true;
                } else {
                    result.add(current.flight);
                    current = current.rightChild;
                }
            }
        }
        if (Trace.enabled) {
            Trace.print("BST[" + runwayName + "] range [" + TimeUtil.formatClock(fromTime) + ", "
                    + TimeUtil.formatClock(toTime) + ") -> " + result.size() + " flight(s)");
        }
        return result;
    }

    // I count the height level by level, also without recursion.
    public int height() {
        if (root == null) {
            return -1;
        }
        ArrayList<BSTNode> level = new ArrayList<>();
        level.add(root);
        int height = -1;
        while (!level.isEmpty()) {
            height++;
            ArrayList<BSTNode> nextLevel = new ArrayList<>();
            for (int i = 0; i < level.size(); i++) {
                BSTNode node = level.get(i);
                if (node.leftChild != null) {
                    nextLevel.add(node.leftChild);
                }
                if (node.rightChild != null) {
                    nextLevel.add(node.rightChild);
                }
            }
            level = nextLevel;
        }
        return height;
    }

    // I check the flights come out sorted and none of them overlap.
    public String checkInvariants() {
        ArrayList<Flight> ordered = inorder();
        if (ordered.size() != size) {
            return "size counter " + size + " but traversal found " + ordered.size();
        }
        for (int i = 1; i < ordered.size(); i++) {
            Flight previous = ordered.get(i - 1);
            Flight next = ordered.get(i);
            if (compareKeys(previous.getStartTime(), previous.getFlightId(), next.getStartTime(), next.getFlightId()) >= 0) {
                return "BST order violated between " + previous.getFlightId() + " and " + next.getFlightId();
            }
            if (previous.getEndTime() > next.getStartTime()) {
                return "overlap between " + previous.getFlightId() + " and " + next.getFlightId();
            }
        }
        return null;
    }
}
