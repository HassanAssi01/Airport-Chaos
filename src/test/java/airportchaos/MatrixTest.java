package airportchaos;

import airportchaos.matrix.MatrixOperations;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertTrue;

class MatrixTest {

    @Test
    void strassenMatchesClassicalOnOddAndEvenSizes() {
        Random random = new Random(7);
        int[] sizes = {1, 2, 3, 4, 5, 7, 8, 12, 17, 33, 40};
        for (int n : sizes) {
            int[][] a = MatrixOperations.randomMatrix(n, 9, random);
            int[][] b = MatrixOperations.randomMatrix(n, 9, random);
            int[][] expected = MatrixOperations.classicalMultiply(a, b);
            assertTrue(MatrixOperations.equal(expected, MatrixOperations.strassenMultiply(a, b, 1)), "cutoff 1, n=" + n);
            assertTrue(MatrixOperations.equal(expected, MatrixOperations.strassenMultiply(a, b)), "default cutoff, n=" + n);
        }
    }
}
