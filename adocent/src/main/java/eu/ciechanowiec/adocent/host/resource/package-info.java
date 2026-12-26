/**
 * The resources the adocent JAR carries and the readings of them that a run needs: the usage catalogs, the
 * setting definitions of the configuration schema, the product manual, the version of the JAR, and the
 * Java libraries the Ruby runtime asks for.
 *
 * <p>The runtime and the manual read the same carried resources, so a run reads what the build packaged
 * rather than a copy.
 */
@NullMarked
package eu.ciechanowiec.adocent.host.resource;

import org.jspecify.annotations.NullMarked;
