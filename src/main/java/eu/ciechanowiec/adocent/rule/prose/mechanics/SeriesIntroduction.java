package eu.ciechanowiec.adocent.rule.prose.mechanics;

/**
 * The words before a comma, judged as an introduction to what follows it.
 *
 * <p>An introduction opens with a word such as "when", or it is an adverb, an expression of time or a
 * participle phrase. A preposition can also open a whole clause that a series ends, as in "In the bag we
 * keep a torch, a map and a radio", and such words introduce nothing.
 *
 * @param part    the words before the comma
 * @param next    the words after the comma
 * @param last    the words after the conjunction
 * @param leading whether the words before the comma open their sentence
 */
record SeriesIntroduction(SeriesPart part, SeriesPart next, SeriesPart last, boolean leading) {

    private static final int LONGEST_TIME = 4;

    /**
     * Says whether the words introduce what follows the comma.
     *
     * @return whether they are no item of a series
     */
    boolean introduces() {
        return this.opened() || this.interrupts() || this.adverbial() || this.phrased();
    }

    /**
     * Says whether the words are inserted between two commas inside a clause.
     *
     * @return whether they open with a word that sets them off and a verb follows the conjunction
     */
    boolean interrupts() {
        return !this.leading() && this.settingOff() && this.last().clause().predicated();
    }

    boolean settingOff() {
        return SeriesWords.SETTING_OFF.contains(this.part().opening());
    }

    private boolean opened() {
        boolean conceding = this.part().length() > 1 && "no matter".equals(
            "%s %s".formatted(this.part().opening(), this.part().word(1))
        );
        boolean set = this.leading() && this.settingOff() && !this.goesOn();
        return conceding || set;
    }

    private boolean goesOn() {
        boolean preposition = SeriesWords.PREPOSITIONS.contains(this.part().opening());
        boolean followed = this.next().first().determiner() && !this.last().clause().predicated();
        return preposition && followed && this.part().clause().continued();
    }

    private boolean adverbial() {
        boolean connective = this.part().length() == 1 && SeriesWords.CONNECTIVES.contains(this.part().opening());
        boolean adverbs = this.part().clause().adverbial()
            && !this.next().first().token().tagged("RB");
        return connective || adverbs;
    }

    private boolean phrased() {
        return this.timed() || this.participial();
    }

    private boolean timed() {
        boolean time = SeriesWords.TIMES.contains(this.part().closing()) && this.part().length() <= LONGEST_TIME;
        boolean verbal = this.part().clause().stated() || this.part().clause().verbal();
        return time && !verbal && !this.next().last().token().tagged("NNP");
    }

    private boolean participial() {
        return this.leading() && this.part().length() > 1 && this.participle() && this.stated();
    }

    private boolean participle() {
        SeriesWord first = this.part().first();
        boolean participle = first.token().tagged("VBG") || first.token().tagged("VBN");
        return participle && !first.token().tagged("VBP");
    }

    private boolean stated() {
        boolean closed = this.last().read().size() > 2 && this.last().last().finite();
        return closed || this.last().clause().predicated();
    }
}
