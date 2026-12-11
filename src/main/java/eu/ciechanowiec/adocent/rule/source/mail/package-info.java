/**
 * Archived stored messages, read as every message they hold.
 *
 * <p>Headers are decoded the way a mail client shows them, and the sender and the sending time of each
 * message are kept beside its own text. A locator that names a message by its sender and timestamp is
 * measured against them.
 */
@NullMarked
package eu.ciechanowiec.adocent.rule.source.mail;

import org.jspecify.annotations.NullMarked;
