package eu.ciechanowiec.adocent.rule.prose.mechanics;

import eu.ciechanowiec.adocent.rule.prose.grammar.TaggedToken;
import java.util.List;
import java.util.Locale;
import java.util.stream.IntStream;

/**
 * The words between two commas of a sentence, or beside its last conjunction, with their readings.
 *
 * <p>The engine can divide a written word, such as a file name, into several, so the words as written and
 * their readings are kept apart.
 *
 * @param written the words as written
 * @param read    the readings of the words
 */
record SeriesPart(List<String> written, List<SeriesWord> read) {

    SeriesPart {
        written = List.copyOf(written);
        read = List.copyOf(read);
    }

    static SeriesPart of(List<String> written, List<TaggedToken> tokens) {
        return new SeriesPart(written, tokens.stream().map(SeriesWord::new).toList());
    }

    SeriesClause clause() {
        return new SeriesClause(this.read());
    }

    int length() {
        return this.written().size();
    }

    String word(int at) {
        return this.written().get(at).toLowerCase(Locale.ROOT);
    }

    String opening() {
        return this.word(0);
    }

    String closing() {
        return this.word(this.length() - 1);
    }

    SeriesWord first() {
        return this.read().getFirst();
    }

    SeriesWord last() {
        return this.read().getLast();
    }

    /**
     * Says whether the last word is a name, known to the engine or only capitalized inside the sentence.
     *
     * @return whether the words end with a name
     */
    boolean named() {
        boolean capitalized = Character.isUpperCase(this.written().getLast().codePointAt(0));
        boolean unknown = this.last().unknown() && this.length() > 1;
        return capitalized && (this.last().token().tagged("NNP") || unknown);
    }

    /**
     * Says whether the words name something without saying anything of it.
     *
     * @return whether they end with a noun and hold no verb
     */
    boolean naming() {
        return this.last().noun() && !this.clause().stated() && !this.first().reads("VB");
    }

    /**
     * Says whether every word from one place to the end belongs to the name of one thing.
     *
     * @param from the place of the first word to read
     * @return whether nothing but a noun and what describes it stands there
     */
    boolean nominal(int from) {
        return this.length() == this.read().size() && IntStream.range(from, this.length())
            .allMatch(at -> this.read().get(at).describing() || "of".equals(this.word(at)));
    }
}
