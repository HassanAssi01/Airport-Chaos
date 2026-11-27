package airportchaos;

import airportchaos.analysis.MaxSubarray;
import airportchaos.analysis.SubarrayResult;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertTrue;

class AnalysisTest {

    @Test
    void divideAndConquerMatchesBruteForceOnRandomArrays() {
        Random random = new Random(310);
        for (int trial = 0; trial < 300; trial++) {
            int n = 1 + random.nextInt(60);
            int[] values = new int[n];
            for (int i = 0; i < n; i++) {
                // mostly small non-negative counts (like disruption loads) with some negatives and zeros
                if (random.nextInt(10) < 7) {
                    values[i] = random.nextInt(4);
                } else {
                    values[i] = -random.nextInt(5);
                }
            }
            SubarrayResult dc = MaxSubarray.findMaxSubarray(values);
            SubarrayResult brute = MaxSubarray.bruteForce(values);
            assertTrue(dc.sameAs(brute), "trial " + trial + ": " + dc + " vs " + brute);
        }
    }
}
