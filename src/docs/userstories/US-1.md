## US-1: Check whether dependencies are outdated

As a user, I want a maven plugin and a bob plugin that check whether the dependencies of my project are outdated,
so that I can upgrade them before they become unsupported or miss security fixes.

The check compares the version that is currently used with the versions published in the repositories. A newer
version is reported as outdated and fails the build by default. Snapshots and prereleases are ignored unless they
are explicitly allowed.

The check must support:

- code dependencies and optionally plugin dependencies;
- selecting the compile, runtime, provided, test and system scopes;
- excluding dependencies from the check and ignoring an outdated dependency that is accepted for now;
- exclusion and ignored patterns in the pom, in a file and on the command line;
- multi-module projects, with one aggregated result instead of a result per module;
- a warning for patterns that no longer match anything;
- the same behaviour from the Maven plugin and from the bob command.
