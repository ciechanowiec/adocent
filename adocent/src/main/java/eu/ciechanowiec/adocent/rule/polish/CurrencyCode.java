package eu.ciechanowiec.adocent.rule.polish;

import eu.ciechanowiec.adocent.document.line.SourceFragment;
import eu.ciechanowiec.adocent.document.wording.AuthorWording;
import eu.ciechanowiec.adocent.document.wording.AuthoredSourceFields;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.PolishMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Polish authored wording uses the currency sign while native table cells may retain the code.
 */
record CurrencyCode() implements BuiltInCheck {

    private static final Pattern CODE = Pattern.compile("(?<![\\p{L}\\p{M}\\p{N}_])PLN(?![\\p{L}\\p{M}\\p{N}_])");

    @Override
    public RuleId id() {
        return PolishChecks.rule("CurrencyCode");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        String message = WordingCatalog.carried().text(PolishMessage.CURRENCY_CODE, parsed.document().language());
        return Stream.concat(located(parsed, message), unlocated(parsed, message)).distinct().toList();
    }

    private static Stream<Finding> located(ParsedDocument parsed, String message) {
        List<SourceFragment> cells = cells(parsed);
        return LegalReferenceWording.includingSourceFields(parsed).stream().flatMap(
            wording -> CODE.matcher(new LegalQuotedWording(wording.text()).masked()).results()
                .filter(match -> wording.note() || !insideCell(wording, match, cells))
                .map(
                    match -> new Finding(
                        wording.span(match.start(), match.end()),
                        message, Optional.of("zł")
                    )
                )
        );
    }

    private static Stream<Finding> unlocated(ParsedDocument parsed, String message) {
        AuthoredSourceFields metadata = new AuthoredSourceFields(parsed);
        AuthorWording author = metadata.author();
        return metadata.unlocated().stream()
            .filter(
                field -> CODE.matcher(new LegalQuotedWording(author.inlineAcrossLanguages(field.value())).masked())
                    .find()
            ).map(field -> new Finding(field.line().span(), message, Optional.empty()));
    }

    private static List<SourceFragment> cells(ParsedDocument parsed) {
        DocumentSource source = parsed.document().source();
        return Stream.concat(
            parsed.facts().structure().cells().stream().map(
                cell -> new SourceFragment(
                    source, cell.firstLine(), cell.cell().span().startColumn(),
                    cell.lastLine() - cell.firstLine() + 1, cell.lastColumn()
                )
            ),
            parsed.document().body().paragraphs().stream()
                .filter(paragraph -> paragraph.cell().isPresent()).map(
                    paragraph -> new SourceFragment(
                        source, paragraph.location().position(), paragraph.span().startColumn(),
                        paragraph.location().lineCount(), paragraph.location().lastColumn()
                    )
                )
        ).toList();
    }

    private static boolean insideCell(
        LegalReferenceWording wording, MatchResult match, List<SourceFragment> cells
    ) {
        int position = wording.source().firstLine() + Math.toIntExact(
            wording.source().raw().substring(0, wording.offset() + match.start()).chars()
                .filter(character -> character == '\n').count()
        );
        int column = wording.span(match.start(), match.end()).startColumn();
        return cells.stream().anyMatch(cell -> contains(cell, position, column));
    }

    private static boolean contains(SourceFragment cell, int position, int column) {
        int last = cell.firstLine() + cell.lineCount() - 1;
        boolean between = position >= cell.firstLine() && position <= last;
        boolean afterOpening = position != cell.firstLine() || column >= cell.firstColumn();
        boolean beforeClosing = position != last || column <= cell.lastColumn();
        return between && afterOpening && beforeClosing;
    }
}
