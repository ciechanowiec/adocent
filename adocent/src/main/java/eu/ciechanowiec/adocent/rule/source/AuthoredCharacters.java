package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.document.bibliography.BibliographyItem;
import eu.ciechanowiec.adocent.document.bibliography.BibliographyItems;
import eu.ciechanowiec.adocent.document.bibliography.EntryBlock;
import eu.ciechanowiec.adocent.document.bibliography.SourceField;
import eu.ciechanowiec.adocent.document.wording.AuthorWording;
import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.facts.term.CommonField;
import eu.ciechanowiec.adocent.rule.citation.CitationReading;
import eu.ciechanowiec.adocent.rule.source.entry.SourceDateFields;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Authored source characters, including ordinary notes, reference labels and known source descriptions.
 *
 * <p>An ordinary note keeps the exact title of a work it cites, as {@link CitedTitles} recognizes it.
 *
 * @param parsed the document whose original character positions are retained
 */
public record AuthoredCharacters(ParsedDocument parsed) {

    /**
     * Restores only authored contexts to the common position-preserving wording view.
     *
     * @return the sources with syntax, quotations, exact and cited titles and data still protected
     */
    public DocumentSource source() {
        AuthorWording author = new AuthorWording(this.parsed());
        DocumentSource original = this.document().source();
        Set<SourceLine> fields = SourceDateFields.authored(this.parsed()).stream().filter(AuthoredCharacters::located)
            .map(SourceField::line).collect(Collectors.toSet());
        Set<Integer> entries = new BibliographyItems(this.parsed()).declared().stream()
            .map(BibliographyItem::position).collect(Collectors.toSet());
        DocumentSource masked = author.masked();
        List<String> restored = IntStream.rangeClosed(1, original.count()).mapToObj(
            number -> fields.contains(original.at(number)) || entries.contains(number)
                ? author.inline(original.at(number).text()) : masked.at(number).text()
        ).toList();
        StringBuilder text = new StringBuilder(String.join("\n", restored));
        new CitationReading(this.parsed()).footnotes().stream()
            .filter(note -> !note.citation() && !note.reuse())
            .forEach(
                note -> text.replace(
                    note.bodyStart(), note.bodyStart() + note.body().length(),
                    new CitedTitles(note.body()).masked(author.inline(note.body()))
                )
            );
        String[] lines = this.withoutTitles(text.toString()).split("\n", -1);
        return new DocumentSource(
            IntStream.rangeClosed(1, original.count())
                .mapToObj(
                    number -> new SourceLine(
                        original.at(number).path(), original.at(number).number(),
                        lines[number - 1]
                    )
                ).toList()
        );
    }

    /**
     * Retains actual field values when exact character positions cannot be proved.
     *
     * @return raw values whose findings belong to the known field or entry owner
     */
    public List<SourceField> unlocated() {
        return SourceDateFields.authored(this.parsed()).stream().filter(field -> !located(field)).toList();
    }

    /**
     * Protects literals, evidenced quotations and exact titles within a known raw field value.
     *
     * @param text the unsubstituted field value
     * @return its same-length authored character view
     */
    public String inline(String text) {
        return this.withoutTitles(new AuthorWording(this.parsed()).inline(text));
    }

    /**
     * Preserves cited and declared titles in an independently prepared ordinary-note reading.
     *
     * @param body    the original note body
     * @param wording its same-position protected wording
     * @return the note wording with source titles protected
     */
    public String note(String body, String wording) {
        return this.withoutTitles(new CitedTitles(body).masked(wording));
    }

    private static boolean located(SourceField field) {
        return EntryBlock.field(field.line()).filter(
            written -> written.key().equals(field.key())
                && written.value().equals(field.value())
        ).isPresent();
    }

    private String withoutTitles(String text) {
        String masked = text;
        for (
            String title : this.document().markup().bibliography().stream()
                .map(entry -> entry.fields().getOrDefault(CommonField.TITLE, "")).filter(
                    title -> title.codePoints().anyMatch(Character::isLetter)
                ).sorted((first, second) -> Integer.compare(second.length(), first.length())).toList()
        ) {
            if (masked.contains(title)) {
                masked = Pattern.compile("(?<![\\p{L}\\p{N}_])" + Pattern.quote(title) + "(?![\\p{L}\\p{N}_])")
                    .matcher(masked).replaceAll(match -> match.group().replaceAll("[^\n]", " "));
            }
        }
        return masked;
    }

    private Document document() {
        return this.parsed().document();
    }
}
