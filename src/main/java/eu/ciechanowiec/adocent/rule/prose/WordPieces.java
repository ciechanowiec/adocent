package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * The vocabulary of an embedding model, which reads a sentence as the numbers of its pieces.
 *
 * <p>A word the vocabulary does not carry whole is cut into the longest pieces it does carry, each
 * piece after the first marked as a continuation, and a word no cut fits is read as the one unknown
 * piece. Before the cut, the text is lowered, stripped of its accents, and split so that every
 * punctuation mark stands as a piece of its own, which is how the model was trained to read. The
 * pieces stand between the classifier and the separator markers the model expects.
 *
 * @param vocabulary the number of every piece, by the piece as written
 */
record WordPieces(Map<String, Long> vocabulary) {

    private static final String CLASSIFIER = "[CLS]";

    private static final String SEPARATOR = "[SEP]";

    private static final String UNKNOWN = "[UNK]";

    private static final String CONTINUATION = "##";

    private static final int MARKERS = 2;

    private static final int MOST_PIECES = 256;

    private static final int LONGEST_WORD = 100;

    private static final Set<Integer> PUNCTUATION_TYPES = Set.of(
        (int) Character.CONNECTOR_PUNCTUATION, (int) Character.DASH_PUNCTUATION,
        (int) Character.START_PUNCTUATION, (int) Character.END_PUNCTUATION,
        (int) Character.INITIAL_QUOTE_PUNCTUATION, (int) Character.FINAL_QUOTE_PUNCTUATION,
        (int) Character.OTHER_PUNCTUATION
    );

    private static final List<int[]> ASCII_PUNCTUATION = List.of(
        new int[] {'!', '/'}, new int[] {':', '@'}, new int[] {'[', '`'}, new int[] {'{', '~'}
    );

    WordPieces {
        vocabulary = Map.copyOf(vocabulary);
    }

    /**
     * Reads a vocabulary file, one piece per line numbered from zero.
     *
     * @param file the vocabulary file
     * @return the vocabulary
     * @throws FailedRunException when the file cannot be read or lacks one of the markers
     */
    static WordPieces of(Path file) {
        List<String> lines = lines(file);
        Map<String, Long> numbered = IntStream.range(0, lines.size())
            .boxed()
            .collect(Collectors.toMap(lines::get, Integer::longValue, (first, _) -> first));
        Stream.of(CLASSIFIER, SEPARATOR, UNKNOWN)
            .filter(marker -> !numbered.containsKey(marker))
            .findFirst()
            .ifPresent(
                marker -> {
                    throw new FailedRunException("The vocabulary %s names no %s piece".formatted(file, marker));
                }
            );
        return new WordPieces(numbered);
    }

    /**
     * Reads a text as the numbers of its pieces, between the two markers.
     *
     * @param text the text
     * @return the numbers, at most the count the model reads
     */
    List<Long> ids(String text) {
        List<Long> pieces = words(text).stream()
            .flatMap(word -> this.pieces(word).stream())
            .limit(MOST_PIECES - MARKERS)
            .toList();
        return Stream.of(List.of(this.number(CLASSIFIER)), pieces, List.of(this.number(SEPARATOR)))
            .flatMap(List::stream)
            .toList();
    }

    private List<Long> pieces(String word) {
        return word.length() > LONGEST_WORD ? List.of(this.number(UNKNOWN)) : this.cut(word);
    }

    private List<Long> cut(String word) {
        List<Long> numbers = new ArrayList<>();
        int start = 0;
        while (start < word.length()) {
            Optional<Piece> piece = this.longest(word, start);
            if (piece.isEmpty()) {
                return List.of(this.number(UNKNOWN));
            }
            numbers.add(piece.get().number());
            start = piece.get().end();
        }
        return List.copyOf(numbers);
    }

    private Optional<Piece> longest(String word, int start) {
        String prefix = start > 0 ? CONTINUATION : "";
        return IntStream.iterate(word.length(), end -> end > start, end -> end - 1)
            .boxed()
            .map(end -> new Piece(this.vocabulary().getOrDefault(prefix + word.substring(start, end), -1L), end))
            .filter(piece -> piece.number() >= 0)
            .findFirst();
    }

    private long number(String piece) {
        return Optional.ofNullable(this.vocabulary().get(piece))
            .orElseThrow(() -> new FailedRunException("The vocabulary names no %s piece".formatted(piece)));
    }

    private static List<String> words(String text) {
        String lowered = Normalizer.normalize(text.toLowerCase(Locale.ROOT), Normalizer.Form.NFD);
        List<String> words = new ArrayList<>();
        StringBuilder word = new StringBuilder();
        lowered.codePoints().filter(point -> Character.getType(point) != Character.NON_SPACING_MARK).forEach(
            point -> collected(words, word, point)
        );
        flushed(words, word);
        return List.copyOf(words);
    }

    private static void collected(List<String> words, StringBuilder word, int point) {
        if (Character.isWhitespace(point) || Character.isISOControl(point)) {
            flushed(words, word);
        } else if (punctuation(point)) {
            flushed(words, word);
            words.add(Character.toString(point));
        } else {
            word.appendCodePoint(point);
        }
    }

    private static void flushed(List<String> words, StringBuilder word) {
        if (!word.isEmpty()) {
            words.add(word.toString());
            word.setLength(0);
        }
    }

    private static boolean punctuation(int point) {
        return ASCII_PUNCTUATION.stream().anyMatch(range -> point >= range[0] && point <= range[1])
            || PUNCTUATION_TYPES.contains(Character.getType(point));
    }

    private static List<String> lines(Path file) {
        try {
            return Files.readAllLines(file);
        } catch (IOException exception) {
            throw new FailedRunException(
                "The vocabulary %s could not be read: %s".formatted(file, exception.getMessage()), exception
            );
        }
    }

    private record Piece(long number, int end) {
    }
}
