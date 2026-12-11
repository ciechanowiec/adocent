package eu.ciechanowiec.adocent.facts.term;

import java.util.Arrays;

/**
 * Stable identities for Polish legal wording instructions and contextual qualifications.
 */
public enum LegalProseWording implements FixedWording {

    /**
     * The expression and its proposed Polish wording.
     */
    REPLACEMENT("legal.prose.replacement"),

    /**
     * The event from which an effect runs.
     */
    BEGINNING("legal.prose.beginning"),

    /**
     * The complete name of a legal institution.
     */
    EXACT_NAME("legal.prose.exactName"),

    /**
     * Later amendments belong in individually named source fields.
     */
    AMENDMENTS_UNNAMED("legal.prose.amendmentsUnnamed"),

    /**
     * Consolidation belongs in the source record.
     */
    BELONGS_IN_RECORD("legal.prose.belongsInRecord"),

    /**
     * Journal abbreviations retain their canonical spaces.
     */
    JOURNAL_SPACING("legal.prose.journalSpacing"),

    /**
     * A journal address repaired without inferring any of its components.
     */
    JOURNAL_ADDRESS("legal.prose.journalAddress"),

    /**
     * The one catalogued form of a journal address that cannot be repaired.
     */
    JOURNAL_FORM("legal.prose.journalForm"),

    /**
     * The catalogued forms of a journal address that cannot be repaired.
     */
    JOURNAL_FORMS("legal.prose.journalForms"),

    /**
     * An issue number written for a year without numbered issues.
     */
    JOURNAL_ISSUE("legal.prose.journalIssue"),

    /**
     * A shorthand for the following units, which a range replaces.
     */
    EXPLICIT_RANGE("legal.prose.explicitRange"),

    /**
     * A marginal number does not establish a page locator.
     */
    MARGINAL_NUMBER("legal.prose.marginalNumber"),

    /**
     * A written date already identifies the day.
     */
    DATE_LEAD_IN("legal.prose.dateLeadIn");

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
