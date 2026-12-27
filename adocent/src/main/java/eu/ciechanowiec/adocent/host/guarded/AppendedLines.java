package eu.ciechanowiec.adocent.host.guarded;

import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.host.synchronization.StagedWrite;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Lines added after everything a project file already holds, so that they decide over the lines above.
 *
 * <p>The bytes the file holds stay as they are, whatever encoding the project wrote them in.
 *
 * @param lines the lines, the heading that explains them included
 */
public record AppendedLines(List<String> lines) {

    private static final String BREAK = "\n";

    /**
     * Copies the lines so that the addition cannot change under its holder.
     */
    public AppendedLines {
        lines = List.copyOf(lines);
    }

    @Override
    public List<String> lines() {
        return List.copyOf(this.lines);
    }

    /**
     * Adds the lines to a file, with a blank line before them unless the file is empty or missing.
     *
     * @param repository the repository the file belongs to
     * @param file       the file, which is created when it is missing
     * @param name       how a failure names the file
     */
    public void addedTo(ProjectRepository repository, SafePath file, String name) {
        byte[] existing = read(file, name);
        byte[] added = this.lines().stream().collect(Collectors.joining(BREAK, separator(existing), BREAK))
            .getBytes(StandardCharsets.UTF_8);
        byte[] whole = Arrays.copyOf(existing, existing.length + added.length);
        System.arraycopy(added, 0, whole, existing.length, added.length);
        new StagedWrite(repository, file).written(whole, name);
    }

    private static String separator(byte[] existing) {
        if (existing.length == 0) {
            return "";
        }
        return existing[existing.length - 1] == '\n' ? BREAK : BREAK + BREAK;
    }

    private static byte[] read(SafePath file, String name) {
        try {
            return Files.exists(file.value()) ? Files.readAllBytes(file.value()) : new byte[0];
        } catch (IOException exception) {
            throw new UncheckedIOException("Reading %s failed".formatted(name), exception);
        }
    }
}
