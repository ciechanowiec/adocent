package eu.ciechanowiec.adocent.rule.terminology;

/**
 * What the dictionary of the document's language says about one word of a term.
 */
enum TermSense {

    /**
     * The dictionary doesn't know the word, as it doesn't know most names.
     */
    UNKNOWN,

    /**
     * The dictionary knows the word, but not as a common noun or adjective.
     */
    OTHER,

    /**
     * The dictionary reads the word as a common noun or adjective, and never as a verb.
     */
    COMMON,

    /**
     * The dictionary reads the word as a common noun or adjective, and also as a verb, as it reads
     * "use" or "record".
     */
    ACTION
}
