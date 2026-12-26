package eu.ciechanowiec.adocent.rule.markup.character;

import eu.ciechanowiec.adocent.document.line.VerbatimContent;
import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.facts.message.MarkupCharacterMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.markup.reading.MarkupReading;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Rejects a source line that ends in a space or a tab.
 *
 * <p>Asciidoctor removes whitespace at the end of every line before it parses, so the whitespace reaches
 * no page, and few editors show it. It passes every reading of the document and fails later, in any
 * whitespace check the repository the document is kept in runs. The rule reads every line the
 * document is written with: each expanded line, and each include directive line, which the expansion
 * replaces with what it takes. Comments, attribute entries and the delimiters of every block are read
 * like any other line. The content of a listing or a literal block is the exception: lint treats it as
 * literal material rather than as notation of the document, and leaves its characters as written. A
 * line is reported once, from the first character of the whitespace that ends it to its last, and the
 * repair is to delete that whitespace.
 */
record TrailingWhitespace() implements BuiltInCheck {

    /*
     * Only the space and the tab, the two characters a whitespace check of a repository reports. A
     * no-break space or a character with no width is reported by Markup.NoBreakSpace wherever it
     * stands, and a carriage return never reaches a line, since reading a file ends a line there.
     */
    private static final Pattern TRAILING = Pattern.compile("[ \t]+$");

    @Override
    public RuleId id() {
        return MarkupReading.rule("TrailingWhitespace");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        Document document = parsed.document();
        DocumentSource source = document.source();
        Set<Integer> shown = new VerbatimContent(source, parsed.facts().blocks()).lines();
        Stream<SourceLine> expanded = IntStream.rangeClosed(1, source.count())
            .filter(number -> !shown.contains(number))
            .mapToObj(source::at);
        Language language = document.language();
        return Stream.concat(expanded, document.reading().directives().stream())
            .flatMap(line -> trailing(line, language).stream())
            .distinct()
            .toList();
    }

    private static Optional<Finding> trailing(SourceLine line, Language language) {
        String text = line.text();
        int kept = TRAILING.matcher(text).replaceFirst("").length();
        return Optional.of(text.length() - kept).filter(count -> count > 0).map(
            count -> new Finding(
                new SourceSpan(line.path(), line.number(), kept + 1, line.number(), text.length()),
                WordingCatalog.carried().formatted(MarkupCharacterMessage.TRAILING_WHITESPACE, language, count),
                Optional.of("")
            )
        );
    }
}
