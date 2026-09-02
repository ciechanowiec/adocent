package eu.ciechanowiec.adocent.rule.source;

/**
 * What came of searching an archived source for a quote taken from it.
 *
 * <p>The four outcomes are what the three rules about quotes are for. A quote that is there is
 * nothing anyone needs to hear about. A quote that is not there in text read straight out of the
 * source is support that has broken since the claim was written. A quote in a source no text came
 * out of, and a quote missing from text recognized in a picture or in the rendered pages of a
 * document, are both readings the author has to make by eye, and they are kept apart because one says the search never
 * ran and the other says it
 * ran over evidence that drops characters.
 */
enum QuoteOutcome {

    /**
     * The quote is in the text of the source.
     */
    VERIFIED,

    /**
     * The quote is not in text read straight out of the source.
     */
    MISSING,

    /**
     * No text came out of the source at all.
     */
    UNREADABLE,

    /**
     * The quote is not in the text recognized in a picture or in rendered pages.
     */
    UNRECOGNIZED
}
