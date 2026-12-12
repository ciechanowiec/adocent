package eu.ciechanowiec.adocent.convert.docx.writer.content;

import eu.ciechanowiec.adocent.convert.docx.writer.body.Body;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Bookmark;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Inline;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Inlines;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Runs;
import eu.ciechanowiec.adocent.convert.docx.writer.xml.WrittenMarkup;
import java.util.Optional;

/**
 * Running text kept together as one piece, and bookmarked when it carries an identifier.
 *
 * <p>The text is written with the formatting around it, but none of it is joined with the text
 * outside it. An identifier is written as a bookmark around the text, numbered only once the text is
 * written, and an anchor is a group of no text at all.
 *
 * @param identity the identifier the text carries, or nothing when it carries none
 * @param content  the text
 */
public record Group(Optional<String> identity, Inlines content) implements Inline {

    @Override
    public void written(Runs runs) {
        WrittenMarkup written = new WrittenMarkup();
        runs.into(written).written(this.content());
        String text = written.joined();
        runs.markup(this.identity().map(name -> around(name, text, runs.body())).orElse(text));
    }

    @Override
    public String text() {
        return this.content().text();
    }

    /*
     * Writes the bookmark of an identifier around text, once the text is written.
     */
    private static String around(String identity, String text, Body body) {
        Bookmark bookmark = Bookmark.of(identity, body);
        return bookmark.start() + text + bookmark.end();
    }
}
