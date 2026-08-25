package eu.ciechanowiec.adocent.lint;

import eu.ciechanowiec.adocent.api.DocumentSource;
import eu.ciechanowiec.adocent.api.SourceLine;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/*
 * The reading of every suppression directive out of the expanded sources.
 *
 * The scan runs over the sources rather than over the parsed tree, because a directive is a comment
 * and a comment is not a node of the tree. Reading the sources means the scan has to know the one
 * place a line of the right shape means nothing: inside a listing or a literal block, where every
 * line is text the document shows rather than markup it obeys.
 */
record SuppressionScan(DocumentSource source) {

    private static final Pattern DIRECTIVE = Pattern.compile(
        "^[ \\t]*// (adocent-[a-z-]+)(?:[ \\t]+(.*?))?[ \\t]*$"
    );

    private static final Set<String> VERBATIM = Set.of("----", "....");

    private static final String SEPARATOR = ",";

    List<SuppressionDirective> directives() {
        List<SuppressionDirective> found = new ArrayList<>();
        String open = "";
        for (SourceLine line : this.source().lines()) {
            open = verbatim(open, line.text().strip());
            if (open.isEmpty()) {
                directive(line).ifPresent(found::add);
            }
        }
        return List.copyOf(found);
    }

    /*
     * A verbatim block is closed by the delimiter that opened it, so the delimiter in hand is what
     * the state is, and the empty text stands for standing outside such a block altogether.
     */
    private static String verbatim(String open, String text) {
        if (open.isEmpty()) {
            return VERBATIM.contains(text) ? text : "";
        }
        return open.equals(text) ? "" : open;
    }

    private static Optional<SuppressionDirective> directive(SourceLine line) {
        Matcher written = DIRECTIVE.matcher(line.text());
        if (!written.matches()) {
            return Optional.empty();
        }
        return DirectiveKind.named(written.group(1)).map(
            kind -> new SuppressionDirective(
                kind, named(written.group(2)), line.path(), line.number()
            )
        );
    }

    private static List<String> named(String written) {
        return Arrays.stream(Optional.ofNullable(written).orElse("").split(SEPARATOR))
            .map(String::strip)
            .filter(name -> !name.isEmpty())
            .toList();
    }
}
