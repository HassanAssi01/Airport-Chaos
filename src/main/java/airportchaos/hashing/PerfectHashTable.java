package airportchaos.hashing;

import java.util.Random;

/**
 * FKS two-level perfect hashing for the 20 crisis rule IDs.
 * Both levels use h(x) = ((a*x + b) mod p) mod size with p = 1009.
 * Level 1 has n buckets; (a, b) are chosen again until the sum of s^2 is at most 4n.
 * Level 2 gives a bucket of s keys a table of size s^2; (a, b) are chosen again until it has no collisions.
 */
public class PerfectHashTable {

    public static final int PRIME = 1009;
    public static final int EMPTY_SLOT = -1;
    public static final int[] RULE_IDS = {
            101, 107, 113, 127, 131, 149, 157, 163, 173, 181,
            193, 211, 223, 227, 239, 251, 263, 269, 277, 283
    };

    private final int keyCount;
    private final int bucketCount;
    private int levelOneA;
    private int levelOneB;
    private int levelOneAttempts;

    private int[] bucketSizes;          // s_j
    private int[] secondA;              // a_j
    private int[] secondB;              // b_j
    private int[] secondAttempts;       // tries needed for each bucket
    private int[][] secondTables;       // table of size s_j^2

    private final Random random;

    public PerfectHashTable(int[] keys, long seed) {
        checkKeys(keys);
        this.keyCount = keys.length;
        this.bucketCount = Math.max(1, keys.length);
        this.random = new Random(seed);
        build(keys);
    }

    public PerfectHashTable() {
        this(RULE_IDS, 2026L);
    }

    private void checkKeys(int[] keys) {
        for (int i = 0; i < keys.length; i++) {
            if (keys[i] < 0 || keys[i] >= PRIME) {
                throw new IllegalArgumentException("Key " + keys[i] + " must be in [0, " + PRIME + ")");
            }
            for (int j = i + 1; j < keys.length; j++) {
                if (keys[i] == keys[j]) {
                    throw new IllegalArgumentException("Duplicate key " + keys[i]);
                }
            }
        }
    }

    private static int universalHash(int a, int b, int key, int size) {
        return (int) ((((long) a * key + b) % PRIME) % size);
    }

    /** Builds both levels: choose the level-1 function, group the keys, then build each level-2 table. */
    private void build(int[] keys) {
        chooseLevelOneFunction(keys);
        int[][] bucketKeys = groupKeysByBucket(keys);
        secondA = new int[bucketCount];
        secondB = new int[bucketCount];
        secondAttempts = new int[bucketCount];
        secondTables = new int[bucketCount][];
        for (int j = 0; j < bucketCount; j++) {
            buildSecondLevelTable(j, bucketKeys[j]);
        }
    }

    /** Level 1: keep choosing random (a1, b1) until the sum of s^2 over all buckets is at most 4n. */
    private void chooseLevelOneFunction(int[] keys) {
        while (true) {
            levelOneAttempts++;
            levelOneA = 1 + random.nextInt(PRIME - 1);
            levelOneB = random.nextInt(PRIME);
            int[] counts = new int[bucketCount];
            for (int i = 0; i < keys.length; i++) {
                counts[universalHash(levelOneA, levelOneB, keys[i], bucketCount)]++;
            }
            int sumOfSquares = 0;
            for (int j = 0; j < bucketCount; j++) {
                sumOfSquares += counts[j] * counts[j];
            }
            if (sumOfSquares <= 4 * keyCount) {
                bucketSizes = counts;   // s_j for every bucket j
                return;
            }
        }
    }

    /** Puts every key into the row of its level-1 bucket (a plain 2D array, row j has s_j keys). */
    private int[][] groupKeysByBucket(int[] keys) {
        int[][] bucketKeys = new int[bucketCount][];
        int[] filled = new int[bucketCount];
        for (int j = 0; j < bucketCount; j++) {
            bucketKeys[j] = new int[bucketSizes[j]];
        }
        for (int i = 0; i < keys.length; i++) {
            int j = universalHash(levelOneA, levelOneB, keys[i], bucketCount);
            bucketKeys[j][filled[j]] = keys[i];
            filled[j]++;
        }
        return bucketKeys;
    }

    /** Level 2 for bucket j: a table of size s^2; keep choosing random (a_j, b_j) until no two keys collide. */
    private void buildSecondLevelTable(int j, int[] keysInBucket) {
        int s = keysInBucket.length;
        if (s == 0) {
            secondTables[j] = new int[0];
            return;
        }
        int tableSize = s * s;
        boolean collisionFree = false;
        while (!collisionFree) {
            secondAttempts[j]++;
            secondA[j] = 1 + random.nextInt(PRIME - 1);
            secondB[j] = random.nextInt(PRIME);
            int[] table = new int[tableSize];
            for (int t = 0; t < tableSize; t++) {
                table[t] = EMPTY_SLOT;
            }
            collisionFree = true;
            for (int i = 0; i < s; i++) {
                int slot = universalHash(secondA[j], secondB[j], keysInBucket[i], tableSize);
                if (table[slot] != EMPTY_SLOT) {
                    collisionFree = false;   // collision -> try new parameters
                    break;
                }
                table[slot] = keysInBucket[i];
            }
            if (collisionFree) {
                secondTables[j] = table;
            }
        }
    }

    /** O(1) worst-case membership test. */
    public boolean contains(int key) {
        if (key < 0) {
            return false;
        }
        int bucket = universalHash(levelOneA, levelOneB, key, bucketCount);
        int s = bucketSizes[bucket];
        if (s == 0) {
            return false;
        }
        int slot = universalHash(secondA[bucket], secondB[bucket], key, s * s);
        return secondTables[bucket][slot] == key;
    }

    /** Shows the path of a lookup, e.g. "101 -> bucket 14 -> slot 1 -> PRESENT". */
    public String explainLookup(int key) {
        String answer = "ABSENT";
        if (contains(key)) {
            answer = "PRESENT";
        }
        if (key < 0) {
            return key + " -> ABSENT (negative)";
        }
        int bucket = universalHash(levelOneA, levelOneB, key, bucketCount);
        int s = bucketSizes[bucket];
        if (s == 0) {
            return key + " -> bucket " + bucket + " (empty) -> " + answer;
        }
        int slot = universalHash(secondA[bucket], secondB[bucket], key, s * s);
        return key + " -> bucket " + bucket + " -> slot " + slot + " -> " + answer;
    }

    /** Total number of level-2 slots = sum of s^2. */
    public int getSecondLevelSlots() {
        int total = 0;
        for (int j = 0; j < bucketCount; j++) {
            total += bucketSizes[j] * bucketSizes[j];
        }
        return total;
    }

    /** Level-1 parameters, every non-empty bucket with its level-2 table, and the storage used. */
    public String getReport() {
        String text = "FKS perfect hashing: n = " + keyCount + " keys, p = " + PRIME + "\n";
        text += "Level 1: " + bucketCount + " buckets, a = " + levelOneA + ", b = " + levelOneB
                + " (found after " + levelOneAttempts + " tries)\n";
        for (int j = 0; j < bucketCount; j++) {
            int s = bucketSizes[j];
            if (s == 0) {
                continue;
            }
            String slots = "";
            for (int t = 0; t < secondTables[j].length; t++) {
                if (secondTables[j][t] == EMPTY_SLOT) {
                    slots += "_ ";
                } else {
                    slots += secondTables[j][t] + " ";
                }
            }
            text += "  bucket " + j + ": " + s + " key(s), table size " + (s * s)
                    + ", " + secondAttempts[j] + " tries -> " + slots.trim() + "\n";
        }
        int levelTwoSlots = getSecondLevelSlots();
        text += "Storage: " + bucketCount + " level-1 buckets + " + levelTwoSlots + " level-2 slots = "
                + (bucketCount + levelTwoSlots) + " slots (sum of s^2 = " + levelTwoSlots + " <= 4n = " + (4 * keyCount) + ")";
        return text;
    }
}
