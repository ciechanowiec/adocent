package eu.ciechanowiec.adocent.config;

import java.util.Locale;

/**
 * Where PDF and Word place the notes of a converted document.
 */
public enum FootnotePlacement {

    /**
     * Notes follow their markers at the bottom of each page.
     */
    FLOATING,

    /**
     * Notes follow the complete document body.
     */
    END;

    /**
     * Gives the spelling shared by configuration and the PDF extension.
     *
     * @return the lowercase configuration value
     */
    public String value() {
        return this.name().toLowerCase(Locale.ROOT);
    }
}
