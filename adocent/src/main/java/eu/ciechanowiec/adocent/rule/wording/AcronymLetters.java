package eu.ciechanowiec.adocent.rule.wording;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * A bounded frontier of word-to-letter matches, with optional interior linking words.
 *
 * <p>Each word advances the frontier once. Equal letter positions reached by different choices of
 * linking words share one state, so the matcher never enumerates linking-word subsets. Each word
 * supplies letters to one acronym part, preserving the boundaries of a hyphenated acronym.
 *
 * @param words   the full wording to match
 * @param parts   the consecutive parts of the acronym
 * @param linking the interior words that may supply no letter
 */
record AcronymLetters(List<String> words, List<String> parts, Set<String> linking) {

    private static final String VOWELS = "aąeęioóuy";

    AcronymLetters {
        words = List.copyOf(words);
        parts = List.copyOf(parts);
        linking = Set.copyOf(linking);
    }

    boolean matches() {
        if (this.words().size() == 1) {
            String word = this.words().getFirst();
            String letters = this.parts().getFirst();
            return this.parts().size() == 1 && supplies(word, letters)
                && !word.regionMatches(true, 0, letters, 0, letters.length());
        }
        Frontier first = new Frontier(0, Set.of(new Position(0, 0)));
        return Stream.iterate(first, this::next).skip(this.words().size()).findFirst().orElseThrow()
            .positions().contains(new Position(this.parts().size(), 0));
    }

    private Frontier next(Frontier before) {
        Set<Position> positions = before.positions().stream().flatMap(position -> this.next(position, before.word()))
            .collect(Collectors.toUnmodifiableSet());
        return new Frontier(before.word() + 1, positions);
    }

    private Stream<Position> next(Position before, int word) {
        boolean optional = word > 0 && word < this.words().size() - 1 && this.linking().contains(
            this.words().get(word)
        );
        return Stream.concat(
            optional ? Stream.of(before) : Stream.empty(), this.supplied(before, this.words().get(word))
        );
    }

    private Stream<Position> supplied(Position before, String word) {
        if (before.part() == this.parts().size()) {
            return Stream.empty();
        }
        String part = this.parts().get(before.part());
        int limit = before.letter() + Math.min(part.length() - before.letter(), word.length());
        return IntStream.rangeClosed(before.letter() + 1, limit)
            .filter(end -> supplies(word, part.substring(before.letter(), end)))
            .mapToObj(
                end -> end == part.length() ? new Position(before.part() + 1, 0) : new Position(before.part(), end)
            );
    }

    /* Every supplied fragment starts at its word's first letter, then permits interior consonants. */
    private static boolean supplies(String word, String letters) {
        return letters.length() <= word.length() && IntStream.rangeClosed(1, letters.length())
            .filter(run -> word.regionMatches(true, 0, letters, 0, run))
            .anyMatch(run -> inside(word.substring(run), letters.substring(run)));
    }

    private static boolean inside(String word, String letters) {
        String lowered = word.toLowerCase(Locale.ROOT);
        return IntStream.range(0, letters.length()).reduce(
            0, (position, index) -> advanced(lowered, letters.substring(index, index + 1), position)
        ) >= 0;
    }

    private static int advanced(String word, String letter, int position) {
        String lowered = letter.toLowerCase(Locale.ROOT);
        int found = position < 0 ? -1 : word.indexOf(lowered, position);
        return !VOWELS.contains(lowered) && found >= 0 ? found + 1 : -1;
    }

    private record Frontier(int word, Set<Position> positions) {
    }

    private record Position(int part, int letter) {
    }
}
