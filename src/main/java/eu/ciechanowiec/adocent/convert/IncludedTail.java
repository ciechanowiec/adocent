package eu.ciechanowiec.adocent.convert;

import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.SafePath;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.asciidoctor.ast.Block;
import org.asciidoctor.ast.StructuralNode;

/**
 * Where the last block of an included file really starts.
 *
 * <p>The converter reports the last block of an included file at the include directive that pulled
 * the file in, because it has left the file by the time it records where the block began. A block
 * reported at a line holding a directive is therefore that last block, and since nothing follows it
 * in the included file, it ends at the last line there that isn't blank. A block whose lines the
 * converter holds starts as many lines above that as it holds.
 *
 * <p>A directive whose target the converter reads differently than the file stands, one selecting
 * tagged regions or lines, or one naming its target through an attribute, is left as reported,
 * because the place the block came from can't be worked out from the file alone.
 *
 * <p>The lines of every file read are kept for the length of one rendering, because many blocks are
 * reported in the same few files.
 */
final class IncludedTail {

    private static final Pattern DIRECTIVE = Pattern.compile("^include::([^\\[\\]{}]+)\\[([^]]*)]\\s*$");

    private static final Pattern SELECTION = Pattern.compile("(?U)\\b(?:tags?|lines)\\s*=");

    private final ProjectRepository repository;

    private final Map<Path, List<String>> read;

    /**
     * Starts reading the files of a project repository.
     *
     * @param repository the project repository every corrected target has to stay inside
     */
    IncludedTail(ProjectRepository repository) {
        this.repository = repository;
        this.read = new HashMap<>();
    }

    /**
     * Marks a block where it was really written, correcting the place it was reported at when the
     * block is the last one of an included file.
     *
     * @param node the block
     * @param file the absolute path of the file the block was reported in
     * @param line the one-based line the block was reported at
     * @return the file the block was written in, relative to the project repository root, and the line
     *         it starts at there
     */
    PreviewMark marked(StructuralNode node, Path file, int line) {
        return this.lineAt(file, line)
            .map(DIRECTIVE::matcher)
            .filter(Matcher::matches)
            .filter(directive -> !SELECTION.matcher(directive.group(2)).find())
            .flatMap(directive -> this.repository.verified(file.resolveSibling(directive.group(1).strip())))
            .map(SafePath::value)
            .filter(Files::isRegularFile)
            .flatMap(target -> this.started(node, target))
            .orElseGet(() -> this.mark(file, line));
    }

    /*
     * A block holding no lines of its own, such as an image, starts past the last line by this
     * reckoning and is left as reported.
     */
    private Optional<PreviewMark> started(StructuralNode node, Path target) {
        List<String> lines = this.lines(target);
        int last = lines.size() - Math.toIntExact(lines.reversed().stream().takeWhile(String::isBlank).count());
        return Optional.of(node)
            .filter(Block.class::isInstance)
            .map(block -> last - ((Block) block).getLines().size() + 1)
            .filter(start -> start >= 1 && start <= last)
            .map(start -> this.mark(target, start));
    }

    private PreviewMark mark(Path file, int line) {
        return new PreviewMark(this.repository.root().relativize(file).toString(), line);
    }

    private Optional<String> lineAt(Path file, int line) {
        return this.lines(file).stream().skip(Math.max(0, line - 1L)).findFirst();
    }

    private List<String> lines(Path file) {
        return this.read.computeIfAbsent(file, IncludedTail::readLines);
    }

    private static List<String> readLines(Path file) {
        try {
            return Files.readAllLines(file);
        } catch (IOException _) {
            return List.of();
        }
    }
}
