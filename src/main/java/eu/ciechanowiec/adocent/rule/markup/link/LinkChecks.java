package eu.ciechanowiec.adocent.rule.markup.link;

import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import lombok.experimental.UtilityClass;

/**
 * Every markup rule about a link or an image.
 *
 * <p>The batch exists so that no one type has to name every markup rule.
 */
@UtilityClass
public final class LinkChecks {

    /**
     * Gives every rule of the batch.
     *
     * @return the rules, each ready to read a document
     */
    public static List<BuiltInCheck> all() {
        return List.of(new LinkText(), new ExternalLinkTarget(), new AltText(), new FigureCaption());
    }
}
