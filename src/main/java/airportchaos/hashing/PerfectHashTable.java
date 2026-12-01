package airportchaos.hashing;

import java.util.Random;

// I build a two-level perfect hash table for a fixed set of keys: every lookup is O(1), with no collisions.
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

    private int[] bucketSizes;
    private int[] secondA;
    private int[] secondB;
    private int[] secondAttempts;
    private int[][] secondTables;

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
            // I retry level 1 until the buckets are spread evenly enough (sum of sizes squared <= 4n), so memory stays O(n).
            if (sumOfSquares <= 4 * keyCount) {
                bucketSizes = counts;
                return;
            }
        }
    }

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

    private void buildSecondLevelTable(int j, int[] keysInBucket) {
        int s = keysInBucket.length;
        if (s == 0) {
            secondTables[j] = new int[0];
            return;
        }
        // I give each bucket s^2 slots, so a random hash is collision-free with probability >= 1/2.
        int tableSize = s * s;
        boolean collisionFree = false;
        // I redraw a and b until this bucket has no collisions.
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
                    collisionFree = false;
                    break;
                }
                table[slot] = keysInBucket[i];
            }
            if (collisionFree) {
                secondTables[j] = table;
            }
        }
    }

    public boolean contains(int key) {
        if (key < 0) {
            return false;
        }
        // I hash twice: once for the bucket, once for the slot inside it.
        int bucket = universalHash(levelOneA, levelOneB, key, bucketCount);
        int s = bucketSizes[bucket];
        if (s == 0) {
            return false;
        }
        int slot = universalHash(secondA[bucket], secondB[bucket], key, s * s);
        return secondTables[bucket][slot] == key;
    }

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

    public int getSecondLevelSlots() {
        int total = 0;
        for (int j = 0; j < bucketCount; j++) {
            total += bucketSizes[j] * bucketSizes[j];
        }
        return total;
    }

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
