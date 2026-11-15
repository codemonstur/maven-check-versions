package checkversions.model;

/**
 * An outdated dependency that was tolerated by an ignored pattern.
 *
 * @param groupId the group id
 * @param artifactId the artifact id
 * @param version the version that is currently used
 * @param latest the latest available version
 * @param pattern the pattern that suppressed the finding
 */
public record Ignored(String groupId, String artifactId, String version, String latest, GavPattern pattern) {

    /**
     * Renders the finding as a log message.
     *
     * @return the message
     */
    public String toMessage() {
        return "Ignored outdated dependency: " + gav() + " -> " + latest
                + " (matched '" + pattern.pattern() + "' from " + pattern.source() + ")";
    }

    private String gav() {
        return groupId + ":" + artifactId + ":" + version;
    }

}
