package eu.ciechanowiec.adocent.rule.markup.code;

import eu.ciechanowiec.adocent.document.inline.AnchorDeclarations;
import eu.ciechanowiec.adocent.document.wording.QuotationWording;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.MarkupCodeMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.markup.reading.MarkupLine;
import eu.ciechanowiec.adocent.rule.markup.reading.MarkupReading;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Rejects a monospaced span wrapped in italics.
 *
 * <p>Monospacing already marks a fragment as a name from the code rather than a word of the prose,
 * and italicizing it on top of that marks it twice for one reason. The two markings also fight each
 * other on the page: a slanted monospaced face is harder to read than the upright one, which is the
 * face the reader was given the monospacing for.
 *
 * <p>Passthrough text is blanked before the italic marks are paired. Asciidoctor prints
 * {@code ++__++}, {@code +__+} and {@code pass:[__]} exactly as typed, so underscores written there
 * are characters on the page rather than marks, even where two such spans stand on one line.
 *
 * <p>The backtick of an AsciiDoc quotation mark or apostrophe, as in {@code ("`word`")} or
 * {@code patients`'}, curls the quote character beside it and opens no monospaced span, so it is
 * blanked before the spans are read, as {@link QuotationWording} reads it.
 */
record CodeInItalics() implements BuiltInCheck {

    private static final Pattern CONSTRAINED = Pattern.compile(
        "(?U)(?<![\\w_])_(?!_)(?<body>[^_\\n]*`+[^`\\n]+`+[^_\\n]*)_(?![\\w_])"
    );

    private static final Pattern UNCONSTRAINED = Pattern.compile(
        "__(?=\\S)(?<body>[^\\n]*?`+[^`\\n]+`+[^\\n]*?)__"
    );

    private static final Pattern SPAN = Pattern.compile("`+[^`\\n]+`+");

    private static final String BODY = "body";

    private static final char BLANK = ' ';

    @Override
    public RuleId id() {
        return MarkupReading.rule("CodeInItalics");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        String message = WordingCatalog.carried().text(
            MarkupCodeMessage.CODE_IN_ITALICS, parsed.document().language()
        );
        return new MarkupReading(parsed).prose().stream().flatMap(line -> on(line, message)).toList();
    }

    private static Stream<Finding> on(MarkupLine line, String message) {
        String text = punctuated(AnchorDeclarations.withoutPassthrough(line.text()));
        return Stream.concat(
            UNCONSTRAINED.matcher(text).results(), CONSTRAINED.matcher(text).results()
        ).flatMap(CodeInItalics::column)
            .distinct()
            .map(column -> new Finding(line.at(column), message, Optional.empty()));
    }

    private static String punctuated(String text) {
        StringBuilder read = new StringBuilder(text);
        QuotationWording.backticks(text).forEach(at -> read.setCharAt(at, BLANK));
        return read.toString();
    }

    private static Stream<Integer> column(MatchResult italics) {
        return SPAN.matcher(italics.group(BODY))
            .results()
            .limit(1)
            .map(span -> italics.start(BODY) + span.start() + 1);
    }
}
