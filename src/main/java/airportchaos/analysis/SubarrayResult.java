package airportchaos.analysis;

/** A range [left, right] and its sum. */
public class SubarrayResult {

    private int left;
    private int right;
    private long sum;

    public SubarrayResult(int left, int right, long sum) {
        this.left = left;
        this.right = right;
        this.sum = sum;
    }

    public int getLeft() { return left; }
    public int getRight() { return right; }
    public long getSum() { return sum; }

    public int getLength() {
        return right - left + 1;
    }

    /** True if both results describe exactly the same range and sum. */
    public boolean sameAs(SubarrayResult other) {
        return left == other.left && right == other.right && sum == other.sum;
    }

    @Override
    public String toString() {
        return "[" + left + ", " + right + "] sum=" + sum;
    }
}
