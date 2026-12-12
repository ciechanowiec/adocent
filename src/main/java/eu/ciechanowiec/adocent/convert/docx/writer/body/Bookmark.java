package eu.ciechanowiec.adocent.convert.docx.writer.body;

import eu.ciechanowiec.adocent.convert.docx.writer.look.BookmarkName;
import eu.ciechanowiec.adocent.convert.docx.writer.xml.WrittenMarkup;
import eu.ciechanowiec.adocent.convert.docx.writer.xml.XmlText;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * One bookmark of the document, numbered and named.
 *
 * <p>A bookmark is numbered from the counter every identifier of the document is numbered from, at
 * the moment it is asked for. Whatever stands inside it is written before it is asked for, so what
 * it holds is numbered before it.
 *
 * @param number the number the start and the end of the bookmark share
 * @param name   the name the bookmark carries
 */
public record Bookmark(int number, String name) {

    /**
     * Numbers the bookmark of one identifier.
     *
     * @param identity the identifier of the document
     * @param body     the body the bookmark is written into
     * @return the bookmark
     */
    public static Bookmark of(String identity, Body body) {
        return new Bookmark(body.writing().identity(), BookmarkName.of(identity));
    }

    /**
     * Writes blocks into a body, inside the bookmark of an identifier where there is one.
     *
     * <p>The blocks are written before the bookmark is numbered, and the bookmark start and end are
     * elements of the body of their own, around the elements of the blocks.
     *
     * @param identity the identifier of the document, or nothing when the blocks carry none
     * @param body     the body to write into
     * @param content  what writes the blocks into the body it is handed
     */
    public static void around(Optional<String> identity, Body body, Consumer<Body> content) {
        WrittenMarkup inner = new WrittenMarkup();
        content.accept(body.into(inner));
        Optional<Bookmark> bookmark = identity.map(identifier -> of(identifier, body));
        bookmark.ifPresent(value -> body.element(value.start()));
        inner.pieces().forEach(body::element);
        bookmark.ifPresent(value -> body.element(value.end()));
    }

    /**
     * Writes where the bookmark starts.
     *
     * @return the start of the bookmark
     */
    public String start() {
        return "<w:bookmarkStart w:id=\"%d\" w:name=\"%s\" />".formatted(this.number(), XmlText.escaped(this.name()));
    }

    /**
     * Writes where the bookmark ends.
     *
     * @return the end of the bookmark
     */
    public String end() {
        return "<w:bookmarkEnd w:id=\"%d\" />".formatted(this.number());
    }
}
