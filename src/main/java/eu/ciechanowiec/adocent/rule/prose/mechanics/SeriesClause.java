package eu.ciechanowiec.adocent.rule.prose.mechanics;

import java.util.List;
import java.util.stream.IntStream;

/**
 * The words between two commas, asked whether they say something or only name it.
 *
 * <p>A word that can be a noun or a verb is taken for a verb only where the words around it decide so.
 *
 * @param words the words in the order they are written
 */
record SeriesClause(List<SeriesWord> words) {

    SeriesClause {
        words = List.copyOf(words);
    }

    /**
     * Says whether a finite verb follows the noun the words open with.
     *
     * @return whether the words hold a subject and its verb
     */
    boolean predicated() {
        int size = this.words().size();
        int head = IntStream.range(0, size).filter(at -> this.words().get(at).noun()).findFirst().orElse(size);
        return IntStream.range(head + 1, size).anyMatch(this::follows);
    }

    /**
     * Says whether one of the words is a finite verb for certain.
     *
     * @return whether such a verb stands anywhere among the words
     */
    boolean stated() {
        return this.words().stream().anyMatch(SeriesWord::surelyFinite);
    }

    /**
     * Says whether a finite verb stands between the first word and the last one.
     *
     * @return whether the words go on after their verb
     */
    boolean continued() {
        return this.stating(this.words().size() - 1);
    }

    /**
     * Says whether a finite verb stands anywhere after the first word.
     *
     * @return whether the words hold such a verb
     */
    boolean verbal() {
        return this.stating(this.words().size());
    }

    /**
     * Says whether every word is an adverb or an exclamation.
     *
     * @return whether the words only modify or exclaim
     */
    boolean adverbial() {
        return this.words().stream().allMatch(SeriesWord::adverb);
    }

    private boolean stating(int end) {
        return IntStream.range(1, end).anyMatch(
            at -> {
                SeriesWord word = this.words().get(at);
                boolean addressed = this.words().get(at - 1).pronoun() && word.finite();
                return addressed || word.surelyFinite();
            }
        );
    }

    private boolean follows(int at) {
        SeriesWord word = this.words().get(at);
        SeriesWord before = this.words().get(at - 1);
        boolean agreeing = before.token().tagged("NNS") && word.reads("VBP");
        boolean verb = word.surelyFinite() || agreeing || this.governing(at);
        boolean nonfinite = before.token().tagged("TO") || this.modifying(at);
        return verb && !nonfinite;
    }

    /*
     * A verb is followed by the article of its object or by an adverb, where a noun rarely is.
     */
    private boolean governing(int at) {
        return this.words().get(at).finite() && this.words().stream().skip(at + 1L).limit(1)
            .anyMatch(next -> next.determiner() || next.token().tagged("RB"));
    }

    /*
     * A participle before a noun describes it, as in "provided input".
     */
    private boolean modifying(int at) {
        return this.words().get(at).token().tagged("VBN") && this.words().stream().skip(at + 1L).limit(1)
            .anyMatch(next -> next.token().tagged("NN") && !next.token().tagged("RB"));
    }
}
