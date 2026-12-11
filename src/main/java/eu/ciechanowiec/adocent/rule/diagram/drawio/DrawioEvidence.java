package eu.ciechanowiec.adocent.rule.diagram.drawio;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.parse.NativeVisual;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Shared source assessments, keyed by verified repository path and exact content hash.
 *
 * <p>Each rule emits a finding at every original image occurrence. Suppression stays local to its
 * source location even when occurrences share an asset. The lint pipeline then folds identical
 * findings from repeated inclusions of the same physical macro, as it does for other rules.
 */
public final class DrawioEvidence {

    private static final int INPUT_BYTES = 16 * 1024 * 1024;

    private static final Pattern REMOTE = Pattern.compile("^(?:[A-Za-z][A-Za-z0-9+.-]*:|//)");

    private static final String PNG = ".png";

    private static final String SVG = ".svg";

    private static final String UNRESOLVED = "{";

    private final ProjectRepository repository;

    private final ConcurrentMap<String, DrawioAssessment> assessed;

    /**
     * Prepares source assessments within one writing repository.
     *
     * @param repository the repository every image must stay inside
     */
    public DrawioEvidence(ProjectRepository repository) {
        this.repository = repository;
        this.assessed = new ConcurrentHashMap<>();
    }

    List<Finding> findings(ParsedDocument parsed, String rule) {
        return parsed.facts().structure().references().visuals().stream()
            .flatMap(visual -> local(visual).flatMap(target -> this.findings(parsed, visual, target, rule)))
            .toList();
    }

    private Stream<Finding> findings(ParsedDocument parsed, NativeVisual visual, String target, String rule) {
        resolved(target);
        String suffix = target.toLowerCase(Locale.ROOT);
        if (!suffix.endsWith(PNG) && !suffix.endsWith(SVG)) {
            return Stream.empty();
        }
        Path file = this.repository.required(
            this.repository.root().resolve(parsed.document().input())
                .resolveSibling(target)
        ).value();
        String relative = this.repository.root().relativize(file).toString();
        byte[] bytes = read(file);
        String key = relative + ":" + hash(bytes);
        DrawioAssessment result = this.assessed.computeIfAbsent(
            key,
            _ -> new DrawioAsset(suffix.endsWith(PNG) ? "png" : "svg", new DrawioBudget()).assessed(bytes)
        );
        return result.issues().stream().filter(issue -> rule.equals(issue.rule()))
            .map(
                issue -> new Finding(
                    visual.origin().span(), issue.message(relative, parsed.document().language()), Optional.empty()
                )
            );
    }

    private static Stream<String> local(NativeVisual visual) {
        return visual.asset().stream().filter(target -> !REMOTE.matcher(target).find());
    }

    private static void resolved(String target) {
        if (target.contains(UNRESOLVED)) {
            throw new FailedRunException("Draw.io assessment needs a resolved local image path: " + target);
        }
    }

    private static byte[] read(Path file) {
        if (!Files.isRegularFile(file)) {
            throw new FailedRunException("Draw.io assessment needs a readable image file: " + file);
        }
        try (InputStream stream = Files.newInputStream(file)) {
            byte[] bytes = stream.readNBytes(INPUT_BYTES + 1);
            DrawioBudget.atMost(bytes.length, INPUT_BYTES, "image bytes");
            return bytes;
        } catch (IOException exception) {
            throw new FailedRunException("Draw.io assessment could not read image " + file, exception);
        }
    }

    private static String hash(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException exception) {
            throw new FailedRunException("Draw.io assessment needs SHA-256", exception);
        }
    }
}
