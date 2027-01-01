package eu.ciechanowiec.adocent.document.inline;

import lombok.experimental.UtilityClass;

/**
 * The words written between the brackets of a link.
 */
@UtilityClass
public final class LinkWording {

    /**
     * One character of the words or one bracketed role, as in {@code [.abbr]#Acas#}, whose closing
     * bracket is not the one closing the link.
     *
     * <p>A role is read whole only while a later bracket is left to close the link. The words are then
     * repeated possessively, without going back over them, so their length costs no stack.
     */
    public static final String ELEMENT = "(?:\\[[^]\\[]*](?=[^]]*])|[^]])";
}
