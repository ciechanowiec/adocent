package eu.ciechanowiec.adocent.config;

import java.util.Map;

/**
 * One named set of document attributes a conversion writes an output of its own for.
 *
 * <p>The attributes are what tells one output of the document from another: the document chooses what
 * it holds by testing them with its own conditionals, so a profile adds nothing to the document but
 * the attributes it sets. Each of them outranks a declaration of the same attribute in the document,
 * because a profile that the document could undo would not decide what the output holds.
 *
 * <p>The name is part of every file the profile writes, which the configuration schema keeps safe to
 * write into a file name.
 *
 * @param name       the name the profile is declared under
 * @param attributes the attributes the profile sets, each by its name
 */
public record ConversionProfile(String name, Map<String, String> attributes) {

    /**
     * Keeps an unchangeable copy of the attributes.
     */
    public ConversionProfile {
        attributes = Map.copyOf(attributes);
    }

    /**
     * Gives what the name of every output of the profile carries after the name of the document.
     *
     * @return a hyphen followed by the name of the profile
     */
    public String suffix() {
        return "-" + this.name();
    }
}
