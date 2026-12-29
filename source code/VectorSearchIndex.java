package irproject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

/**
 * An in-memory, exact cosine-similarity index for fixed-dimensional dense vectors.
 * Retrieval uses only Java's standard library, not Lucene or a vector database.
 * The caller supplies embeddings; this class does not train an embedding model.
 */
public final class VectorSearchIndex {
    private final int dimension;
    private final Map<String, double[]> vectors = new LinkedHashMap<>();

    // Highest similarity first; document ID is a deterministic tie-breaker.
    private static final Comparator<SearchResult> BEST_FIRST =
            Comparator.comparingDouble(SearchResult::getScore).reversed()
                    .thenComparing(SearchResult::getId);

    public VectorSearchIndex(int dimension) {
        if (dimension <= 0) {
            throw new IllegalArgumentException("dimension must be positive");
        }
        this.dimension = dimension;
    }

    public int size() {
        return vectors.size();
    }

    /**
     * Adds a document and its embedding. The vector is normalized and copied,
     * so later caller changes cannot affect the index.
     */
    public void add(String id, double[] vector) {
        if (id == null || id.trim().isEmpty()) {
            throw new IllegalArgumentException("document ID must not be blank");
        }
        if (vectors.containsKey(id)) {
            throw new IllegalArgumentException("duplicate document ID: " + id);
        }
        vectors.put(id, unitVector(vector));
    }

    /**
     * Finds the k most similar documents by exhaustive scoring with a bounded
     * min-heap. Returns at most k results, sorted best-first; ties use ID order.
     * k = 0 returns an empty list; k larger than the index returns all documents.
     */
    public List<SearchResult> search(double[] query, int k) {
        if (k < 0) {
            throw new IllegalArgumentException("k must be non-negative");
        }
        double[] normalizedQuery = unitVector(query);
        int limit = Math.min(k, vectors.size());
        if (limit == 0) {
            return Collections.emptyList();
        }

        // Reverse the desired ranking so the worst retained match is at the root.
        PriorityQueue<SearchResult> heap = new PriorityQueue<>(limit, BEST_FIRST.reversed());
        for (Map.Entry<String, double[]> entry : vectors.entrySet()) {
            double similarity = 0.0;
            for (int i = 0; i < dimension; i++) {
                similarity += normalizedQuery[i] * entry.getValue()[i];
            }
            // Floating-point roundoff can put a cosine infinitesimally outside [-1, 1].
            similarity = Math.max(-1.0, Math.min(1.0, similarity));
            if (similarity == 0.0) {
                similarity = 0.0; // Treat negative zero as a tie with positive zero.
            }
            SearchResult candidate = new SearchResult(entry.getKey(), similarity);

            if (heap.size() < limit) {
                heap.add(candidate);
            } else if (BEST_FIRST.compare(candidate, heap.peek()) < 0) {
                heap.poll();
                heap.add(candidate);
            }
        }

        List<SearchResult> result = new ArrayList<>(heap);
        result.sort(BEST_FIRST);
        return Collections.unmodifiableList(result);
    }

    private double[] unitVector(double[] vector) {
        if (vector == null || vector.length != dimension) {
            throw new IllegalArgumentException("expected vector dimension " + dimension);
        }
        double maxAbs = 0.0;
        for (double component : vector) {
            if (!Double.isFinite(component)) {
                throw new IllegalArgumentException("vector must contain finite numbers");
            }
            maxAbs = Math.max(maxAbs, Math.abs(component));
        }
        if (maxAbs == 0.0) {
            throw new IllegalArgumentException("cosine similarity is undefined for zero vectors");
        }

        // Scale before squaring to avoid overflow/underflow for very large/small inputs.
        double[] normalized = new double[dimension];
        double squaredNorm = 0.0;
        for (int i = 0; i < dimension; i++) {
            normalized[i] = vector[i] / maxAbs;
            squaredNorm += normalized[i] * normalized[i];
        }
        double norm = Math.sqrt(squaredNorm);
        for (int i = 0; i < dimension; i++) {
            normalized[i] /= norm;
        }
        return normalized;
    }

    public static final class SearchResult {
        private final String id;
        private final double score;

        private SearchResult(String id, double score) {
            this.id = id;
            this.score = score;
        }

        public String getId() {
            return id;
        }

        /** Cosine similarity, from -1 (opposite) to 1 (same direction). */
        public double getScore() {
            return score;
        }
    }
}
