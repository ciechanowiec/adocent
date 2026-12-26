package eu.ciechanowiec.adocent.document.language;

import eu.ciechanowiec.adocent.document.line.SourceFragment;
import eu.ciechanowiec.adocent.document.prose.AttributeText;
import eu.ciechanowiec.adocent.document.prose.Sentences;
import eu.ciechanowiec.adocent.document.wording.AuthorWording;
import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.DocumentBody;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.Paragraph;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.parse.BodyParagraph;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.IntStream;

/**
 * A same-position text view of one language, built without parsing AsciiDoc again.
 *
 * <p>The written view keeps the syntax needed to recognize quotes, names and inline language
 * spans. Its separate wording view retains the original protections while exposing whole
 * paragraphs marked with this language. Neither view changes a physical source address.
 *
 * @param languages the paragraph ownership of the original parse
 * @param language  the language this reading checks
 */
record LanguageReading(ParagraphLanguages languages, Language language) {

    ParsedDocument parsed() {
        Document original = this.languages().parsed().document();
        DocumentBody body = original.body();
        Document reading = new Document(
            this.language(), original.input(), original.reading(),
            new DocumentBody(
                body.sections(), this.languages().in(this.language()).stream().map(this::paragraph).toList(),
                body.listItems(), body.blocks(), body.cells()
            ),
            original.markup(), this.written(), original.span()
        );
        return new ParsedDocument(
            reading, this.languages().parsed().facts(), Optional.of(this.wording()),
            this.languages().parsed().sourceLanguage()
        );
    }

    private boolean primary() {
        return this.language() == this.languages().parsed().document().language();
    }

    private DocumentSource written() {
        DocumentSource source = this.languages().parsed().document().source();
        Set<BodyParagraph> selected = Set.copyOf(this.languages().in(this.language()));
        Set<Integer> syntax = new AuthorWording(this.languages().parsed()).excluded();
        List<StringBuilder> lines = IntStream.rangeClosed(1, source.count())
            .mapToObj(
                position -> new StringBuilder(
                    this.primary() || syntax.contains(position) ? source.at(position).text()
                        : blank(source.at(position).text())
                )
            ).toList();
        this.languages().paragraphs().stream()
            .filter(paragraph -> !selected.contains(paragraph))
            .forEach(paragraph -> write(paragraph, source, lines, true));
        selected.forEach(paragraph -> write(paragraph, source, lines, false));
        this.languages().parsed().facts().sourceRecords().forEach(
            sourceRecord -> {
                String text = source.at(sourceRecord.position()).text();
                lines.get(sourceRecord.position() - 1).replace(0, text.length(), text);
            }
        );
        return rendered(source, lines);
    }

    private DocumentSource wording() {
        ParsedDocument original = this.languages().parsed();
        Set<BodyParagraph> selected = Set.copyOf(this.languages().in(this.language()));
        AuthorWording author = new AuthorWording(original);
        DocumentSource masked = author.masked();
        DocumentSource marked = author.masked(this.language());
        List<StringBuilder> lines = masked.lines().stream()
            .map(line -> new StringBuilder(this.primary() ? line.text() : blank(line.text())))
            .toList();
        this.languages().paragraphs().stream()
            .filter(paragraph -> !selected.contains(paragraph))
            .forEach(paragraph -> write(paragraph, masked, lines, true));
        selected.stream()
            .filter(paragraph -> this.languages().marked(paragraph).isPresent())
            .forEach(paragraph -> write(paragraph, marked, lines, false));
        return rendered(masked, lines);
    }

    private Paragraph paragraph(BodyParagraph body) {
        Document original = this.languages().parsed().document();
        Paragraph paragraph = body.paragraph();
        SourceFragment fragment = new SourceFragment(
            original.source(), body.position(), paragraph.span().startColumn(), body.lineCount(), body.lastColumn()
        );
        return new Paragraph(
            paragraph.text(),
            new Sentences(fragment, new AttributeText(original.reading().attributes()), this.language()).all(),
            paragraph.listItem(), paragraph.cell(), paragraph.continuations(),
            paragraph.location(), paragraph.form()
        );
    }

    private static void write(
        BodyParagraph body, DocumentSource source, List<StringBuilder> lines, boolean erase
    ) {
        int last = body.position() + body.lineCount() - 1;
        for (int position = body.position(); position <= last; position += 1) {
            String text = source.at(position).text();
            int start = start(body, position, text);
            int end = Math.max(start, end(body, position, last, text));
            String content = text.substring(start, end);
            lines.get(position - 1).replace(start, end, erase ? blank(content) : content);
        }
    }

    private static int start(BodyParagraph body, int position, String text) {
        return position == body.position() ? Math.min(body.paragraph().span().startColumn() - 1, text.length()) : 0;
    }

    private static int end(BodyParagraph body, int position, int last, String text) {
        return position == last ? Math.min(body.lastColumn(), text.length()) : text.length();
    }

    private static DocumentSource rendered(DocumentSource source, List<StringBuilder> lines) {
        return new DocumentSource(
            IntStream.rangeClosed(1, source.count())
                .mapToObj(
                    position -> new SourceLine(
                        source.at(position).path(), source.at(position).number(), lines.get(position - 1).toString()
                    )
                ).toList()
        );
    }

    private static String blank(String text) {
        return " ".repeat(text.length());
    }
}
