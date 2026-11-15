[![GitHub Release](https://img.shields.io/github/v/release/codemonstur/maven-check-versions.svg)](https://github.com/codemonstur/maven-check-versions/releases)
[![Maven Central](https://img.shields.io/maven-central/v/com.github.codemonstur/maven-check-versions.svg)](https://central.sonatype.com/artifact/com.github.codemonstur/maven-check-versions)
[![MIT Licence](https://img.shields.io/github/license/codemonstur/maven-check-versions.svg)](LICENSE)

## Maven-check-versions

A maven plugin and a bob plugin that check whether the dependencies of a project are outdated.

The plugin compares the version that is currently used with the versions published in the configured repositories.
When a newer version is available the dependency is reported as outdated. By default that fails the build, so an
outdated dependency cannot silently slip into a release.

Snapshots and prerelease versions such as `1.0.0-beta1` are not considered by default. They can be enabled with
`allowSnapshots` and `allowPrereleases` when a project intentionally tracks them.

The plugin will run during the `validate` phase.

### Example pom configuration

1. Add this code to the pom:
```
<plugin>
    <groupId>com.github.codemonstur</groupId>
    <artifactId>maven-check-versions</artifactId>
    <version>1.0.0</version>
    <executions>
        <execution><goals><goal>check</goal></goals></execution>
    </executions>
    <configuration>
        <enabled>true</enabled> <!-- default: true -->
        <printOutdated>true</printOutdated> <!-- default: true -->
        <printIgnored>true</printIgnored> <!-- default: true -->
        <printUpToDate>false</printUpToDate> <!-- default: false -->
        <failBuildOnOutdated>true</failBuildOnOutdated> <!-- default: true -->
        <warnUnusedPatterns>true</warnUnusedPatterns> <!-- default: true -->
        <checkCodeDependencies>true</checkCodeDependencies> <!-- default: true -->
        <checkPluginDependencies>false</checkPluginDependencies> <!-- default: false -->
        <includeCompileDependencies>true</includeCompileDependencies> <!-- default: true -->
        <includeRuntimeDependencies>true</includeRuntimeDependencies> <!-- default: true -->
        <includeProvidedDependencies>false</includeProvidedDependencies> <!-- default: false -->
        <includeTestDependencies>false</includeTestDependencies> <!-- default: false -->
        <includeSystemDependencies>false</includeSystemDependencies> <!-- default: false -->
        <allowSnapshots>false</allowSnapshots> <!-- default: false -->
        <allowPrereleases>false</allowPrereleases> <!-- default: false -->

        <exclusions> <!-- default: empty list -->
            <exclusion>groupId:artifactId:version</exclusion>
            <exclusion>org.example.*:*</exclusion> <!-- any artifact in the org.example namespace -->
        </exclusions>

        <ignored> <!-- default: empty list -->
            <ignored>groupId:artifactId:version</ignored>
            <ignored>org.apache.commons:commons-lang3:[3.0,4.0)</ignored> <!-- any 3.x release -->
        </ignored>

        <!-- optional, files with one pattern per line, '#' starts a comment -->
        <exclusionsFile>${project.basedir}/config/version-exclusions.txt</exclusionsFile>
        <ignoredFile>${project.basedir}/config/version-ignores.txt</ignoredFile>
    </configuration>
</plugin>
```
2. Run `mvn validate`

### Configuration settings

| config name                 | default value | description                                                                                     |
|-----------------------------|---------------|-------------------------------------------------------------------------------------------------|
| enabled                     | true          | Turns the plugin on or off                                                                      |
| printOutdated               | true          | If true will print a warning in the log for each outdated dependency                             |
| printIgnored                | true          | If true will print a warning in the log for each outdated dependency that is ignored            |
| printUpToDate               | false         | If true will print an info message for each dependency that is up to date                       |
| failBuildOnOutdated         | true          | If true will cause the build to fail if any dependency is outdated                              |
| warnUnusedPatterns          | true          | If true will print a warning for each pattern that did not match anything                       |
| checkCodeDependencies       | true          | If true will include all code dependencies in the pom, including transitive dependencies        |
| checkPluginDependencies     | false         | If true will include all plugin dependencies in the pom                                         |
| includeCompileDependencies  | true          | If true will include all dependencies with the compile scope                                   |
| includeRuntimeDependencies  | true          | If true will include all dependencies with the runtime scope                                   |
| includeProvidedDependencies | false         | If true will include all dependencies with the provided scope                                  |
| includeTestDependencies     | false         | If true will include all dependencies with the test scope                                      |
| includeSystemDependencies   | false         | If true will include all dependencies with the system scope                                    |
| allowSnapshots              | false         | If true a snapshot can be reported as the latest version                                       |
| allowPrereleases            | false         | If true an alpha, beta, RC or milestone can be reported as the latest version                  |
| exclusions                  | []            | The list of excluded artifacts. Use the tag `<exclusion>` and write a pattern                  |
| ignored                     | []            | The list of ignored artifacts. Use the tag `<ignored>` and write a pattern                     |
| exclusionsFile              | none          | Optional file with one exclusion pattern per line, '#' starts a comment                         |
| ignoredFile                 | none          | Optional file with one ignored pattern per line, '#' starts a comment                           |

### Pattern format

The `exclusions` and `ignored` lists (and the optional files) use artifact patterns:

    <groupId>:<artifactId>[:<version>]

Every field supports the wildcards `*` (any number of characters) and `?` (a single character), and the version
field additionally supports maven version ranges. Omitting the version, or using `*`, matches any version.

| pattern                                        | matches                                                                    |
|------------------------------------------------|----------------------------------------------------------------------------|
| `com.google.guava:guava:30.1-jre`              | exactly that artifact and version                                          |
| `com.google.guava:guava`                       | any version of that artifact                                               |
| `com.google.guava:*`                           | any artifact of that group, any version                                    |
| `org.slf4j:*:1.7.*`                            | the 1.7.x releases of any slf4j artifact                                   |
| `com.google.*:*:*`                             | everything in the com.google namespace                                     |
| `org.apache.commons:commons-lang3:[3.0,4.0)`   | the 3.x releases (maven version range, `[3.0,)` and `1.0+` also work)      |

A pattern that matches nothing is reported as a warning, so that stale entries are noticed after a version bump.
The same warning is printed for an ignored pattern that never suppressed an outdated dependency. The warnings are
skipped when no artifacts were examined at all, for example when both `checkCodeDependencies` and
`checkPluginDependencies` are false. Ignored dependencies name the pattern that matched them:

    [WARNING] Ignored outdated dependency: com.example:demo:1.2 -> 2.0 (matched 'com.example.*:*' from the configuration)

Patterns can also come from two other places, next to the pom configuration:

* a file, with `<exclusionsFile>` and `<ignoredFile>`: one pattern per line, blank lines and lines starting with
  `#` are skipped. Useful for a list that is shared between projects.
* the command line, with `-Dcheckversions.exclusions=...` and `-Dcheckversions.ignored=...`: a comma separated list
  of patterns that is added to the configured ones. Commas inside a version range do not split the list, so
  `-Dcheckversions.ignored=org.apache.commons:commons-lang3:[3.0,4.0),com.example:demo:*` works as expected.

### Behaviour notes

- The check reads the version metadata from the repositories of the project. A dependency for which the available
  versions cannot be determined is reported with a warning and skipped; it does not fail the build.
- Modules of a multi-module reactor are not checked against the repository, because their version comes from the
  reactor itself. In a multi-module build the check runs once on the last project and aggregates the dependencies
  of all modules, so every dependency is reported exactly once.
- Version ordering and prerelease detection use maven's own version rules. Qualifiers such as `1.0.0-jre` and
  `1.0.0.Final` are normal releases, not prereleases.

### Bob the build tool

The bobplugin jar registers the `check-versions` command and replaces the built-in command with the same name.
Download the jar from the github release and add it to the plugins of the bobfile, then run:

    bob check-versions

Options:

| option                 | description                                                    |
|------------------------|----------------------------------------------------------------|
| `--exclusions <list>`  | Comma separated exclusion patterns                             |
| `--ignored <list>`     | Comma separated ignored patterns                               |
| `--fail-on-outdated`   | Fails the build when an outdated dependency was found          |
| `--allow-snapshots`    | Allows snapshots to be reported as the latest version          |
| `--allow-prereleases`  | Allows prereleases to be reported as the latest version        |

### Key classes

`checkversions.MavenCheckVersions` (the mojo) and `checkversions.BobPlugin` (the bob command) both use the core:
`VersionChecker` finds the outdated dependencies, `VersionComparator` selects the latest version, and `GavPattern`
matches the exclusion and ignored patterns.

### Building

```sh
make build
make test
```

The bobplugin is only built when `SKIP_BOBPLUGIN` is not set.

## License

MIT
