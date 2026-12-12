package eu.ciechanowiec.adocent.convert.docx.writer.look;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * One kind of character formatting running text can stand inside.
 *
 * <p>Each kind is written as the run property it consists of. Italics and bold are written with
 * their complex-script counterparts beside them, as a word processor writes them.
 */
public enum Formatting {

    /**
     * Emphasized text, set in italics.
     */
    EMPHASIS("i", "<w:i />", true),

    /**
     * Strongly emphasized text, set in bold.
     */
    STRONG("b", "<w:b />", true),

    /**
     * Struck-through text.
     */
    STRIKEOUT("strike", "<w:strike />", false),

    /**
     * Underlined text.
     */
    UNDERLINE("u", "<w:u w:val=\"single\" />", false),

    /**
     * Text raised above the line.
     */
    SUPERSCRIPT("vertAlign", "<w:vertAlign w:val=\"superscript\" />", false),

    /**
     * Text lowered below the line.
     */
    SUBSCRIPT("vertAlign", "<w:vertAlign w:val=\"subscript\" />", false);

    private static final String COMPLEX = "Cs";

    /*
     * The formatting each role of an emphasis that asks for more than plain emphasis asks for.
     */
    private static final Map<String, Formatting> ROLES = Map.of(
        "strong", STRONG, "bold", STRONG, "strikethrough", STRIKEOUT, "underline", UNDERLINE
    );

    private final String name;

    private final String markup;

    private final boolean complex;

    Formatting(String name, String markup, boolean complex) {
        this.name = name;
        this.markup = markup;
        this.complex = complex;
    }

    /**
     * Gives the run properties the formatting consists of.
     *
     * @return the properties, in the order they are written in
     */
    List<RunProperty> properties() {
        RunProperty property = new RunProperty(this.name, this.markup);
        return this.complex
            ? List.of(property, new RunProperty(this.name + COMPLEX, "<w:%s%s />".formatted(this.name, COMPLEX)))
            : List.of(property);
    }

    /**
     * Names the formatting a role of a DocBook emphasis asks for.
     *
     * <p>A role naming bold or strong text, a strikethrough or an underline asks for that formatting,
     * and every other role, or none, asks for plain emphasis.
     *
     * @param role the role the emphasis carries, or nothing when it carries none
     * @return the formatting the emphasis is written with
     */
    public static Formatting emphasized(Optional<String> role) {
        return role.map(name -> ROLES.getOrDefault(name, EMPHASIS)).orElse(EMPHASIS);
    }
}
