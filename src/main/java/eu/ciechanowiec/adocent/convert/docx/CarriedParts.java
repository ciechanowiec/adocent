package eu.ciechanowiec.adocent.convert.docx;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.net.URLConnection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;
import java.util.SequencedMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.w3c.dom.Element;

/**
 * The parts a converted document carries over from its reference document unchanged.
 *
 * <p>These are the application properties, the theme, the font table with the fonts it embeds, the
 * web settings, and the headers and footers the document relates to, with their own relationships
 * and the media of the reference document. A part the reference document lacks is taken from the
 * reference document adocent carries, the font table always together with its own fonts.
 *
 * @param reference the reference document of the conversion
 * @param bundled   the reference document adocent carries
 */
record CarriedParts(ReferencePackage reference, ReferencePackage bundled) {

    private static final String RELATIONSHIPS = "word/_rels/document.xml.rels";

    private static final String FONTS = "word/fontTable.xml";

    private static final String WORD = "word/";

    private static final Pattern NUMBER = Pattern.compile("^rId(\\d+)$");

    /**
     * Gives the carried parts, in the order the archive lists them.
     *
     * @return the bytes of each part, under its name
     */
    SequencedMap<String, byte[]> parts() {
        SequencedMap<String, byte[]> parts = new LinkedHashMap<>();
        Stream.of("docProps/app.xml", "word/theme/theme1.xml", FONTS, "word/webSettings.xml")
            .forEach(name -> parts.put(name, this.either(name)));
        ReferencePackage fonts = this.reference().part(FONTS).isPresent() ? this.reference() : this.bundled();
        Stream.concat(Stream.of("word/_rels/fontTable.xml.rels"), fonts.folder("word/fonts/").stream())
            .forEach(name -> fonts.part(name).ifPresent(bytes -> parts.put(name, bytes)));
        List<String> framing = Stream.concat(this.headers().stream(), this.footers().stream()).toList();
        framing.forEach(name -> parts.put(name, this.required(name)));
        framing.stream().map(CarriedParts::relationshipsOf)
            .forEach(name -> this.reference().part(name).ifPresent(bytes -> parts.put(name, bytes)));
        this.media().forEach(name -> parts.put(name, this.required(name)));
        return parts;
    }

    /**
     * Gives the relationships of the headers and footers, as the reference document writes them.
     *
     * @return the relationships, each as its markup
     */
    List<String> relationships() {
        return this.carried().map(PartMarkup::compact).toList();
    }

    /**
     * Gives the names of the headers carried.
     *
     * @return the names of the parts
     */
    List<String> headers() {
        return this.targets("/header");
    }

    /**
     * Gives the names of the footers carried.
     *
     * @return the names of the parts
     */
    List<String> footers() {
        return this.targets("/footer");
    }

    /**
     * Gives the names of the media of the reference document.
     *
     * @return the names of the parts
     */
    List<String> media() {
        return this.reference().folder("word/media/");
    }

    /**
     * Gives the content type of one medium of the reference document.
     *
     * @param name the name of the medium
     * @return its content type
     */
    static String type(String name) {
        return Optional.ofNullable(URLConnection.guessContentTypeFromName(name)).orElseThrow(
            () -> new FailedRunException(
                "The reference document carries the medium %s of no known type".formatted(name)
            )
        );
    }

    /**
     * Gives the highest number a relationship of the reference document takes.
     *
     * @return the number, zero when the document has no relationship
     */
    int numbered() {
        return this.relations().map(relation -> NUMBER.matcher(relation.getAttribute("Id")))
            .filter(Matcher::matches).mapToInt(number -> Integer.parseInt(number.group(1))).max().orElse(0);
    }

    private List<String> targets(String type) {
        return this.carried().filter(relation -> relation.getAttribute("Type").endsWith(type))
            .map(relation -> WORD + relation.getAttribute("Target")).toList();
    }

    private Stream<Element> carried() {
        return this.relations().filter(
            relation -> relation.getAttribute("Type").endsWith("/header")
                || relation.getAttribute("Type").endsWith("/footer")
        );
    }

    private Stream<Element> relations() {
        return this.reference().markup(RELATIONSHIPS).stream().flatMap(root -> Nodes.elements(root).stream());
    }

    private static String relationshipsOf(String name) {
        return WORD + "_rels/" + name.substring(WORD.length()) + ".rels";
    }

    private byte[] either(String name) {
        return this.reference().part(name).or(() -> this.bundled().part(name)).orElseThrow(
            () -> new FailedRunException("Neither reference document carries the part %s".formatted(name))
        );
    }

    private byte[] required(String name) {
        return this.reference().part(name).orElseThrow(
            () -> new FailedRunException("The reference document relates to the part %s it lacks".formatted(name))
        );
    }
}
