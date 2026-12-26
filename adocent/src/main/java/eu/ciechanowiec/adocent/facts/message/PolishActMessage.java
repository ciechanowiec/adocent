package eu.ciechanowiec.adocent.facts.message;

/**
 * Stable identities of the messages the Polish rules raise about act names and abbreviations.
 */
public enum PolishActMessage implements FindingWording {

    /**
     * An act's full title written again after its abbreviation was introduced.
     */
    ACT_RETITLED("message.polish.actAbbreviation.retitled"),

    /**
     * Letters standing for an act that has an established name.
     */
    ACT_ESTABLISHED_NAME("message.polish.actAbbreviation.establishedName"),

    /**
     * An act abbreviation introduced a second time in its scope.
     */
    ACT_INTRODUCED_AGAIN("message.polish.actAbbreviation.introducedAgain"),

    /**
     * An act abbreviation introduced only in another section.
     */
    ACT_OTHER_SECTION("message.polish.actAbbreviation.otherSection"),

    /**
     * An abbreviation of a numbered act used before its introduction.
     */
    ACT_INTRODUCE_NUMBERED("message.polish.actAbbreviation.introduceNumbered"),

    /**
     * An act abbreviation used before its introduction.
     */
    ACT_INTRODUCE("message.polish.actAbbreviation.introduce"),

    /**
     * A proper title head written without the hyphen before it.
     */
    ACT_TITLE_DASH("message.polish.actAbbreviation.titleDash"),

    /**
     * Letters of a numbered act introduced after another title.
     */
    ACT_NUMBERED_TITLE("message.polish.actAbbreviation.numberedTitle"),

    /**
     * Abbreviation letters that do not match the title before them.
     */
    ACT_LETTERS("message.polish.actAbbreviation.letters"),

    /**
     * An act abbreviation introduced with introductory wording.
     */
    ACT_WITHOUT_DALEJ("message.polish.actAbbreviation.withoutDalej"),

    /**
     * A variant of an act abbreviation that is not introduced either.
     */
    ACT_WRITE_AND_INTRODUCE("message.polish.actAbbreviation.writeAndIntroduce"),

    /**
     * A common act form written with the wrong initial case.
     */
    ACT_TYPE_HEAD("message.polish.actTypeCase.head");

    private final String id;

    PolishActMessage(String id) {
        this.id = id;
    }

    @Override
    public String id() {
        return this.id;
    }
}
