# SearchEngine
Web Application fetching real time news by crawling the top news websites. 
An overview of the architecture / Process is as follows: 
![alt text](https://github.com/manthanthakker/NewsEngine/blob/master/Red%20Blue%20Simple%20Stripes%20Flowchart.png)

![image](https://user-images.githubusercontent.com/19961100/185777585-52b9f872-5a9b-4efd-a7af-ebd47f5a6de5.png)
![image](https://user-images.githubusercontent.com/19961100/185777598-f602e4e2-b5a7-42aa-9b7e-b7c2aa01528e.png)


## Information Retrieval & Search Engine
The above techniques are explained as follows, including TF-IDF, Cosine Distance, Lucene, BM25 Algorithm, BM25+StopWords, BM25+PseudoRelevance feedback, and BM25+StopWords+PseudoRelevance feedback.

### TF-IDF
TF-IDF, or Term Frequency–Inverse Document Frequency, is a numerical statistic used to measure the importance of a word in a document or corpus. It is calculated as the product of two terms—the term frequency and the inverse document frequency. The term frequency is the number of times a word appears in a document, and the inverse document frequency is the number of documents in the corpus divided by the number of documents containing the word. The higher the TF-IDF value, the more important the word is in the document.

### Cosine Distance
Cosine distance is a measurement of similarity between two vectors. It is calculated as the cosine of the angle between the two vectors, and ranges from 0 (no similarity) to 1 (exact match). It is commonly used to measure the similarity between documents.

### Lucene
Lucene is an open-source search engine library written in Java. It enables users to quickly and efficiently search large volumes of text. It is used in many popular search engines, including Elasticsearch and Apache Solr.

### BM25 Algorithm
The BM25 algorithm is a ranking function used in information retrieval. It is used to rank documents based on their relevance to a given query. The BM25 algorithm uses several parameters, including a document's term frequency, inverse document frequency, and the length of the query.

### BM25+StopWords
BM25+StopWords is an extension of the BM25 algorithm that takes into account the words in the query that are considered "stop words". Stop words are words that are common and are not likely to be relevant to the query. By taking stop words into account, the BM25+StopWords algorithm can more accurately rank documents for a given query.

### BM25+PseudoRelevance feedback
PseudoRelevance feedback is a technique used in information retrieval to improve the accuracy of a search query by taking into account the relevance of documents that are already retrieved. BM25+PseudoRelevance

## Dense vector search from scratch

This standalone Java implementation complements the earlier lexical retrieval engines
(TF-IDF, BM25, and Lucene). It accepts dense document and query embeddings and
performs **exact top-k cosine similarity search** with no external dependencies,
embedding API key, or vector database.

- [VectorSearchIndex.java](source%20code/VectorSearchIndex.java): index and retrieval.
- [VectorSearchExample.java](source%20code/VectorSearchExample.java): an offline example.
- [VectorSearchIndexTest.java](tests/VectorSearchIndexTest.java): regression tests.

### How it works

1. Represent each document with a fixed-length numerical embedding.
2. Store a normalized copy of each embedding (unit L2 norm).
3. Normalize the query using the same procedure.
4. Compute the dot product with every stored vector. For unit vectors, the dot
   product is cosine similarity: `cos(q, v) = (q · v) / (||q||₂ ||v||₂)`.
   Higher scores are better, ranging from -1 (opposite directions) to 1
   (identical directions); 0 marks perpendicular directions.
5. Maintain a heap with at most k results, then return them best-first.
   Equal computed scores are ordered by document ID.

For N documents of dimension d and K = min(k, N), indexing takes O(Nd)
time and memory. For K > 0, query time is O(Nd + N log(K + 1)) and extra memory
is O(d + K). With an empty result limit, search only validates and normalizes
the query in O(d). This flat index is a useful exact baseline, not an
approximate nearest-neighbor (ANN) index such as HNSW.

### Run the example and tests

From the repository root, using a JDK (Java 8 or later):

```sh
mkdir -p build
javac -d build "source code/VectorSearchIndex.java" "source code/VectorSearchExample.java" tests/VectorSearchIndexTest.java
java -cp build irproject.VectorSearchExample
java -cp build irproject.VectorSearchIndexTest
```

Expected example output:

```text
Query: Find spoken conversations with AI
1. speech-search (cosine=1.0000) - Search spoken conversations using transcripts.
2. voice-ai (cosine=0.8978) - A real-time voice agent answers spoken questions.
3. text-search (cosine=0.6247) - Build an inverted index to rank text documents.
```

The example intentionally uses hand-authored, three-dimensional topic vectors
(audio/AI, text/search, cooking) to demonstrate the retrieval math, not a
trained text embedding model.

### Plug in real embeddings

Generate all document and query vectors using the same embedding model, output
dimension, and applicable document/query encoding settings. Convert them to
`double[]` and call the same index:

```java
VectorSearchIndex index = new VectorSearchIndex(documentEmbedding.length);
index.add("document-1", documentEmbedding);
List<VectorSearchIndex.SearchResult> results = index.search(queryEmbedding, 5);
```

The index rejects null, zero, non-finite, or wrong-dimensional vectors, blank
or duplicate document IDs, and negative k. It returns an empty list for k = 0
or an empty index, and at most N results if k > N. Result lists are read-only,
and additions defensively copy their input vectors. The index is in-memory and
not thread-safe; use external synchronization if concurrent writes are required.
