package airportchaos.matrix;

import java.util.Random;

/**
 * Classical O(n^3) multiplication and Strassen's algorithm (7 products).
 * Strassen pads the matrices with zeros to a power of two and crops the result.
 * Blocks of size <= STRASSEN_CUTOFF (32) are multiplied with the classical method.
 */
public class MatrixOperations {

    public static final int STRASSEN_CUTOFF = 32;

    /** Textbook O(n^3) multiplication: C[i][j] = sum over k of A[i][k] * B[k][j]. */
    public static int[][] classicalMultiply(int[][] a, int[][] b) {
        checkSquare(a, b);
        int n = a.length;
        int[][] result = new int[n][n];
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                int sum = 0;
                for (int k = 0; k < n; k++) {
                    sum += a[i][k] * b[k][j];
                }
                result[i][j] = sum;
            }
        }
        return result;
    }

    public static int[][] strassenMultiply(int[][] a, int[][] b) {
        return strassenMultiply(a, b, STRASSEN_CUTOFF);
    }

    /** Pads to a power of two, runs the recursion, and crops the result. */
    public static int[][] strassenMultiply(int[][] a, int[][] b, int cutoff) {
        checkSquare(a, b);
        int n = a.length;
        if (n == 0) {
            return new int[0][0];
        }
        int paddedSize = nextPowerOfTwo(n);
        int[][] paddedA = pad(a, paddedSize);
        int[][] paddedB = pad(b, paddedSize);
        int[][] paddedResult = strassenRecursive(paddedA, paddedB, Math.max(1, cutoff));
        return crop(paddedResult, n);
    }

    private static int[][] strassenRecursive(int[][] a, int[][] b, int cutoff) {
        int n = a.length;
        if (n <= cutoff) {
            return classicalMultiply(a, b);
        }
        int half = n / 2;
        int[][] a11 = subMatrix(a, 0, 0, half);
        int[][] a12 = subMatrix(a, 0, half, half);
        int[][] a21 = subMatrix(a, half, 0, half);
        int[][] a22 = subMatrix(a, half, half, half);
        int[][] b11 = subMatrix(b, 0, 0, half);
        int[][] b12 = subMatrix(b, 0, half, half);
        int[][] b21 = subMatrix(b, half, 0, half);
        int[][] b22 = subMatrix(b, half, half, half);

        // the seven Strassen products
        int[][] m1 = strassenRecursive(add(a11, a22), add(b11, b22), cutoff);
        int[][] m2 = strassenRecursive(add(a21, a22), b11, cutoff);
        int[][] m3 = strassenRecursive(a11, subtract(b12, b22), cutoff);
        int[][] m4 = strassenRecursive(a22, subtract(b21, b11), cutoff);
        int[][] m5 = strassenRecursive(add(a11, a12), b22, cutoff);
        int[][] m6 = strassenRecursive(subtract(a21, a11), add(b11, b12), cutoff);
        int[][] m7 = strassenRecursive(subtract(a12, a22), add(b21, b22), cutoff);

        // C11 = M1 + M4 - M5 + M7, C12 = M3 + M5, C21 = M2 + M4, C22 = M1 - M2 + M3 + M6
        int[][] c11 = add(subtract(add(m1, m4), m5), m7);
        int[][] c12 = add(m3, m5);
        int[][] c21 = add(m2, m4);
        int[][] c22 = add(add(subtract(m1, m2), m3), m6);

        int[][] result = new int[n][n];
        copyInto(result, c11, 0, 0);
        copyInto(result, c12, 0, half);
        copyInto(result, c21, half, 0);
        copyInto(result, c22, half, half);
        return result;
    }

    // helpers

    public static int nextPowerOfTwo(int n) {
        int power = 1;
        while (power < n) {
            power *= 2;
        }
        return power;
    }

    /** Copies the matrix into the top-left corner of a size x size zero matrix. */
    public static int[][] pad(int[][] matrix, int size) {
        int[][] result = new int[size][size];
        for (int i = 0; i < matrix.length; i++) {
            for (int j = 0; j < matrix.length; j++) {
                result[i][j] = matrix[i][j];
            }
        }
        return result;
    }

    /** Keeps only the top-left size x size block. */
    public static int[][] crop(int[][] matrix, int size) {
        int[][] result = new int[size][size];
        for (int i = 0; i < size; i++) {
            for (int j = 0; j < size; j++) {
                result[i][j] = matrix[i][j];
            }
        }
        return result;
    }

    private static int[][] subMatrix(int[][] matrix, int row, int col, int size) {
        int[][] result = new int[size][size];
        for (int i = 0; i < size; i++) {
            for (int j = 0; j < size; j++) {
                result[i][j] = matrix[row + i][col + j];
            }
        }
        return result;
    }

    private static void copyInto(int[][] target, int[][] block, int row, int col) {
        for (int i = 0; i < block.length; i++) {
            for (int j = 0; j < block.length; j++) {
                target[row + i][col + j] = block[i][j];
            }
        }
    }

    private static int[][] add(int[][] x, int[][] y) {
        int n = x.length;
        int[][] result = new int[n][n];
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                result[i][j] = x[i][j] + y[i][j];
            }
        }
        return result;
    }

    private static int[][] subtract(int[][] x, int[][] y) {
        int n = x.length;
        int[][] result = new int[n][n];
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                result[i][j] = x[i][j] - y[i][j];
            }
        }
        return result;
    }

    private static void checkSquare(int[][] a, int[][] b) {
        if (a.length != b.length) {
            throw new IllegalArgumentException("matrices must have the same size");
        }
        for (int i = 0; i < a.length; i++) {
            if (a[i].length != a.length || b[i].length != b.length) {
                throw new IllegalArgumentException("matrices must be square");
            }
        }
    }

    public static boolean equal(int[][] x, int[][] y) {
        if (x.length != y.length) {
            return false;
        }
        for (int i = 0; i < x.length; i++) {
            for (int j = 0; j < x.length; j++) {
                if (x[i][j] != y[i][j]) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Checks Strassen against the classical method on random matrices of odd and even sizes. */
    public static String randomCorrectnessReport() {
        int[] sizes = {1, 2, 3, 4, 5, 7, 8, 12, 17};
        Random random = new Random(7);
        String text = "Strassen vs classical on random matrices (odd and even sizes, cutoff 1 and cutoff "
                + STRASSEN_CUTOFF + "):\n ";
        boolean allEqual = true;
        for (int i = 0; i < sizes.length; i++) {
            int n = sizes[i];
            int[][] a = randomMatrix(n, 9, random);
            int[][] b = randomMatrix(n, 9, random);
            int[][] expected = classicalMultiply(a, b);
            boolean equalFull = equal(expected, strassenMultiply(a, b, 1));
            boolean equalDefault = equal(expected, strassenMultiply(a, b));
            String result = "OK";
            if (!equalFull || !equalDefault) {
                result = "MISMATCH";
                allEqual = false;
            }
            text += " N=" + n + " (padded to " + nextPowerOfTwo(n) + ") " + result + ";";
        }
        if (allEqual) {
            text += "\n  -> all products IDENTICAL";
        } else {
            text += "\n  -> SOME PRODUCTS DIFFER";
        }
        return text;
    }

    /** Deterministic random matrix with entries 0..maxValue. */
    public static int[][] randomMatrix(int n, int maxValue, Random random) {
        int[][] result = new int[n][n];
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                result[i][j] = random.nextInt(maxValue + 1);
            }
        }
        return result;
    }
}
