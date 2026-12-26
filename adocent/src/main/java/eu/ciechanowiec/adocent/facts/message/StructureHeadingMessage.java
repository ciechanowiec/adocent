package eu.ciechanowiec.adocent.facts.message;

/**
 * Stable identities of the messages the structure rules raise about headings and section bodies.
 */
public enum StructureHeadingMessage implements FindingWording {

    /**
     * A heading ending in a closing mark, named in the instrumental case in Polish.
     */
    CLOSING_MARK("message.structure.headingPunctuation.mark"),

    /**
     * A heading longer than the cap in words.
     */
    LONG_HEADING("message.structure.headingLength.words"),

    /**
     * A heading opening with a typed number or label.
     */
    TYPED_LABEL("message.structure.headingNumber.label"),

    /**
     * A heading nested deeper than the cap.
     */
    DEEP_HEADING("message.structure.sectionNesting.depth"),

    /**
     * The only subsection of a section.
     */
    LONE_SUBSECTION("message.structure.loneSubsection.lone"),

    /**
     * A section holding more subsections than the cap.
     */
    MANY_SUBSECTIONS("message.structure.siblingSections.count"),

    /**
     * A heading repeating an earlier heading of its level.
     */
    DUPLICATE_HEADING("message.structure.duplicateHeading.repeated"),

    /**
     * A heading written as a finite clause.
     */
    FINITE_CLAUSE("message.structure.declarativeHeading.clause"),

    /**
     * A heading written as a clause opening with a conjunction.
     */
    SUBORDINATE_CLAUSE("message.structure.declarativeHeading.subordinate"),

    /**
     * A heading asking a question.
     */
    QUESTION("message.structure.declarativeHeading.question"),

    /**
     * A section body longer than the cap in words.
     */
    LONG_SECTION_BODY("message.structure.sectionBodyLength.words"),

    /**
     * A subsection outweighing the next largest of its siblings beyond the ratio.
     */
    DOMINANT_SUBSECTION("message.structure.dominantSubsection.words");

    private final String id;

    StructureHeadingMessage(String id) {
        this.id = id;
    }

    @Override
    public String id() {
        return this.id;
    }
}
