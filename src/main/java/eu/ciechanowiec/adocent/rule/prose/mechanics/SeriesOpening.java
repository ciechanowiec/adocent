package eu.ciechanowiec.adocent.rule.prose.mechanics;

import java.util.stream.IntStream;

/**
 * The words before the first comma of an apparent series, judged as its first item.
 *
 * <p>The comma after an introduction, a clause or an appositive looks like the first comma of a series:
 * {@code Last night, the pump and the valve failed.} joins two subjects and lists nothing. The words on
 * both sides of the comma and their parts of speech tell the two apart. Where a sentence with a single
 * comma allows both readings, it isn't taken for a series, because the comma asked for would break a
 * correct sentence. Two or more commas are evidence enough that a verb after the last item doesn't cancel.
 *
 * @param introduction the words before the comma, with the words the comma parts them from
 * @param named        whether the words before them do nothing but name something, so that they can rename it
 * @param several      whether the series has further items between commas, none of them a clause
 */
record SeriesOpening(SeriesIntroduction introduction, boolean named, boolean several) {

    /**
     * Says whether the words end with the first item of a series.
     *
     * @return whether the comma after them separates items
     */
    boolean lists() {
        boolean described = this.pairs() || this.renames() || this.qualified() || this.precedesPredicate();
        return !described && !this.introduction().introduces() && !this.parted();
    }

    /**
     * Says whether the words stand between two commas that set them off, so no series runs across them.
     *
     * @return whether the search for the start of the series ends here
     */
    boolean setsOff() {
        boolean marked = this.introduction().settingOff() || this.determined();
        boolean aside = this.precedesPredicate() || this.introduction().interrupts();
        return !this.introduction().leading() && marked && aside;
    }

    private SeriesPart part() {
        return this.introduction().part();
    }

    private SeriesPart next() {
        return this.introduction().next();
    }

    private SeriesPart last() {
        return this.introduction().last();
    }

    private boolean determined() {
        return SeriesWords.DETERMINERS.contains(this.part().opening());
    }

    /*
     * A comma parts two clauses when what follows it says something of its own, unless the words before
     * it only name the first of the things it is said of.
     */
    private boolean parted() {
        boolean clausal = this.next().clause().predicated();
        boolean followed = this.last().clause().predicated() && !this.names();
        return !this.several() && (clausal || followed);
    }

    private boolean names() {
        boolean numbers = this.part().last().token().tagged("CD") && this.next().first().token().tagged("CD");
        return !this.part().clause().stated() && (numbers || this.part().last().noun());
    }

    /*
     * Two things are counted and then told apart, as in "two roles, a buyer and a seller".
     */
    private boolean pairs() {
        return !this.last().clause().predicated() && IntStream.range(0, this.part().length())
            .filter(at -> SeriesWords.PAIRS.contains(this.part().word(at)))
            .anyMatch(at -> this.part().nominal(at + 1));
    }

    /*
     * A name is followed by the roles of whoever bears it.
     */
    private boolean renames() {
        int length = this.part().length();
        boolean bare = length == 1 || !SeriesWords.DETERMINERS.contains(this.part().word(length - 2));
        boolean roles = this.next().first().determiner() && this.last().first().determiner();
        return bare && roles && this.part().named();
    }

    /*
     * Two adverbs after a clause qualify it, as in "The law binds the buyer, directly or indirectly".
     */
    private boolean qualified() {
        boolean adverbs = this.next().clause().adverbial() && this.last().clause().adverbial();
        return adverbs && !this.part().last().token().tagged("RB");
    }

    /*
     * Two verbs after a name are its predicate, as in "The queue, a simple list, grows and shrinks", and
     * two after a clause without a verb are the main clause, as in "The work done, stop and rest".
     */
    private boolean precedesPredicate() {
        boolean single = this.next().read().size() == 1 && this.last().read().size() == 1;
        return single && !this.part().last().finite() && this.interrupted();
    }

    private boolean interrupted() {
        return this.absolute() || this.apposed();
    }

    private boolean absolute() {
        boolean opening = this.introduction().leading() && this.part().length() > 1;
        return opening && this.verbless() && this.both("VB");
    }

    private boolean verbless() {
        SeriesWord end = this.part().last();
        boolean described = end.token().tagged("VBN") || end.token().tagged("JJ");
        boolean verbal = this.part().clause().stated() || this.part().first().reads("VB");
        return described && !end.token().tagged("NN") && !verbal;
    }

    private boolean apposed() {
        boolean renaming = this.determined() && !this.part().clause().stated();
        boolean aside = renaming || this.introduction().settingOff();
        return this.named() && aside && this.finite();
    }

    private boolean finite() {
        return this.both("VBZ") || this.both("VBD");
    }

    private boolean both(String tag) {
        return this.next().first().reads(tag) && this.last().first().reads(tag);
    }
}
