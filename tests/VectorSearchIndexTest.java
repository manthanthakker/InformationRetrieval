package irproject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

/** Dependency-free regression tests; fails with AssertionError on a mismatch. */
public final class VectorSearchIndexTest {
    public static void main(String[] args) {
        ranksAndScores();
        deterministicTies();
        handlesLimits();
        rejectsInvalidInputs();
        protectsStoredVectors();
        handlesExtremeMagnitudes();
        agreesWithBruteForce();
        System.out.println("All 7 vector search tests passed.");
    }

    private static void ranksAndScores() {
        VectorSearchIndex index = new VectorSearchIndex(2);
        index.add("opposite", new double[] {-2, 0});
        index.add("same", new double[] {3, 0});
        index.add("orthogonal", new double[] {0, 4});
        List<VectorSearchIndex.SearchResult> results = index.search(new double[] {1, 0}, 3);
        ids(results, "same", "orthogonal", "opposite");
        near(results.get(0).getScore(), 1.0);
        near(results.get(1).getScore(), 0.0);
        near(results.get(2).getScore(), -1.0);
    }

    private static void deterministicTies() {
        VectorSearchIndex index = new VectorSearchIndex(2);
        index.add("z", new double[] {1, 1});
        index.add("b", new double[] {2, 2});
        index.add("a", new double[] {5, 5});
        ids(index.search(new double[] {1, 1}, 2), "a", "b");
        ids(index.search(new double[] {1, 1}, 3), "a", "b", "z");
    }

    private static void handlesLimits() {
        VectorSearchIndex index = new VectorSearchIndex(2);
        ids(index.search(new double[] {1, 0}, 10));
        index.add("one", new double[] {1, 0});
        ids(index.search(new double[] {1, 0}, 0));
        ids(index.search(new double[] {1, 0}, 10), "one");
        check(index.size() == 1, "size");
    }

    private static void rejectsInvalidInputs() {
        invalid(() -> new VectorSearchIndex(0));
        VectorSearchIndex index = new VectorSearchIndex(2);
        invalid(() -> index.add(null, new double[] {1, 0}));
        invalid(() -> index.add(" ", new double[] {1, 0}));
        invalid(() -> index.add("null", null));
        invalid(() -> index.add("wrong", new double[] {1}));
        invalid(() -> index.add("zero", new double[] {0, 0}));
        invalid(() -> index.add("nan", new double[] {Double.NaN, 1}));
        invalid(() -> index.add("inf", new double[] {Double.POSITIVE_INFINITY, 1}));
        index.add("valid", new double[] {0, 1});
        invalid(() -> index.add("valid", new double[] {1, 1}));
        invalid(() -> index.search(null, 1));
        invalid(() -> index.search(new double[] {1}, 1));
        invalid(() -> index.search(new double[] {0, 0}, 1));
        invalid(() -> index.search(new double[] {1, Double.NaN}, 1));
        invalid(() -> index.search(new double[] {1, 0}, -1));
        check(index.size() == 1, "invalid additions changed the index");
    }

    private static void protectsStoredVectors() {
        VectorSearchIndex index = new VectorSearchIndex(2);
        double[] source = {1, 0};
        index.add("doc", source);
        source[0] = 0;
        source[1] = 1;
        List<VectorSearchIndex.SearchResult> matches = index.search(new double[] {1, 0}, 1);
        near(matches.get(0).getScore(), 1);
        try {
            matches.clear();
            throw new AssertionError("Results are mutable");
        } catch (UnsupportedOperationException expected) {
            // Result list is read-only.
        }
    }

    private static void handlesExtremeMagnitudes() {
        VectorSearchIndex index = new VectorSearchIndex(2);
        index.add("huge", new double[] {Double.MAX_VALUE, Double.MAX_VALUE});
        index.add("tiny", new double[] {Double.MIN_VALUE, Double.MIN_VALUE});
        for (VectorSearchIndex.SearchResult result : index.search(new double[] {1, 1}, 2)) {
            near(result.getScore(), 1.0);
        }
    }

    private static void agreesWithBruteForce() {
        Random random = new Random(42);
        int count = 100;
        int dimension = 7;
        VectorSearchIndex index = new VectorSearchIndex(dimension);
        List<double[]> vectors = new ArrayList<>();
        List<String> ids = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            double[] vector = randomVector(random, dimension);
            String id = String.format(java.util.Locale.ROOT, "doc-%03d", i);
            vectors.add(vector);
            ids.add(id);
            index.add(id, vector);
        }

        for (int trial = 0; trial < 20; trial++) {
            double[] query = randomVector(random, dimension);
            List<Integer> order = new ArrayList<>();
            final double[] scores = new double[count];
            for (int i = 0; i < count; i++) {
                scores[i] = cosine(query, vectors.get(i));
                order.add(i);
            }
            Collections.sort(order, Comparator.<Integer>comparingDouble(i -> scores[i])
                    .reversed().thenComparing(i -> ids.get(i)));
            for (int k : new int[] {1, 5, 17, 100, 123}) {
                List<VectorSearchIndex.SearchResult> actual = index.search(query, k);
                check(actual.size() == Math.min(k, count), "result size");
                for (int rank = 0; rank < actual.size(); rank++) {
                    int expected = order.get(rank);
                    check(ids.get(expected).equals(actual.get(rank).getId()), "rank mismatch");
                    near(actual.get(rank).getScore(), scores[expected]);
                }
            }
        }
    }

    private static double[] randomVector(Random random, int dimension) {
        double[] vector = new double[dimension];
        for (int i = 0; i < dimension; i++) {
            vector[i] = random.nextDouble() * 2.0 - 1.0;
        }
        return vector;
    }

    // Independent reference: direct, unnormalized inputs with well-scaled random values.
    private static double cosine(double[] left, double[] right) {
        double dot = 0, leftSquared = 0, rightSquared = 0;
        for (int i = 0; i < left.length; i++) {
            dot += left[i] * right[i];
            leftSquared += left[i] * left[i];
            rightSquared += right[i] * right[i];
        }
        return dot / (Math.sqrt(leftSquared) * Math.sqrt(rightSquared));
    }

    private static void ids(List<VectorSearchIndex.SearchResult> results, String... expected) {
        check(results.size() == expected.length, "wrong result count");
        for (int i = 0; i < expected.length; i++) {
            check(expected[i].equals(results.get(i).getId()), "wrong ID at rank " + i);
        }
    }

    private static void near(double actual, double expected) {
        check(Math.abs(actual - expected) < 1e-12, "expected " + expected + ", got " + actual);
    }

    private static void invalid(Runnable operation) {
        try {
            operation.run();
            throw new AssertionError("Expected IllegalArgumentException");
        } catch (IllegalArgumentException expected) {
            // Expected invalid input.
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
