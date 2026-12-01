package airportchaos.analysis;

public class MaxSubarray {
    // I use one tie rule everywhere: larger sum, then shorter range, then earlier start.
    public static boolean isBetter(SubarrayResult candidate, SubarrayResult best) {
        if (best == null) {
            return true;
        }
        if (candidate.getSum() != best.getSum()) {
            return candidate.getSum() > best.getSum();
        }
        if (candidate.getLength() != best.getLength()) {
            return candidate.getLength() < best.getLength();
        }
        return candidate.getLeft() < best.getLeft();
    }

    public static SubarrayResult findMaxSubarray(int[] values) {
        if (values == null || values.length == 0) {
            throw new IllegalArgumentException("array must not be empty");
        }
        return findMaxSubarray(values, 0, values.length - 1);
    }

    private static SubarrayResult findMaxSubarray(int[] values, int low, int high) {
        // Base case: I return a single bucket as its own best range.
        if (low == high) {
            return new SubarrayResult(low, high, values[low]);
        }
        // I split in half: the best range is left, right, or crossing the middle, giving O(n log n).
        int middle = (low + high) / 2;
        SubarrayResult leftBest = findMaxSubarray(values, low, middle);
        SubarrayResult rightBest = findMaxSubarray(values, middle + 1, high);
        SubarrayResult crossBest = findMaxCrossing(values, low, middle, high);

        SubarrayResult best = leftBest;
        if (isBetter(rightBest, best)) {
            best = rightBest;
        }
        if (isBetter(crossBest, best)) {
            best = crossBest;
        }
        return best;
    }

    // I grow outwards from the middle in both directions: O(n).
    private static SubarrayResult findMaxCrossing(int[] values, int low, int middle, int high) {
        long leftSum = Long.MIN_VALUE;
        long runningSum = 0;
        int maxLeft = middle;
        for (int i = middle; i >= low; i--) {
            runningSum += values[i];
            if (runningSum > leftSum) {
                leftSum = runningSum;
                maxLeft = i;
            }
        }
        long rightSum = Long.MIN_VALUE;
        runningSum = 0;
        int maxRight = middle + 1;
        for (int j = middle + 1; j <= high; j++) {
            runningSum += values[j];
            if (runningSum > rightSum) {
                rightSum = runningSum;
                maxRight = j;
            }
        }
        return new SubarrayResult(maxLeft, maxRight, leftSum + rightSum);
    }

    // I try every (left, right) pair as an O(n^2) reference.
    public static SubarrayResult bruteForce(int[] values) {
        if (values == null || values.length == 0) {
            throw new IllegalArgumentException("array must not be empty");
        }
        SubarrayResult best = null;
        for (int left = 0; left < values.length; left++) {
            long sum = 0;
            for (int right = left; right < values.length; right++) {
                sum += values[right];
                SubarrayResult candidate = new SubarrayResult(left, right, sum);
                if (isBetter(candidate, best)) {
                    best = candidate;
                }
            }
        }
        return best;
    }
}
