# Superseded local attempts

These attempts are retained as diagnostics. Final results are in the logs named `*-final-575ccf40.log`.

| Log | Outcome | Resolution |
| --- | --- | --- |
| `gradle-core-position-authorization-focused.log` | Gradle could not download the 9.4.0 wrapper distribution through the default route. | Downloaded the official distribution from the working mirror and matched its published SHA-256. |
| `gradle-core-position-authorization-focused-proxy.log` | Java dependency resolution rejected the proxy certificate. | Configured a user-local truststore with the supplied proxy CA; TLS verification remained enabled. |
| `gradle-position-authorization-external-self-import-run.log` | The unmodified 1.0.5 Core fixture had no selected/unselected external header Position pair sharing a FILE; the test's fixture precondition failed. | Replaced the search assumption with a byte-level test fixture edit that reuses the actual Object-body FILE for a borrowed Any header. The checked-in fixture is unchanged. |
| `gradle-position-authorization-synthetic-shared-file-final.log` | Test compilation used a nonexistent expression `identity` property. | Read the identity from the graph map entry key; the focused test then passed. |
| `gradle-r41-selected-position-producer-probe.log` | The new producer assertion selected JUnit's message-first String overload, so the assertion message was interpreted as the actual value. | Corrected the assertion argument order; `gradle-r41-selected-position-producer-retry.log` passed both R41 cases. |

These were environment setup or test-harness defects. None remains in the final test result. The current remaining local gate is ktlint; the six full-module skips are documented in the main README.
