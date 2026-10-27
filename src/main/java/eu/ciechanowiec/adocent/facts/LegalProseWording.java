package eu.ciechanowiec.adocent.facts;

import java.util.Arrays;

/** Stable identities for Polish legal wording instructions and contextual qualifications. */
public enum LegalProseWording implements FixedWording {

    /** The expression and its proposed Polish wording. */
    REPLACEMENT("legal.prose.replacement"),

    /** The event from which an effect runs. */
    BEGINNING("legal.prose.beginning"),

    /** The complete name of a legal institution. */
    EXACT_NAME("legal.prose.exactName");

    private final String id;

    LegalProseWording(String id) {
        this.id = id;
    }

    @Override
    public String id() {
        return this.id;
    }

    /**
     * Resolves the stable identity stored in the legal notation catalog.
     *
     * @param identifier the catalog reference
     * @return the declared concept
     */
    public static LegalProseWording identified(String identifier) {
        return Arrays.stream(values()).filter(wording -> wording.id().equals(identifier)).findFirst().orElseThrow();
    }
}
