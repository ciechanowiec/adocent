package eu.ciechanowiec.adocent.lint;

import eu.ciechanowiec.adocent.document.VerbatimRegions;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.SourceLine;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import org.jspecify.annotations.Nullable;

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

    /*
     * The two kinds of block a directive means nothing in: a listing block and a literal block, drawn
     * with the characters they are drawn with. A comment block and a passthrough block are left out,
     * because a directive is written as a comment and a comment written among comments is still one.
     */
    private static final Set<Character> SHOWN = Set.of('-', '.');

    private static final String SEPARATOR = ",";

    List<SuppressionDirective> directives() {
        Set<Integer> shown = new VerbatimRegions(this.source(), SHOWN).lines();
        return IntStream.rangeClosed(1, this.source().count())
            .filter(number -> !shown.contains(number))
            .mapToObj(this.source()::at)
            .map(SuppressionScan::directive)
            .flatMap(Optional::stream)
            .toList();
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

    private static List<String> named(@Nullable String written) {
        return Arrays.stream(Optional.ofNullable(written).orElse("").split(SEPARATOR))
            .map(String::strip)
            .filter(name -> !name.isEmpty())
            .toList();
    }
}
