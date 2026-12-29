package irproject;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/** Runs a small, deterministic example without any dataset, model, or API key. */
public final class VectorSearchExample {
    public static void main(String[] args) {
        // Illustrative topic vectors: [audio/AI, text/search, cooking].
        // In a real system, use one consistent embedding model for documents and queries.
        VectorSearchIndex index = new VectorSearchIndex(3);
        Map<String, String> documents = new LinkedHashMap<>();

        add(index, documents, "speech-search", "Search spoken conversations using transcripts.",
                new double[] {1.0, 0.8, 0.0});
        add(index, documents, "voice-ai", "A real-time voice agent answers spoken questions.",
                new double[] {0.9, 0.2, 0.0});
        add(index, documents, "text-search", "Build an inverted index to rank text documents.",
                new double[] {0.0, 1.0, 0.0});
        add(index, documents, "cooking", "Stock a pantry with spices for curries.",
                new double[] {0.0, 0.0, 1.0});

        String query = "Find spoken conversations with AI";
        double[] queryEmbedding = {1.0, 0.8, 0.0};
        System.out.println("Query: " + query);
        int rank = 1;
        for (VectorSearchIndex.SearchResult match : index.search(queryEmbedding, 3)) {
            System.out.printf(Locale.ROOT, "%d. %s (cosine=%.4f) - %s%n",
                    rank++, match.getId(), match.getScore(), documents.get(match.getId()));
        }
    }

    private static void add(VectorSearchIndex index, Map<String, String> documents,
                            String id, String text, double[] embedding) {
        index.add(id, embedding);
        documents.put(id, text);
    }
}
