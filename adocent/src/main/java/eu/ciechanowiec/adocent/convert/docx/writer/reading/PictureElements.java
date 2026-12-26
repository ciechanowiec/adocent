package eu.ciechanowiec.adocent.convert.docx.writer.reading;

import eu.ciechanowiec.adocent.convert.docx.writer.body.Inlines;
import eu.ciechanowiec.adocent.convert.docx.writer.content.Division;
import eu.ciechanowiec.adocent.convert.docx.writer.content.Figure;
import eu.ciechanowiec.adocent.convert.docx.writer.content.Picture;
import eu.ciechanowiec.adocent.convert.docx.writer.picture.StatedSize;
import eu.ciechanowiec.adocent.convert.docx.writer.xml.Nodes;
import eu.ciechanowiec.adocent.host.FailedRunException;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.experimental.UtilityClass;
import org.w3c.dom.Element;

/**
 * The readings of the DocBook elements that show a picture: figures, informal figures and pictures in
 * running text.
 *
 * <p>Each holds a media object, read as the picture its image data points at, with the size the image
 * data states and the text of the phrase of its text object as its alternative text. A figure is read
 * with its title as its caption, and an informal figure, or a figure whose title holds nothing, with
 * none. A figure is kept under its identifier. A media object that points at no picture stops the
 * conversion.
 */
@UtilityClass
final class PictureElements {

    private static final String MEDIA = "mediaobject";

    /**
     * Gives the readings of the family that stand between blocks.
     *
     * @return the readings, under the local names of their elements
     */
    static Map<String, BlockElement> blocks() {
        BlockElement figure = (element, reading) -> List.of(
            new Division(
                Nodes.identity(element),
                List.of(new Figure(picture(media(element), reading), caption(element, reading)))
            )
        );
        return Map.ofEntries(Map.entry("figure", figure), Map.entry("informalfigure", figure));
    }

    /**
     * Gives the readings of the family that stand in running text.
     *
     * @return the readings, under the local names of their elements
     */
    static Map<String, InlineElement> inlines() {
        return Map.of("inlinemediaobject", (element, reading) -> Inlines.of(picture(element, reading)));
    }

    private static Element media(Element figure) {
        return Nodes.child(figure, MEDIA).orElseThrow(
            () -> new FailedRunException(
                "The DOCX writer cannot convert the DocBook <%s> that holds no <%s>"
                    .formatted(figure.getLocalName(), MEDIA)
            )
        );
    }

    private static Optional<Inlines> caption(Element figure, Reading reading) {
        return Nodes.child(figure, "title").map(title -> reading.inlines(title).trimmed())
            .filter(title -> !title.isEmpty());
    }

    private static Picture picture(Element media, Reading reading) {
        Element data = Nodes.child(media, "imageobject").flatMap(image -> Nodes.child(image, "imagedata"))
            .orElseThrow(() -> new FailedRunException("The DocBook holds a picture with no <imagedata>"));
        String name = Nodes.attribute(data, "fileref").orElseThrow(
            () -> new FailedRunException("The DocBook holds an <imagedata> that points at no picture")
        );
        Inlines alternative = Nodes.child(media, "textobject").flatMap(text -> Nodes.child(text, "phrase"))
            .map(phrase -> reading.inlines(phrase).trimmed()).orElse(Inlines.empty());
        return new Picture(
            name, alternative, StatedSize.of(Nodes.attribute(data, "width"), Nodes.attribute(data, "depth"))
        );
    }
}
