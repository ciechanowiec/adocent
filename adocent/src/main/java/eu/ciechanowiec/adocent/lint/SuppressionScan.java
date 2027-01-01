package eu.ciechanowiec.adocent.lint;

import eu.ciechanowiec.adocent.document.line.VerbatimRegions;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.host.FailedRunException;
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
 *
 * The next-line directive may also be written as an attribute of a block attribute list, because a
 * comment line between a list continuation and the block it attaches detaches the block, and so
 * would be no place a directive could stand.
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

    /*
     * A block attribute list carrying an attribute named like a directive. The rule IDs are quoted,
     * because an attribute list separates its attributes by commas, so an unquoted list would keep
     * only its first rule and leave the rest as attributes of their own. The list is read up to the
     * first such attribute in one stretch, so its length costs no stack.
     */
    private static final String ITEM = "(?:[^]\"]|\"[^\"]*\")";

    private static final String STRETCH = "(?:(?!(?<=[\\[,])[ \\t]*adocent-[a-z-]+=)" + ITEM + ")*+";

    private static final Pattern ATTRIBUTE = Pattern.compile(
        "^[ \\t]*\\[" + STRETCH + "[ \\t]*(adocent-[a-z-]+)=(\"([^\"]*)\"|[^],]*)" + ITEM + "*+][ \\t]*$"
    );

    private static final int NAME = 1;

    private static final int QUOTED = 3;

    private static final String SEPARATOR = ",";

    List<SuppressionDirective> directives() {
        Set<Integer> shown = new VerbatimRegions(this.source(), SHOWN).lines();
        return IntStream.rangeClosed(1, this.source().count())
            .filter(number -> !shown.contains(number))
            .mapToObj(this.source()::at)
            .map(line -> directive(line).or(() -> attribute(line)))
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

    private static Optional<SuppressionDirective> attribute(SourceLine line) {
        Matcher written = ATTRIBUTE.matcher(line.text());
        if (!written.matches()) {
            return Optional.empty();
        }
        DirectiveKind kind = DirectiveKind.DISABLE_NEXT_LINE;
        if (!kind.label().equals(written.group(NAME))) {
            throw new FailedRunException(
                "The %s attribute at %s:%d is no suppression, because only %s has an attribute form"
                    .formatted(written.group(NAME), line.path(), line.number(), kind.label())
            );
        }
        String rules = Optional.ofNullable(written.group(QUOTED)).orElseThrow(
            () -> new FailedRunException(
                "The %s attribute at %s:%d names its rules unquoted, so the attribute list would keep only the first"
                    .formatted(kind.label(), line.path(), line.number())
            )
        );
        return Optional.of(new SuppressionDirective(kind, named(rules), line.path(), line.number()));
    }

    private static List<String> named(@Nullable String written) {
        return Arrays.stream(Optional.ofNullable(written).orElse("").split(SEPARATOR))
            .map(String::strip)
            .filter(name -> !name.isEmpty())
            .toList();
    }
}
