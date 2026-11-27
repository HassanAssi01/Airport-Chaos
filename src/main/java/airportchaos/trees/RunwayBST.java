package airportchaos.trees;

import airportchaos.model.Flight;
import airportchaos.util.TimeUtil;
import airportchaos.util.Trace;

import java.util.ArrayList;

/**
 * Unbalanced BST of the active flights on one runway, keyed by (startTime, flightId).
 *
 * The intervals [start, end) in one tree never overlap, so a new interval [s, e) can only
 * clash with the predecessor (if pred.end > s) or the successor (if succ.start < e).
 * That check costs O(h): O(log n) for random input, O(n) when keys arrive in sorted order.
 * Loops are used instead of recursion so a very tall tree cannot overflow the stack.
 */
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

    /** Numeric part of the name, used to list runways in natural order (R2 before R10). */
    public int getRunwayNumber() {
        return Integer.parseInt(runwayName.substring(1));
    }

    /** Compares key (startA, idA) with key (startB, idB): negative, zero or positive. */
    public static int compareKeys(int startA, String idA, int startB, String idB) {
        if (startA < startB) {
            return -1;
        }
        if (startA > startB) {
            return 1;
        }
        return idA.compareTo(idB);
    }

    /** Short text for a node, used by TRACE, e.g. "B610505@09:00". */
    private static String describe(BSTNode node) {
        return node.flightId + "@" + TimeUtil.formatClock(node.startTime);
    }

    // insert

    /** Inserts the flight by its current start time. Returns false if the key already exists. */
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
        BSTNode current = root;
        while (true) {
            int cmp = compareKeys(newNode.startTime, newNode.flightId, current.startTime, current.flightId);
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

    // search

    /** Returns the node with exactly this key, or null. */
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

    // delete

    /** Deletes the node with this key (leaf, one child or two children). */
    public boolean delete(int startTime, String flightId) {
        // find the node and remember its parent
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

        if (current.leftChild != null && current.rightChild != null) {
            deleteNodeWithTwoChildren(current);
        } else {
            deleteNodeWithAtMostOneChild(current, parent);
        }
        size--;
        return true;
    }

    /** Cases 1 and 2: the node is replaced by its only child (or by null if it is a leaf). */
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

    /** Case 3: copy the in-order successor into the node, then unlink the successor. */
    private void deleteNodeWithTwoChildren(BSTNode node) {
        // the successor is the smallest node of the right subtree (go right once, then left as far as possible)
        BSTNode successorParent = node;
        BSTNode successor = node.rightChild;
        while (successor.leftChild != null) {
            successorParent = successor;
            successor = successor.leftChild;
        }
        if (Trace.enabled) {
            Trace.print("BST[" + runwayName + "] delete " + describe(node)
                    + ": two children, replace with successor " + describe(successor));
        }
        // copy the successor's data into this node
        node.startTime = successor.startTime;
        node.flightId = successor.flightId;
        node.endTime = successor.endTime;
        node.flight = successor.flight;
        // unlink the successor (it has no left child, at most a right child)
        if (successorParent == node) {
            successorParent.rightChild = successor.rightChild;
        } else {
            successorParent.leftChild = successor.rightChild;
        }
    }

    // predecessor / successor

    /** Node with the largest key strictly smaller than (startTime, flightId); the key need not exist. */
    public BSTNode predecessor(int startTime, String flightId) {
        BSTNode current = root;
        BSTNode candidate = null;
        while (current != null) {
            if (compareKeys(current.startTime, current.flightId, startTime, flightId) < 0) {
                candidate = current;              // smaller: a possible answer, look for a larger one
                current = current.rightChild;
            } else {
                current = current.leftChild;
            }
        }
        return candidate;
    }

    /** Node with the smallest key strictly greater than (startTime, flightId); the key need not exist. */
    public BSTNode successor(int startTime, String flightId) {
        BSTNode current = root;
        BSTNode candidate = null;
        while (current != null) {
            if (compareKeys(current.startTime, current.flightId, startTime, flightId) > 0) {
                candidate = current;              // larger: a possible answer, look for a smaller one
                current = current.leftChild;
            } else {
                current = current.rightChild;
            }
        }
        return candidate;
    }

    /**
     * {predecessor, successor} of start time s: the flight starting just before s and the first
     * flight starting at or after s. "" is smaller than any ID, so key (s, "") lies between them.
     */
    public BSTNode[] neighbors(int startTime) {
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

    /**
     * O(h) conflict check using only the predecessor and successor.
     * Intervals are half-open: a flight ending at 09:20 does not conflict with one starting at 09:20.
     */
    public boolean hasConflict(int startTime, int endTime) {
        BSTNode[] around = neighbors(startTime);
        BSTNode before = around[0];
        BSTNode after = around[1];
        boolean conflictBefore = before != null && before.endTime > startTime;
        boolean conflictAfter = after != null && after.startTime < endTime;
        return conflictBefore || conflictAfter;
    }

    /** All flights overlapping [startTime, endTime): the predecessor if it runs past startTime, plus flights starting inside. */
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

    // traversals

    /** In-order traversal with an explicit stack (gives the flights in key order). */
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

    /**
     * Flights whose start time is in [fromTime, toTime), in order. Skips subtrees that start too early
     * and stops at the first node that starts too late, so the cost is O(h + k).
     */
    public ArrayList<Flight> rangeSearch(int fromTime, int toTime) {
        ArrayList<Flight> result = new ArrayList<>();
        ArrayList<BSTNode> stack = new ArrayList<>();
        BSTNode current = root;
        boolean finished = false;
        while (!finished && (current != null || !stack.isEmpty())) {
            while (current != null) {
                if (current.startTime >= fromTime) {
                    stack.add(current);                   // may be in range: visit later
                    current = current.leftChild;
                } else {
                    current = current.rightChild;         // too early: skip it and its left subtree
                }
            }
            if (!stack.isEmpty()) {
                current = stack.remove(stack.size() - 1);
                if (current.startTime >= toTime) {
                    finished = true;                      // everything after this is later still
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

    /** Height in edges (empty tree = -1), computed level by level. */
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

    /** Checks the BST order and the non-overlap invariant. Returns an error message, or null if all is fine. */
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
