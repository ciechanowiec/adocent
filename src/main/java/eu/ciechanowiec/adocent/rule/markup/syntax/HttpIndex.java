package eu.ciechanowiec.adocent.rule.markup.syntax;

import java.util.function.IntPredicate;
import java.util.regex.Pattern;

/**
 * Precomputed line and character facts of one byte stream, so that a start line is recognised at any
 * offset in constant time.
 *
 * <p>Many alternative message ends can fall inside one long line. Reading that line again from each of
 * them would cost the line's length every time, so the next line feed, the next space and running
 * counts of characters outside the token, target and reason-phrase classes are computed once, and a
 * request-line or status-line of RFC 9112 is then checked from a handful of lookups.
 */
final class HttpIndex {

    private static final Pattern VERSION = Pattern.compile("HTTP/[0-9]\\.[0-9]");

    private static final Pattern STATUS = Pattern.compile("HTTP/[0-9]\\.[0-9] [0-9]{3}");

    private static final String RESPONSE = "HTTP/";

    private static final int VERSION_LENGTH = 8;

    private static final int STATUS_LENGTH = 12;

    private static final char FEED = '\n';

    private static final char RETURN = '\r';

    private static final char SPACE = ' ';

    private final String wire;

    private final int[] feeds;

    private final int[] spaces;

    private final int[] tokens;

    private final int[] targets;

    private final int[] reasons;

    /**
     * Indexes one byte stream.
     *
     * @param wire the byte stream, one character per octet
     */
    HttpIndex(String wire) {
        this.wire = wire;
        this.feeds = next(wire, FEED);
        this.spaces = next(wire, SPACE);
        this.tokens = outside(wire, HttpText::tokenCharacter);
        this.targets = outside(wire, HttpText::targetCharacter);
        this.reasons = outside(wire, HttpText::valueCharacter);
    }

    /**
     * Tells whether a terminated request-line or status-line of any version starts at an offset.
     *
     * @param at the offset to read at
     * @return whether a start line starts there
     */
    boolean starts(int at) {
        int feed = this.feeds[at];
        boolean returned = feed > at && this.wire.charAt(feed - 1) == RETURN;
        int end = returned ? feed - 1 : feed;
        boolean terminated = feed < this.wire.length();
        return terminated && (this.wire.startsWith(RESPONSE, at) ? this.status(at, end) : this.request(at, end));
    }

    private boolean status(int at, int end) {
        int reason = at + STATUS_LENGTH;
        boolean coded = reason <= end && STATUS.matcher(this.wire).region(at, reason).matches();
        return coded && this.ended(reason, end);
    }

    private boolean ended(int reason, int end) {
        return reason == end || this.reasoned(reason, end);
    }

    private boolean reasoned(int reason, int end) {
        return this.wire.charAt(reason) == SPACE && clean(this.reasons, reason + 1, end);
    }

    private boolean request(int at, int end) {
        int method = this.spaces[at];
        boolean named = method > at && method < end && clean(this.tokens, at, method);
        return named && this.targeted(method + 1, end);
    }

    private boolean targeted(int at, int end) {
        int target = this.spaces[at];
        boolean aimed = target > at && target < end && clean(this.targets, at, target);
        boolean versioned = end - target - 1 == VERSION_LENGTH
            && VERSION.matcher(this.wire).region(target + 1, end).matches();
        return aimed && versioned;
    }

    private static boolean clean(int[] outside, int from, int to) {
        return outside[to] == outside[from];
    }

    private static int[] next(String wire, char wanted) {
        int[] next = new int[wire.length() + 1];
        next[wire.length()] = wire.length();
        for (int index = wire.length() - 1; index >= 0; index--) {
            next[index] = wire.charAt(index) == wanted ? index : next[index + 1];
        }
        return next;
    }

    private static int[] outside(String wire, IntPredicate allowed) {
        int[] counts = new int[wire.length() + 1];
        for (int index = 0; index < wire.length(); index++) {
            counts[index + 1] = counts[index] + (allowed.test(wire.charAt(index)) ? 0 : 1);
        }
        return counts;
    }
}
