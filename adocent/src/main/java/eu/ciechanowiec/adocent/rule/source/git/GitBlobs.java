package eu.ciechanowiec.adocent.rule.source.git;

import eu.ciechanowiec.adocent.host.BlobBatch;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.io.IOException;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Binary, length-delimited cat-file output for one bounded group of paths.
 */
final class GitBlobs {

    private final BlobBatch batch;

    GitBlobs(byte[] output) {
        this.batch = new BlobBatch(output);
    }

    Map<String, GitBytes> compared(ProjectRepository repository, Map<String, String> blobs) throws IOException {
        List<Map.Entry<String, String>> asked = List.copyOf(blobs.entrySet());
        List<byte[]> contents = this.batch.contents(asked.stream().map(Map.Entry::getValue).toList());
        Map<String, GitBytes> comparisons = new HashMap<>();
        for (int index = 0; index < asked.size(); index++) {
            String path = asked.get(index).getKey();
            Path file = repository.required(repository.root().resolve(path)).value();
            comparisons.put(path, GitBytes.of(file, contents.get(index)));
        }
        return Map.copyOf(comparisons);
    }
}
