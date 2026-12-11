package eu.ciechanowiec.adocent.rule.convention;

import eu.ciechanowiec.adocent.document.line.QuotationLines;
import eu.ciechanowiec.adocent.document.line.SourceFragment;
import eu.ciechanowiec.adocent.document.wording.AuthorWording;
import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.message.CommonMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.facts.term.CommonField;
import eu.ciechanowiec.adocent.rule.source.AuthoredCharacters;
import eu.ciechanowiec.adocent.rule.source.entry.SourceDateFields;
import eu.ciechanowiec.adocent.rule.wording.DateNotation;
import eu.ciechanowiec.adocent.rule.wording.DurationNotation;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import java.util.regex.MatchResult;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Dates written for readers, with exact quotations and source titles left out.
 *
 * @param parsed the document whose wording is read
 */
record DateWording(ParsedDocument parsed) {

    /**
     * Checks located wording and retained field values without inventing character positions.
     *
     * @param vocabulary the exact names whose notation is preserved
     * @param defects    the recognizable violations
     * @param message    the explanation for one matched expression
     * @return findings at exact positions or the known field owner
     */
    List<Finding> findings(Vocabulary vocabulary, Function<String, List<MatchResult>> defects, String message) {
        return this.findings(vocabulary, defects, message::formatted);
    }

    /**
     * Checks located wording and retained field values with an explanation built from each match.
     *
     * @param vocabulary the exact names whose notation is preserved
     * @param defects    the recognizable violations
     * @param message    the explanation for one matched expression, given its wording
     * @return findings at exact positions or the known field owner
     */
    List<Finding> findings(
        Vocabulary vocabulary, Function<String, List<MatchResult>> defects, UnaryOperator<String> message
    ) {
        if (this.document().source().count() == 0) {
            return List.of();
        }
        SourceFragment located = this.fragment();
        Stream<Finding> exact = defects.apply(located.raw()).stream()
            .filter(match -> vocabulary.outsideName(this.document().source().text(), match.start(), match.end()))
            .map(
                match -> new Finding(
                    located.spanOf(match.start(), match.end()),
                    message.apply(match.group().replaceAll("\\s+", " ")), Optional.empty()
                )
            );
        return Stream.concat(exact, this.owned(vocabulary, defects, message)).distinct().toList();
    }

    private Stream<Finding> owned(
        Vocabulary vocabulary, Function<String, List<MatchResult>> defects, UnaryOperator<String> message
    ) {
        AuthoredCharacters wording = new AuthoredCharacters(this.parsed());
        return wording.unlocated().stream()
            .filter(field -> !"Duration".equals(field.key())).flatMap(
                field -> defects.apply(withoutTitles(wording.inline(field.value()), this.titles())).stream()
                    .filter(match -> vocabulary.outsideName(field.value(), match.start(), match.end()))
                    .map(
                        match -> Finding.at(
                            field.line(), WordingCatalog.carried().formatted(
                                CommonMessage.FIELD, this.document().language(), field.key(),
                                message.apply(match.group().replaceAll("\\s+", " "))
                            )
                        )
                    )
            );
    }

    /**
     * Keeps the source geometry while restoring only the bibliography fields this rule owns.
     *
     * @return a source fragment whose offsets still identify the author's original text
     */
    private SourceFragment fragment() {
        DocumentSource original = this.document().source();
        DocumentSource masked = new AuthorWording(this.parsed()).masked();
        Set<SourceLine> fields = SourceDateFields.prose(this.parsed());
        Set<Integer> quotes = new QuotationLines(original).lines();
        List<String> titles = this.titles();
        DocumentSource wording = new DocumentSource(
            IntStream.rangeClosed(1, original.count())
                .mapToObj(
                    index -> quotes.contains(index) ? blank(original.at(index))
                        : this.line(original.at(index), masked.at(index), fields, titles)
                ).toList()
        );
        return new SourceFragment(wording, 1, 1, wording.count(), wording.at(wording.count()).text().length());
    }

    private List<String> titles() {
        return this.document().markup().bibliography().stream()
            .flatMap(entry -> Stream.of(entry.label(), entry.fields().getOrDefault(CommonField.TITLE, "")))
            .filter(title -> !title.isBlank())
            .filter(
                title -> this.dated(title).anyMatch(match -> match.start() > 0 || match.end() < title.length())
                    || !DurationNotation.defects(title).isEmpty()
            ).distinct()
            .sorted((left, right) -> Integer.compare(right.length(), left.length()))
            .toList();
    }

    /*
     * A title keeps every date it writes, including a Polish date whose year no marker closes.
     */
    private Stream<MatchResult> dated(String title) {
        Language language = this.document().language();
        Stream<MatchResult> marked = language == Language.POLISH
            ? Stream.concat(DateNotation.unmarked(title).stream(), DateNotation.worded(title).stream())
            : Stream.empty();
        return Stream.concat(DateNotation.defects(title, language).stream(), marked);
    }

    private static SourceLine blank(SourceLine original) {
        return new SourceLine(original.path(), original.number(), " ".repeat(original.text().length()));
    }

    private SourceLine line(
        SourceLine original, SourceLine masked, Set<SourceLine> fields, List<String> titles
    ) {
        SourceLine selected = fields.contains(original)
            ? new SourceLine(
                original.path(), original.number(), new AuthorWording(this.parsed()).inline(original.text())
            )
            : masked;
        return new SourceLine(original.path(), original.number(), withoutTitles(selected.text(), titles));
    }

    private static String withoutTitles(String value, List<String> titles) {
        String text = value;
        for (String title : titles) {
            text = text.replace(title, " ".repeat(title.length()));
        }
        return text;
    }

    private Document document() {
        return this.parsed().document();
    }
}
