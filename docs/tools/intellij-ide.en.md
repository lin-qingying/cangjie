# IntelliJ Platform integration

[中文](intellij-ide.md) | [Documentation](../README.md) | [Frontend artifacts](../../prepare/README.md)

The IntelliJ host lives in a separately versioned repository and can be cloned on its own. When a local clone is placed beside the frontend as `intellij-ide/`, the main repository ignores that directory. This guide is maintained in the frontend repository so both checkouts can read the artifact contract and bilingual entry points.

Host file paths in this guide refer to the independent host checkout. Its `settings.gradle.kts`, `build.gradle.kts`, version catalog and `build-logic/` define the host implementation and supported platform versions. The host resolves published frontend IDE facades from GitHub Packages at `dev-SNAPSHOT`; main-repository API changes must be published before the host build consumes them.

## Ownership

| Layer | Responsibility |
| --- | --- |
| Frontend modules | Parsing, CFIR, type resolution, diagnostics, `.cjo` loading, Analysis APIs, references and code insight; see the [module catalog](../architecture/module-catalog.md). |
| Host domain modules | Toolchain, project model, package manager and telemetry services under `modules/domain/`. |
| Host IDE modules | Platform adapters for UX, language services, projects, run configurations, macros, LSP and debuggers under `modules/ide/`. |
| Host product | Plugin descriptor, runtime dependencies, composed host modules, sandbox and plugin distribution. |

The root host product applies `cangjie.intellij-product`. It composes its host modules into the plugin and declares the frontend runtime artifacts centrally. Language and analysis changes belong to the frontend modules; host adapters connect those public contracts to platform services.

## Consuming published frontend artifacts

The host settings resolve the main repository's IDE facades from GitHub Packages. They do not include a neighboring main-repository checkout, `build/repo`, or Maven Local. The host version catalog selects one shared version for these packages; development uses `dev-SNAPSHOT` for common, PSI, code insight, CFIR, Analysis API, and macro artifacts.

| Configuration | Contract |
| --- | --- |
| `cangjie` in `gradle/libs.versions.toml` | Selects the shared version of the main repository IDE facades. |
| `GITHUB_PACKAGES_USERNAME` / `GITHUB_PACKAGES_TOKEN` | Credentials for the GitHub Packages Maven registry. |
| Snapshot cache | Gradle uses a zero-second changing-module cache so later builds check for a new snapshot. |

Main-repository API changes must pass main-repository verification and be published before the host build consumes them through `dev-SNAPSHOT`. The [artifact facades](../../prepare/README.md) list the published coordinates.

## Toolchain and platform

The host Kotlin convention selects JDK 21. The frontend retains its own JDK 17 toolchain. Host platform selection is configured by `baseIDE` and `platformVersion`; `ideRunVersion`, `ideToRunType` and `ideLocalPath` control the development IDE. `sinceBuild` and `untilBuild` define the plugin compatibility range. `pluginVersion` and `versionSuffix` determine the product version.

Use the values in the host checkout's properties and convention plugins for the selected branch. The runtime SDK and standard-library roots configured in a Cangjie project must describe that project's actual toolchain.

## Building

Run from the independent IntelliJ host checkout root with PowerShell 7:

```powershell
.\gradlew.bat buildPlugin
```

`buildPlugin` creates the host distribution under its `build/distributions/`. The product resources are in `product/idea-plugin/src/main/resources`. Runtime dependency declarations and composed modules are owned by the host root build; changing a module's compile dependencies alone does not define the distributed plugin contents.

## Verification

Main-repository frontend changes require the affected frontend tests described in the [testing conventions](../../TESTING_CONVENTIONS.md) from a separate main-repository checkout, followed by artifact publication. Host tests cover platform adapters; its product convention also defines integration and UI test source sets and configures `testIdeUi`. Select those host tasks for the changed integration surface.

For an interactive development IDE, run `./gradlew runIde` in the host checkout. Verify project SDK roots, source and library modules, diagnostics, references, macros and the affected editor operation in that sandbox. Headless frontend tests, plugin packaging and sandbox behavior provide separate evidence.

Macro integration tests can inject the protocol-level executor. Actual macro execution additionally requires the configured SDK macro service. Keep protocol tests and execution with that service distinct when reporting results.

The [compiler stages](../guide/cjfir-compiler-stages.en.md) and [architecture diagram](../guide/project-architecture-diagram.en.md) describe the frontend boundaries consumed by this host.
