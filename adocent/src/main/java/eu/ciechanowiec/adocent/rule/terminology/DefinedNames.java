package eu.ciechanowiec.adocent.rule.terminology;

import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.rule.markup.anchor.AnchoredName;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.regex.MatchResult;
import java.util.stream.Collectors;

/**
 * The names a document defines at an anchor, whose uses keep the form of their definition.
 *
 * <p>A defined name is one term, whatever words it shares with another term. Its uses are found by
 * the dictionary forms of their words, the name of most words first, so {@code catalog} inside the
 * defined name {@code old catalog} belongs to that name and is never a lowercase form of the defined
 * name {@code Catalog}. A use joins its words as its definition does and neither starts nor ends
 * inside a hyphenated compound, so wording joined otherwise remains an ordinary term.
 *
 * <p>Each word of a use whose case is the author's choice takes the case of the definition. A
 * definition that opens its sentence may owe its capital to the sentence, so the uses whose first word
 * stands within a sentence settle the case of that letter: the case they write more often, and
 * lowercase on a tie.
 *
 * @param defined the defined names, the name of most words first
 * @param reading the reading of words in the document's language
 */
record DefinedNames(List<DefinedWords> defined, TermReading reading) {

    DefinedNames {
        defined = List.copyOf(defined);
    }

    @Override
    public List<DefinedWords> defined() {
        return List.copyOf(this.defined);
    }

    /**
     * Prepares the names a document defines for finding their uses.
     *
     * @param names   the defined names
     * @param reading the reading of words in the document's language
     * @return the prepared names
     */
    static DefinedNames of(List<AnchoredName> names, TermReading reading) {
        List<DefinedWords> defined = names.stream()
            .map(name -> DefinedWords.of(name, reading))
            .filter(name -> !name.words().isEmpty())
            .sorted(Comparator.comparingInt((DefinedWords name) -> name.words().size()).reversed())
            .toList();
        return new DefinedNames(defined, reading);
    }

    /**
     * Finds the uses of the defined names on one line, from its start to its end.
     *
     * @param line the line, masked down to author wording
     * @param cut  the cutting of the line, whose text has its quotations blanked out
     * @return the uses, in the order the line writes them
     */
    List<DefinedUse> uses(SourceLine line, TermCut cut) {
        if (this.defined().isEmpty()) {
            return List.of();
        }
        List<MatchResult> words = TermCut.WRITTEN_WORD.matcher(cut.text()).results().toList();
        List<Optional<String>> lemmas = words.stream().map(word -> this.reading().lemma(word.group(1))).toList();
        LineWords written = new LineWords(line, cut, words, lemmas);
        List<DefinedUse> found = new ArrayList<>();
        int index = 0;
        while (index < words.size()) {
            Optional<DefinedUse> use = written.useAt(this.defined(), index);
            use.ifPresent(found::add);
            index += use.map(used -> used.words().size()).orElse(1);
        }
        return List.copyOf(found);
    }

    /**
     * Gives the form each defined name takes, once its uses have settled a capital its sentence may
     * have given it.
     *
     * @param uses every use of a defined name in the document
     * @return the form of each defined name
     */
    Map<AnchoredName, String> forms(List<DefinedUse> uses) {
        return this.defined().stream().map(DefinedWords::name).distinct()
            .collect(Collectors.toMap(Function.identity(), name -> settled(name, uses)));
    }

    private static String settled(AnchoredName name, List<DefinedUse> uses) {
        List<String> firsts = uses.stream()
            .filter(use -> use.name().equals(name) && use.chosenFirst())
            .map(use -> TermWord.shape(use.words().getFirst().written()))
            .toList();
        long capitals = firsts.stream().filter("C"::equals).count();
        long lowercase = firsts.stream().filter("l"::equals).count();
        boolean lowered = name.sentenceInitial() && capitals <= lowercase;
        return lowered ? lowered(name.name()) : name.name();
    }

    private static String lowered(String written) {
        int first = written.codePointAt(0);
        return new String(Character.toChars(first)).toLowerCase(Locale.ROOT)
            + written.substring(Character.charCount(first));
    }

    /**
     * The words one line writes, read for the uses of defined names.
     *
     * @param line   the line, masked down to author wording
     * @param cut    the cutting of the line, whose text has its quotations blanked out
     * @param words  the words of the line, in the order the line writes them
     * @param lemmas the dictionary form of each word, empty for a word that is no part of a term
     */
    private record LineWords(
        SourceLine line, TermCut cut, List<MatchResult> words, List<Optional<String>> lemmas
    ) {

        LineWords {
            words = List.copyOf(words);
            lemmas = List.copyOf(lemmas);
        }

        @Override
        public List<MatchResult> words() {
            return List.copyOf(this.words);
        }

        @Override
        public List<Optional<String>> lemmas() {
            return List.copyOf(this.lemmas);
        }

        /*
         * The defined name of most words written from the given word of the line on.
         */
        private Optional<DefinedUse> useAt(List<DefinedWords> defined, int at) {
            return defined.stream()
                .filter(name -> name.writtenAt(this.cut().text(), this.words(), this.lemmas(), at))
                .findFirst()
                .map(
                    name -> new DefinedUse(
                        this.line(), name.name(), this.words().subList(at, at + name.words().size()).stream()
                            .map(word -> UseWord.of(word, this.cut()))
                            .toList()
                    )
                );
        }
    }
}
