/**
 * How adocent starts a container command in the runtime image, and how it knows it is already there.
 *
 * <p>A container command runs inside the runtime image rather than on the host, so the host side of
 * adocent does one thing for it: it works out the exact Docker invocation, finds out whether Docker
 * can serve it, and makes the call on the streams of the person who ran adocent. Turning what comes
 * back into the exit code of the run belongs to the command grammar, which is where the exit-code
 * contract lives. Nothing here knows what any command does once it is inside.
 *
 * <p>The same JAR runs on both sides of that boundary, which is why the reference to the runtime
 * image decides which side it is on. The JAR the installer puts on the host carries the reference and
 * therefore launches. The copy the image carries at {@code /opt/adocent/adocent.jar} does not carry
 * it and therefore executes.
 *
 * <p>A command crosses for what it needs and the side it is on does not supply. The host supplies
 * nothing a container command needs and the image supplies everything, so today the side alone still
 * settles the question, while each command already states what it would take to settle it otherwise.
 */
@NullMarked
package eu.ciechanowiec.adocent.container;

import org.jspecify.annotations.NullMarked;
