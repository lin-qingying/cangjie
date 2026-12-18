# Cangjie architecture

[中文](project-architecture-diagram.md) | [Frontend stages](cjfir-compiler-stages.en.md) | [Module catalog](../architecture/module-catalog.md)

This view describes the current first-party subsystem boundaries. `settings.gradle.kts` defines the included modules; the module catalog provides the complete inventory.

```mermaid
flowchart LR
    Source["Cangjie source"] --> Syntax["PSI / LightTree\n:psi"]
    Syntax --> Raw["Raw CFIR\n:cfir:raw-cfir:*"]
    Macro["Macro construction\n:macro:*"] --> Raw
    Raw --> Entry["Session and pipeline\n:cfir:entrypoint"]
    Entry --> Resolve["Semantic resolve\n:cfir:resolve"]
    Resolve --> Checkers["Diagnostics\n:cfir:checkers"]
    Checkers --> Analysis["Analysis API\n:analysis:*"]
    Analysis --> Editor["Code insight / LSP\n:code-insight:* / :lsp"]
    Entry --> Cjo["CJO integration\n:cfir:cfir-serialization"]
    Resolve --> Chir["CHIR\n:chir:*"]
    Chir --> Backend["JVM / LLVM backends\n:compiler:*codegen / :llvm-interop:*"]
    Analysis --> Ide["IntelliJ / DevEco\nindependent builds"]
```

## Ownership

| Layer | Modules | Contract |
| --- | --- | --- |
| Foundation | `:common`, `:util`, `:generators`, `:resolution.common`, `:common:diagnostics` | Shared domain model, utilities, generation, inference, and diagnostics foundation |
| Compiler and syntax | `:compiler:*`, `:psi` | Compiler configuration, phase framework, source input, lexer, parser, and PSI |
| CFIR | `:cfir:*` | Frontend IR, construction, semantics, diagnostics, serialization, and tests |
| Analysis and language service | `:analysis:*`, `:code-insight:*`, `:lsp` | Analysis contracts/implementations and editor-facing services |
| Macro and backend | `:macro:*`, `:chir:*`, `:compiler:*codegen`, `:llvm-interop:*` | Macro execution plus optional backend transformation and code generation |
| Publication | `:prepare:*` | Public Maven artifacts and IDE dependency packaging |

## Independent builds

`intellij-ide/` and `deveco/` are separately versioned repositories, not directories tracked by the main repository. The IntelliJ host consumes the main repository's published IDE facade artifacts through GitHub Packages.

## Invariants

- Independent capabilities expose stable interfaces and do not leak implementation details across module boundaries.
- `CfirResolvePhase` covers ordinary declaration resolution through `BODY_RESOLVE`; macro construction and the diagnostics pipeline have separate boundaries.
- Current module membership is derived from `settings.gradle.kts`, not from planning documents or historical module names.
