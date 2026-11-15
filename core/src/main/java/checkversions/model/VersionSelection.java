package checkversions.model;

/**
 * Selects which published versions are considered when determining the latest version.
 *
 * @param allowSnapshots whether snapshot versions may be reported as the latest version
 * @param allowPrereleases whether alpha, beta, release candidate and other prerelease versions may be reported
 */
public record VersionSelection(boolean allowSnapshots, boolean allowPrereleases) {

    /**
     * A selection that ignores snapshots and prerelease versions.
     *
     * @return the default selection
     */
    public static VersionSelection stable() {
        return new VersionSelection(false, false);
    }

}
