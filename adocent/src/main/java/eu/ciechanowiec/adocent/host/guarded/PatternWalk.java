package eu.ciechanowiec.adocent.host.guarded;

import java.util.ArrayDeque;
import java.util.BitSet;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.IntPredicate;
import java.util.stream.IntStream;

/**
 * A walk through a file name pattern beside the path it is compared with.
 *
 * <p>The walk carries every position of the path the pattern read so far can end at, rather than trying
 * one way through the pattern after another. The work is therefore bounded by the length of the pattern
 * times the length of the path, whatever the pattern holds.
 *
 * @param glob     the pattern
 * @param path     the path
 * @param closings the position of the brace that closes each brace of the pattern that is closed
 */
record PatternWalk(String glob, String path, Map<Integer, Integer> closings) {

    /**
     * The part of a pattern that stands for any number of directories, none included.
     */
    static final String ANY_DIRECTORIES = "/**/";

    private static final String ANY = "**";

    private static final char SEPARATOR = '/';

    private static final char ESCAPE = '\\';

    private static final char COMMA = ',';

    PatternWalk {
        closings = Map.copyOf(closings);
    }

    /**
     * Prepares the walk through a pattern.
     *
     * @param glob the pattern
     * @param path the path
     */
    PatternWalk(String glob, String path) {
        this(glob, path, closings(glob));
    }

    private static Map<Integer, Integer> closings(String glob) {
        Map<Integer, Integer> closings = new HashMap<>();
        Deque<Integer> opened = new ArrayDeque<>();
        IntStream.iterate(0, index -> index < glob.length(), index -> following(glob, index)).forEach(
            index -> {
                switch (glob.charAt(index)) {
                    case '{' -> opened.push(index);
                    case '}' -> Optional.ofNullable(opened.poll()).ifPresent(start -> closings.put(start, index));
                    default -> {
                    }
                }
            }
        );
        return closings;
    }

    /*
     * An escaped character is passed over together with the character that escapes it.
     */
    private static int following(String glob, int index) {
        return glob.charAt(index) == ESCAPE ? index + 2 : index + 1;
    }

    /**
     * Walks through a part of the pattern.
     *
     * @param from   the position the part starts at
     * @param to     the position after its end
     * @param starts the positions of the path the part can start at
     * @return the positions of the path the part can end at
     */
    BitSet reached(int from, int to, BitSet starts) {
        Step step = new Step(from, starts);
        while (step.next() < to) {
            step = this.after(step, to);
        }
        return step.positions();
    }

    private Step after(Step step, int to) {
        return switch (this.glob().charAt(step.next())) {
            case ESCAPE -> this.literal(new Step(Math.min(step.next() + 1, to - 1), step.positions()));
            case SEPARATOR -> this.separator(step, to);
            case '*' -> this.wildcard(step, to);
            case '?' -> new Step(step.next() + 1, this.moved(step.positions(), read -> read != SEPARATOR));
            case '[' -> this.characters(step, to);
            case '{' -> this.alternatives(step, to);
            default -> this.literal(step);
        };
    }

    private Step literal(Step step) {
        char written = this.glob().charAt(step.next());
        return new Step(step.next() + 1, this.moved(step.positions(), read -> read == written));
    }

    /*
     * The positions after one more character, for each start that such a character follows.
     */
    private BitSet moved(BitSet starts, IntPredicate accepted) {
        BitSet moved = new BitSet();
        starts.stream().filter(start -> start < this.path().length())
            .filter(start -> accepted.test(this.path().charAt(start))).forEach(start -> moved.set(start + 1));
        return moved;
    }

    private Step separator(Step step, int to) {
        int next = step.next() + ANY_DIRECTORIES.length();
        if (next > to || !this.glob().startsWith(ANY_DIRECTORIES, step.next())) {
            return this.literal(step);
        }
        BitSet entered = this.moved(step.positions(), read -> read == SEPARATOR);
        return new Step(next, entered.isEmpty() ? entered : this.directoriesFrom(entered.nextSetBit(0)));
    }

    private BitSet directoriesFrom(int first) {
        BitSet starts = new BitSet();
        starts.set(first - 1, this.path().length());
        return this.moved(starts, read -> read == SEPARATOR);
    }

    private Step wildcard(Step step, int to) {
        boolean any = step.next() + 1 < to && this.glob().startsWith(ANY, step.next());
        BitSet reached = new BitSet();
        step.positions().stream().forEach(
            start -> reached.set(start, (any ? this.path().length() : this.nameEnd(start)) + 1)
        );
        return new Step(step.next() + (any ? ANY.length() : 1), reached);
    }

    private int nameEnd(int start) {
        int end = this.path().indexOf(SEPARATOR, start);
        return end < 0 ? this.path().length() : end;
    }

    private Step characters(Step step, int to) {
        String listed = this.listed(step.next(), to);
        if (listed.isEmpty() || listed.indexOf(SEPARATOR) >= 0) {
            return this.literal(step);
        }
        ListedCharacters characters = new ListedCharacters(listed);
        return new Step(
            step.next() + listed.length() + 2,
            this.moved(step.positions(), read -> read != SEPARATOR && characters.accept(read))
        );
    }

    /*
     * What stands between the bracket and the one that closes it, or nothing when none does.
     */
    private String listed(int bracket, int to) {
        int end = this.glob().indexOf(']', bracket + 2);
        return end < 0 || end >= to ? "" : this.glob().substring(bracket + 1, end);
    }

    /*
     * Braces around a single name, and a brace that is never closed, stand for themselves.
     */
    private Step alternatives(Step step, int to) {
        int end = this.closings().getOrDefault(step.next(), to);
        List<Integer> cuts = end < to ? this.commas(step.next() + 1, end) : List.of();
        if (cuts.isEmpty()) {
            return this.literal(step);
        }
        BitSet reached = new BitSet();
        int from = step.next() + 1;
        for (int cut : cuts) {
            reached.or(this.reached(from, cut, step.positions()));
            from = cut + 1;
        }
        reached.or(this.reached(from, end, step.positions()));
        return new Step(end + 1, reached);
    }

    private List<Integer> commas(int from, int to) {
        return IntStream.iterate(from, index -> index < to, this::beyond)
            .filter(index -> this.glob().charAt(index) == COMMA).boxed().toList();
    }

    /*
     * Braces within the names are passed over as a whole.
     */
    private int beyond(int index) {
        return following(this.glob(), this.closings().getOrDefault(index, index));
    }

    /*
     * Where the walk stands: the next position of the pattern, and the positions of the path reached.
     */
    private record Step(int next, BitSet positions) {
    }
}
