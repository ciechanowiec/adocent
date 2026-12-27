package eu.ciechanowiec.adocent.host.guarded;

import java.util.stream.IntStream;

/**
 * The characters a file name pattern lists in brackets.
 *
 * @param listed what stands between the brackets, an exclamation mark at the start excluding what follows
 */
record ListedCharacters(String listed) {

    private static final String EXCLUDING = "!";

    private static final char HYPHEN = '-';

    boolean accept(int read) {
        boolean excluding = this.listed().startsWith(EXCLUDING);
        int first = excluding ? EXCLUDING.length() : 0;
        return IntStream.iterate(first, index -> index < this.listed().length(), index -> this.lastFrom(index) + 1)
            .anyMatch(
                index -> this.listed().charAt(index) <= read && read <= this.listed().charAt(this.lastFrom(index))
            ) != excluding;
    }

    /*
     * A hyphen between two characters stands for every character from the first to the second.
     */
    private int lastFrom(int index) {
        int last = index + 2;
        return last < this.listed().length() && this.listed().charAt(index + 1) == HYPHEN ? last : index;
    }
}
