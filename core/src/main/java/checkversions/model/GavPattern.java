package checkversions.model;

import org.apache.maven.artifact.versioning.DefaultArtifactVersion;
import org.apache.maven.artifact.versioning.VersionRange;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;

import static org.apache.maven.artifact.versioning.VersionRange.createFromVersionSpec;

/**
 * Matches dependencies by groupId, artifactId and version. Every field supports the wildcards '*' and '?', and the
 * version field additionally supports maven version ranges. Leaving out the version, or using '*', matches any
 * version.
 *
 * <p>Examples: {@code com.google.guava:guava:30.1-jre}, {@code org.slf4j:*}, {@code org.slf4j:*:1.7.*},
 * {@code commons-logging:commons-logging:[1.0,)}, {@code com.google.guava:*:(30.0,32.0]}</p>
 */
public final class GavPattern {

    private final String pattern;
    private final String source;

    private final Pattern groupId;
    private final Pattern artifactId;
    private final VersionRange version;
    private final Pattern versionPattern;

    /**
     * Creates a pattern that originates from the configuration.
     *
     * @param pattern the pattern in the format {@code <groupId>:<artifactId>[:<version>]}
     */
    public GavPattern(final String pattern) {
        this(pattern, "the configuration");
    }

    /**
     * Creates a pattern and records where it was configured, for use in messages.
     *
     * @param pattern the pattern in the format {@code <groupId>:<artifactId>[:<version>]}
     * @param source a description of where the pattern was configured
     */
    public GavPattern(final String pattern, final String source) {
        this.pattern = pattern;
        this.source = source;
        final var parts = pattern.split(":");
        if (parts.length < 2 || parts.length > 3)
            throw new IllegalArgumentException("expected the format <groupId>:<artifactId>[:<version>]");
        this.groupId = glob(parts[0]);
        this.artifactId = glob(parts[1]);
        final var version = parts.length == 3 ? parts[2] : "*";
        if (isVersionRange(version)) {
            this.version = range(version);
            this.versionPattern = null;
        } else {
            this.version = null;
            this.versionPattern = glob(version);
        }
    }

    /**
     * Returns whether the pattern matches the given coordinates.
     *
     * @param groupId the group id
     * @param artifactId the artifact id
     * @param version the version
     * @return true when all three fields match
     */
    public boolean matches(final String groupId, final String artifactId, final String version) {
        return matches(this.groupId, groupId)
                && matches(this.artifactId, artifactId)
                && matchesVersion(version);
    }

    /**
     * Returns whether the pattern matches the given dependency.
     *
     * @param dependency the dependency
     * @return true when the dependency matches
     */
    public boolean matches(final checkversions.CheckedDependency dependency) {
        return matches(dependency.groupId(), dependency.artifactId(), dependency.version());
    }

    private boolean matchesVersion(final String version) {
        if (version == null) return false;
        return this.version != null
                ? this.version.containsVersion(new DefaultArtifactVersion(version))
                : this.versionPattern.matcher(version).matches();
    }

    private static boolean matches(final Pattern pattern, final String value) {
        return value != null && pattern.matcher(value).matches();
    }

    /** A version field is treated as a maven version range when it starts with '[' or '(' or ends with '+'. */
    private static boolean isVersionRange(final String version) {
        return version.startsWith("[") || version.startsWith("(") || version.endsWith("+");
    }

    private static VersionRange range(final String range) {
        final var spec = range.endsWith("+")
                ? "[" + range.substring(0, range.length() - 1) + ",)"
                : range;
        try {
            return createFromVersionSpec(spec);
        } catch (final Exception e) {
            throw new IllegalArgumentException("invalid version range '" + range + "', " + e.getMessage());
        }
    }

    private static Pattern glob(final String glob) {
        if (glob.isEmpty() || glob.equals("*")) return Pattern.compile(".*");
        final var regex = new StringBuilder();
        for (var i = 0; i < glob.length(); i++) {
            final var c = glob.charAt(i);
            if (c == '*') regex.append(".*");
            else if (c == '?') regex.append('.');
            else if ("\\.[]{}()+-^$|".indexOf(c) >= 0) regex.append('\\').append(c);
            else regex.append(c);
        }
        return Pattern.compile(regex.toString());
    }

    /**
     * Returns the original pattern text.
     *
     * @return the pattern
     */
    public String pattern() {
        return pattern;
    }

    /**
     * Describes where this pattern was configured, for use in messages.
     *
     * @return the source description
     */
    public String source() {
        return source;
    }

    /**
     * Splits a comma separated list of patterns. Commas inside a version range like {@code [1.0,2.0)} do not split,
     * because they are inside brackets.
     *
     * @param value the comma separated list
     * @return the individual patterns, without empty entries
     */
    public static List<String> split(final String value) {
        final var patterns = new ArrayList<String>();
        if (value == null) return patterns;

        final var pattern = new StringBuilder();
        var depth = 0;
        for (final var c : value.toCharArray()) {
            if (c == '[' || c == '(') depth++;
            else if (c == ']' || c == ')') depth = Math.max(0, depth - 1);

            if (c == ',' && depth == 0) {
                add(patterns, pattern);
                pattern.setLength(0);
            } else {
                pattern.append(c);
            }
        }
        add(patterns, pattern);
        return patterns;
    }

    private static void add(final List<String> patterns, final StringBuilder pattern) {
        final var trimmed = pattern.toString().trim();
        if (!trimmed.isEmpty()) patterns.add(trimmed);
    }

    @Override
    public String toString() {
        return pattern;
    }

    @Override
    public int hashCode() {
        return Objects.hash(pattern, source);
    }

    @Override
    public boolean equals(final Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        final GavPattern other = (GavPattern) o;
        return Objects.equals(pattern, other.pattern) && Objects.equals(source, other.source);
    }

}
