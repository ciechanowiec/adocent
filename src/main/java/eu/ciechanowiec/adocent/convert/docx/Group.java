package eu.ciechanowiec.adocent.convert.docx;

import java.util.ArrayList;
import java.util.List;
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
record Group(Optional<String> identity, Inlines content) implements Inline {

    @Override
    public void written(Runs runs) {
        List<String> written = new ArrayList<>();
        runs.into(written).written(this.content());
        String text = String.join("", written);
        runs.markup(this.identity().map(name -> Bookmark.around(name, text, runs.body())).orElse(text));
    }

    @Override
    public String text() {
        return this.content().text();
    }
}
