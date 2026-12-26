package eu.ciechanowiec.adocent.document.engine;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Pattern;

/*
 * The framed blocks open at the line being read, innermost first.
 *
 * A delimiter opens a frame, unless the innermost open frame was opened by the same delimiter, in
 * which case it closes that frame. A block styled as an admonition is framed as one, and a frame the
 * converter keeps together is moved to the next page on closing when it ran on from one page to the
 * next but fits on one.
 */
final class FrameStack {

    private static final Pattern ADMONITION_STYLE = Pattern.compile(
        "(?U)^\\[(?:NOTE|TIP|IMPORTANT|WARNING|CAUTION)\\b"
    );

    private final Deque<Frame> frames;

    private final Deque<PageMark> opened;

    private final AtomicBoolean admonished;

    FrameStack() {
        this.frames = new ArrayDeque<>();
        this.opened = new ArrayDeque<>();
        this.admonished = new AtomicBoolean();
    }

    /*
     * Reads the attribute line above the next block, which styles that block as an admonition or not.
     */
    void styled(String line) {
        this.admonished.set(ADMONITION_STYLE.matcher(line).find());
    }

    /*
     * Whether the block about to start was styled as an admonition, which holds for that block only.
     */
    boolean admonition() {
        return this.admonished.getAndSet(false);
    }

    void delimited(String delimiter, PageFlow flow) {
        boolean closing = Optional.ofNullable(this.frames.peek()).map(Frame::delimiter).filter(delimiter::equals)
            .isPresent();
        if (closing) {
            this.closed(flow);
        } else {
            this.opened(delimiter, flow);
        }
    }

    double inset() {
        return this.frames.stream().mapToDouble(Frame::inset).sum();
    }

    private void opened(String delimiter, PageFlow flow) {
        Frame opening = this.admonition() ? Frame.admonition(delimiter) : Frame.of(delimiter);
        this.frames.push(opening);
        this.opened.push(flow.mark());
        flow.flowing(opening.padding());
    }

    private void closed(PageFlow flow) {
        Frame closing = this.frames.pop();
        PageMark mark = this.opened.pop();
        flow.flowing(closing.padding());
        if (closing.kept()) {
            flow.keptSince(mark);
        }
        this.admonished.set(false);
    }
}
