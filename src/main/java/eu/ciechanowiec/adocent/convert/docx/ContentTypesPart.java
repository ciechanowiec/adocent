package eu.ciechanowiec.adocent.convert.docx;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The content types of a converted document.
 *
 * <p>Markup, relationships and embedded fonts are typed by their extensions. Every part a document
 * carries is typed by its name, in a fixed order, followed by the headers, the footers and the media
 * it carries from its reference document.
 *
 * @param headers the names of the headers carried
 * @param footers the names of the footers carried
 * @param media   the names of the media carried
 */
record ContentTypesPart(List<String> headers, List<String> footers, List<String> media) {

    private static final String WORD = "application/vnd.openxmlformats-officedocument.wordprocessingml.";

    private static final String OFFICE = "application/vnd.openxmlformats-officedocument.";

    private static final List<String> DEFAULTS = List.of(
        "xml:application/xml",
        "rels:application/vnd.openxmlformats-package.relationships+xml",
        "odttf:" + OFFICE + "obfuscatedFont"
    );

    private static final List<String> PARTS = List.of(
        "/word/webSettings.xml:" + WORD + "webSettings+xml",
        "/word/numbering.xml:" + WORD + "numbering+xml",
        "/word/settings.xml:" + WORD + "settings+xml",
        "/word/theme/theme1.xml:" + OFFICE + "theme+xml",
        "/word/fontTable.xml:" + WORD + "fontTable+xml",
        "/docProps/app.xml:" + OFFICE + "extended-properties+xml",
        "/docProps/core.xml:application/vnd.openxmlformats-package.core-properties+xml",
        "/docProps/custom.xml:" + OFFICE + "custom-properties+xml",
        "/word/styles.xml:" + WORD + "styles+xml",
        "/word/document.xml:" + WORD + "document.main+xml",
        "/word/comments.xml:" + WORD + "comments+xml",
        "/word/footnotes.xml:" + WORD + "footnotes+xml"
    );

    /**
     * Copies the names so that the part holds what it was given and nothing reaches them after.
     */
    ContentTypesPart {
        headers = List.copyOf(headers);
        footers = List.copyOf(footers);
        media = List.copyOf(media);
    }

    /**
     * Writes the content types part.
     *
     * @return its markup
     */
    String markup() {
        String defaults = DEFAULTS.stream().map(entry -> entry.split(":", 2))
            .map(entry -> "<Default Extension=\"%s\" ContentType=\"%s\" />".formatted(entry[0], entry[1]))
            .collect(Collectors.joining());
        String parts = Stream.of(
            PARTS.stream(),
            this.headers().stream().map(name -> "/" + name + ":" + WORD + "header+xml"),
            this.footers().stream().map(name -> "/" + name + ":" + WORD + "footer+xml"),
            this.media().stream().map(name -> "/" + name + ":" + CarriedParts.type(name))
        ).flatMap(names -> names).map(entry -> entry.split(":", 2))
            .map(entry -> "<Override PartName=\"%s\" ContentType=\"%s\" />".formatted(entry[0], entry[1]))
            .collect(Collectors.joining());
        return WordNamespaces.DECLARATION
            + "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">" + defaults + parts
            + "</Types>";
    }
}
