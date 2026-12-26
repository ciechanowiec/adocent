package eu.ciechanowiec.adocent.rule.wording;

import eu.ciechanowiec.adocent.document.inline.AnchorDeclarations;
import eu.ciechanowiec.adocent.document.line.QuotationLines;
import eu.ciechanowiec.adocent.document.wording.AuthorWording;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.notation.CaseSignature;
import eu.ciechanowiec.adocent.notation.CaseSignatures;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Recognized case signatures written as the whole content of a monospaced span.
 *
 * <p>A signature names a ruling rather than a piece of code, so it is written as plain text like the
 * rest of its citation. Only a span holding a recognized signature and nothing else is read: a span
 * that shows a whole citation, such as {@code z 7 marca 2019 r. (III CZP 74/18)}, displays notation
 * as an example. A span wrapped in plus signs still renders in monospace, so the plus signs are read
 * through. Verbatim blocks, comments, attribute lines, bibliography entries and quotation blocks are
 * not read, and neither is a span that AsciiDoc quotation marks hold.
 *
 * @param parsed the document to read
 */
public record MonospacedSignatures(ParsedDocument parsed) {

    private static final Pattern SPAN = Pattern.compile("(?<![\"'`])(`+)[^`]+\\1(?![\"'`])");

    private static final char DELIMITER = '`';

    private static final char PASSTHROUGH = '+';

    /**
     * Reports each selected signature written as the whole content of a monospaced span.
     *
     * @param selected which recognized signatures the calling rule owns
     * @param message  the message, given the plain form of the signature
     * @return a finding for each span, offering the plain form as its replacement
     */
    public List<Finding> findings(Predicate<CaseSignature> selected, String message) {
        DocumentSource source = this.parsed().document().source();
        Set<Integer> skipped = Stream.concat(
            new AuthorWording(this.parsed()).excluded().stream(), new QuotationLines(source).lines().stream()
        ).collect(Collectors.toUnmodifiableSet());
        return IntStream.rangeClosed(1, source.count()).filter(number -> !skipped.contains(number))
            .mapToObj(source::at)
            .flatMap(line -> written(line, selected, message))
            .toList();
    }

    private static Stream<Finding> written(SourceLine line, Predicate<CaseSignature> selected, String message) {
        return SPAN.matcher(AnchorDeclarations.withoutPassthrough(line.text())).results().flatMap(
            span -> whole(content(line.text(), span)).filter(selected).stream().map(
                signature -> {
                    String plain = signature.canonical().orElse(signature.match().group());
                    return new Finding(
                        new SourceSpan(line.path(), line.number(), span.start() + 1, line.number(), span.end()),
                        message.formatted(plain), Optional.of(plain)
                    );
                }
            )
        );
    }

    private static String content(String text, MatchResult span) {
        String inner = text.substring(span.start(), span.end()).replaceAll(
            "^" + DELIMITER + "+|" + DELIMITER + "+$", ""
        );
        boolean wrapped = inner.length() > 2 && inner.charAt(0) == PASSTHROUGH
            && inner.charAt(inner.length() - 1) == PASSTHROUGH;
        return wrapped ? inner.replaceAll("^\\++|\\++$", "") : inner;
    }

    private static Optional<CaseSignature> whole(String content) {
        return new CaseSignatures(content).candidates().stream()
            .filter(signature -> signature.match().start() == 0 && signature.match().end() == content.length())
            .filter(CaseSignature::validNumerals)
            .filter(CaseSignature::dated)
            .findFirst();
    }
}
