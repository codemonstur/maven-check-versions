package checkversions;

import checkversions.model.VersionSelection;

import java.util.Collection;
import java.util.Comparator;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

import org.apache.maven.artifact.versioning.ComparableVersion;

/**
 * Compares maven versions and selects the latest version from a list of published versions.
 */
public enum VersionComparator {
    ;

    private static final Pattern PRERELEASE = Pattern.compile(
            "(?i)(?:.*[._-])?(?:alpha|beta|rc|cr|snapshot|preview|ea|eap|m\\d+|milestone)(?:[._-]?\\d*)?.*");

    /**
     * Compares two versions using maven version ordering.
     *
     * @param left the left version
     * @param right the right version
     * @return a negative number when left is older, zero when they are equal and a positive number when left is newer
     */
    public static int compare(final String left, final String right) {
        requireVersion(left);
        requireVersion(right);
        return new ComparableVersion(left).compareTo(new ComparableVersion(right));
    }

    /**
     * Returns whether the candidate version is newer than the current version.
     *
     * @param candidate the candidate version
     * @param current the version that is currently used
     * @return true when the candidate is newer
     */
    public static boolean isNewer(final String candidate, final String current) {
        if (candidate == null || current == null) return false;
        return compare(candidate, current) > 0;
    }

    /**
     * Returns whether a version is a snapshot version.
     *
     * @param version the version
     * @return true when the version looks like a snapshot
     */
    public static boolean isSnapshot(final String version) {
        return version != null && version.toUpperCase(Locale.ROOT).contains("SNAPSHOT");
    }

    /**
     * Returns whether a version looks like a prerelease, for example {@code 1.0.0-RC1} or {@code 2.0.0-beta-2}.
     * Common release qualifiers such as {@code 1.0.0-jre} and {@code 1.0.0.Final} are not treated as prereleases.
     *
     * @param version the version
     * @return true when the version looks like a prerelease
     */
    public static boolean isPrerelease(final String version) {
        return version != null && PRERELEASE.matcher(version).matches();
    }

    /**
     * Returns the highest version from the given collection, filtered by the selection. Snapshots and prereleases
     * are excluded unless the selection explicitly allows them.
     *
     * @param versions the published versions
     * @param selection which kinds of versions may be selected
     * @return the latest acceptable version, or an empty optional when there is none
     */
    public static Optional<String> latest(final Collection<String> versions, final VersionSelection selection) {
        if (versions == null || versions.isEmpty()) return Optional.empty();

        return versions.stream()
                .filter(version -> version != null && !version.isBlank())
                .filter(version -> selection.allowSnapshots() || !isSnapshot(version))
                .filter(version -> selection.allowPrereleases() || !isPrerelease(version) || isSnapshot(version))
                .max(Comparator.comparing(ComparableVersion::new));
    }

    private static void requireVersion(final String version) {
        if (version == null || version.isBlank())
            throw new IllegalArgumentException("a version is required");
    }

}
