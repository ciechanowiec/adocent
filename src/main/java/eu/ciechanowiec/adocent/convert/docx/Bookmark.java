package eu.ciechanowiec.adocent.convert.docx;

import java.util.ArrayList;
import java.util.List;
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
record Bookmark(int number, String name) {

    /**
     * Numbers the bookmark of one identifier.
     *
     * @param identity the identifier of the document
     * @param body     the body the bookmark is written into
     * @return the bookmark
     */
    static Bookmark of(String identity, Body body) {
        return new Bookmark(body.writing().identity(), BookmarkName.of(identity));
    }

    /**
     * Writes a bookmark around text, once the text is written.
     *
     * @param identity the identifier of the document
     * @param text     the markup the bookmark stands around
     * @param body     the body the bookmark is written into
     * @return the markup inside its bookmark
     */
    static String around(String identity, String text, Body body) {
        Bookmark bookmark = of(identity, body);
        return bookmark.start() + text + bookmark.end();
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
    static void around(Optional<String> identity, Body body, Consumer<Body> content) {
        List<String> inner = new ArrayList<>();
        content.accept(body.into(inner));
        Optional<Bookmark> bookmark = identity.map(identifier -> of(identifier, body));
        bookmark.ifPresent(value -> body.element(value.start()));
        inner.forEach(body::element);
        bookmark.ifPresent(value -> body.element(value.end()));
    }

    /**
     * Writes where the bookmark starts.
     *
     * @return the start of the bookmark
     */
    String start() {
        return "<w:bookmarkStart w:id=\"%d\" w:name=\"%s\" />".formatted(this.number(), XmlText.escaped(this.name()));
    }

    /**
     * Writes where the bookmark ends.
     *
     * @return the end of the bookmark
     */
    String end() {
        return "<w:bookmarkEnd w:id=\"%d\" />".formatted(this.number());
    }
}
