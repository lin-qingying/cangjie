param([string]$readerRound = 'r50', [switch]$readerDiagnostics, [switch]$readerHeapDump)

$readerLabel = $readerRound.ToUpperInvariant()
$env:JAVA_HOME = 'C:/Users/lin17/.jdks/corretto-17.0.17'
$env:CANGJIE_HOME = 'C:/Users/lin17/.cangjie/sdks/cangjie-sdk-windows-x64-1.1.3/cangjie'
$env:CANGJIE_STDLIB_ROOT = Join-Path $env:CANGJIE_HOME 'modules/windows_x86_64_cjnative'
$env:CANGJIE_STDLIB_MODULE = $env:CANGJIE_STDLIB_ROOT
$readerWorkspace = 'C:/Users/lin17/.codex/worktrees/pr20-source-dec03/cangjie'
$readerEvidenceRoot = Join-Path $readerWorkspace "validation/cjmp-resume-20261207/reader-$readerRound"
$readerQueueJar = 'D:/code/intellij/cangjie/gradle-queue-cli/build/libs/gradle-queue-cli-2.jar'
New-Item -ItemType Directory -Path $readerEvidenceRoot -Force | Out-Null
Copy-Item -LiteralPath $PSCommandPath -Destination (Join-Path $readerEvidenceRoot 'command.ps1')

function Get-ReaderSourceFingerprint {
    $sourceNames = @(
        git -c core.safecrlf=false diff --name-only HEAD
        git ls-files --others --exclude-standard
    ) | Sort-Object -Unique | Where-Object {
        (
            $_ -match '^(analysis|cfir|compiler|common|psi|tests|generators|resolution\.common|macro|util|buildSrc|gradle)/' -and
            $_ -match '\.(kt|kts|java|cj|json|cjo)$'
        ) -or $_ -in @('settings.gradle.kts', 'build.gradle.kts', 'gradle.properties', '.gitattributes', '.editorconfig')
    }
    $sourceFacts = foreach ($name in $sourceNames) {
        $sourcePath = Join-Path $readerWorkspace $name
        if (Test-Path -LiteralPath $sourcePath -PathType Leaf) {
            $sourceHash = (Get-FileHash -LiteralPath $sourcePath -Algorithm SHA256).Hash
            "$name`t$sourceHash"
        } else {
            "$name`t<deleted>"
        }
    }
    $digest = [System.Security.Cryptography.SHA256]::HashData(
        [System.Text.Encoding]::UTF8.GetBytes(($sourceFacts -join "`n"))
    )
    [pscustomobject]@{ Count = $sourceFacts.Count; SHA256 = [Convert]::ToHexString($digest) }
}

function Save-ReaderResults([string]$profile, [datetime]$started, [string[]]$modules) {
    foreach ($module in $modules) {
        $reports = Join-Path $readerWorkspace "$module/build/test-results/test"
        if (!(Test-Path -LiteralPath $reports)) { continue }
        $xmls = Get-ChildItem -LiteralPath $reports -Filter 'TEST-*.xml' |
            Where-Object { $_.LastWriteTime -ge $started }
        if ($xmls.Count -eq 0) { continue }
        $destination = Join-Path $readerEvidenceRoot "$profile/$module"
        New-Item -ItemType Directory -Path $destination -Force | Out-Null
        foreach ($xml in $xmls) {
            Copy-Item -LiteralPath $xml.FullName -Destination (Join-Path $destination $xml.Name)
        }
    }
}

$readerTasks = @(
    ':common:test', '--rerun',
    '--tests', '*LanguageVersionSettingsTest.officialVersionIdentitiesRemainUniqueAndRoundTripWithoutLosingSuffixSpelling',
    '--tests', '*LanguageVersionSettingsTest.multipleCommonParentsStartAtExactAlphaTwentyBoundary',
    '--tests', '*LanguageVersionSettingsTest.dedicatedCommonPartChirInputsHaveTheirOwnAlphaTwentyFeature',
    '--tests', '*LanguageVersionSettingsTest.cjmpLanguageFeatureGateOwnsTheCommonLoadAndCjoFormatBoundaries',
    ':psi:test', '--rerun', '--tests', '*OperatorFunctionNameStubTest*',
    ':cfir:cfir-tree:test', '--rerun',
    ':cfir:checkers:test', '--rerun', '--tests', '*CfirClassCheckerDispatchTest*',
    ':cfir:resolve:test', '--rerun', '--tests', '*CfirTypeResolverTypeAliasExpansionTest*',
    ':cfir:providers:test', '--rerun',
    '--tests', '*CfirDeclarationInheritanceScopeTest*',
    '--tests', '*CfirScopeCacheLifecycleTest*',
    '--tests', '*CfirFakeOverrideGeneratorTest*',
    '--tests', '*CfirExportAnalysisInputSnapshotTest*',
    ':cfir:cfir-serialization:test', '--rerun',
    '--tests', '*serialization.deserialize*',
    '--tests', '*CjoTypeGraphDeserializationTest*',
    '--tests', '*CjoSdkDeserializationIntegrationTest*',
    '--tests', '*CjoDeclarationCompletionLifecycleTest*',
    '--tests', '*CjoBodyDeserializerIntegrationTest*',
    '--tests', '*CjoDefaultValueMetadataTest*',
    '--tests', '*CjoPackageHeaderTest*',
    '--tests', '*CjmpCommonPartCjoTest*',
    '--tests', '*CjoSourcePositionResolverTest*',
    '--tests', '*CjoImportTargetContractTest*',
    '--tests', '*CjoContextAuthorityTest*',
    '--tests', '*CjoLlBuiltinImportOwnerTest*',
    '--tests', '*CjoReExportBindingCacheTest*',
    '--tests', '*CjoExportedTopLevelNamesResolverTest*',
    '--tests', '*CjoDeserializationTimingSeamTest*',
    ':analysis:decompiled:decompiler-to-stubs:test', '--rerun',
    '--tests', '*CompiledOperatorNameStubTest*',
    '--tests', '*CjoDeclarationLoaderSymbolProviderIsolationTest*',
    ':compiler:frontend:test', '--rerun',
    '--tests', '*DependencyListForCliModuleTest*',
    '--tests', '*CjmpTwoPhaseCompilationTest*common cjo parent directory is not an ordinary library search root*',
    '--tests', '*CjmpTwoPhaseCompilationTest*unmatched deserialized common declaration is reported at its common source position*',
    '--tests', '*CjmpTwoPhaseCompilationTest*multiple implementations of deserialized common declaration use structured diagnostic*',
    '--tests', '*CjmpTwoPhaseCompilationTest*annotation mismatch retains both sides and the common CJO declaration location*',
    '--tests', '*CjmpTwoPhaseCompilationTest*specific secondary constructor conflicts with unmarked common primary constructor*',
    '--tests', '*CjmpTwoPhaseCompilationTest*specific variable redeclaration is anchored at common property in cjo*',
    '--tests', '*CjmpTwoPhaseCompilationTest*unmarked common member overload conflict retains cjo peer note*',
    '--tests', '*CjmpTwoPhaseCompilationTest*legacy*',
    '--tests', '*CjmpTwoPhaseCompilationTest*modern reader*',
    '--tests', '*CjmpTwoPhaseCompilationTest*invalid common input*',
    '--tests', '*CjmpTwoPhaseCompilationTest*common part*different package*',
    '--tests', '*CjmpTwoPhaseCompilationTest*unsupported common cjo version*',
    '--tests', '*CjmpTwoPhaseCompilationTest*common part*feature mismatch*',
    '--tests', '*CjmpTwoPhaseCompilationTest*specific feature*',
    '--tests', '*CjmpTwoPhaseCompilationTest*common part*compile-option*',
    '--tests', '*CjmpTwoPhaseCompilationTest*ordinary classpath*',
    '--tests', '*CjmpTwoPhaseCompilationTest*common part without*',
    ':analysis:analysis-api-cfir:test', '--rerun',
    '--tests', '*AnalysisApiCfirDiagnosticsTest.collectCjmpLoadDiagnostics',
    '--tests', '*AnalysisApiCfirDiagnosticsTest.extendCheckSequencePeerNote',
    '--tests', '*TypeScopeExecutionTest*',
    '--tests', '*ScopeProviderBridgeCoverageTest*',
    '--tests', '*CompiledDeclarationSymbolPathTest*',
    '--tests', '*ResourceDependencySemanticsTest*',
    ':analysis:low-level-api-cfir:test', '--rerun',
    '--tests', '*CfirCjmpLlBinaryModuleGraphTest*',
    '--tests', '*CfirCjmpLoadDiagnosticsTest*',
    '--tests', '*CompiledDeclarationModuleResolutionTest*',
    '--tests', '*CjoImportedModuleIdentityTest*',
    '--tests', '*SourcePostSemaDiagnosticsTest*',
    'validateDocumentation',
    '--continue', '--max-workers=2', '--console=plain'
)
$readerMainStarted = Get-Date
$readerSourceBefore = Get-ReaderSourceFingerprint
Write-Output "$readerLabel source files=$($readerSourceBefore.Count) SHA256=$($readerSourceBefore.SHA256)"
if ($readerDiagnostics -or $readerHeapDump) {
    $env:PR20_READER_DIAGNOSTICS_ROOT = $readerEvidenceRoot
    $env:PR20_READER_JFR = if ($readerDiagnostics) { '1' } else { '0' }
    $readerDiagnosticsScript = Join-Path $readerWorkspace '.gradle/pr20-reader-diagnostics.init.gradle'
    Copy-Item -LiteralPath $readerDiagnosticsScript -Destination (Join-Path $readerEvidenceRoot 'diagnostics.init.gradle')
    $readerTasks += @('--init-script', $readerDiagnosticsScript)
}
& "$env:JAVA_HOME/bin/java.exe" -jar $readerQueueJar --project-dir $readerWorkspace @readerTasks 2>&1 |
    Tee-Object -FilePath (Join-Path $readerEvidenceRoot 'main.log')
$readerMainExit = $LASTEXITCODE
Save-ReaderResults 'main' $readerMainStarted @(
    'common', 'psi', 'cfir/cfir-tree', 'cfir/checkers', 'cfir/resolve', 'cfir/providers',
    'cfir/cfir-serialization', 'analysis/decompiled/decompiler-to-stubs',
    'compiler/frontend', 'analysis/analysis-api-cfir', 'analysis/low-level-api-cfir'
)

# 固定 wire 状态测试使用仓库 fixture；通过独立 test worker 保留明确的 SDK root。
if ($readerDiagnostics -or $readerHeapDump) {
    Remove-Item Env:PR20_READER_DIAGNOSTICS_ROOT
    Remove-Item Env:PR20_READER_JFR
}
$env:CANGJIE_STDLIB_ROOT = Join-Path $readerWorkspace 'cfir/cfir-serialization/testResources/cjo-sdk/windows_x86_64_cjnative'
$env:CANGJIE_STDLIB_MODULE = $env:CANGJIE_STDLIB_ROOT
$readerFixtureStarted = Get-Date
& "$env:JAVA_HOME/bin/java.exe" -jar $readerQueueJar --project-dir $readerWorkspace `
    :analysis:low-level-api-cfir:test --rerun --tests '*CjoBinaryDeclarationStatusTest*' `
    --max-workers=2 --console=plain 2>&1 |
    Tee-Object -FilePath (Join-Path $readerEvidenceRoot 'fixture.log')
$readerFixtureExit = $LASTEXITCODE
Save-ReaderResults 'fixture' $readerFixtureStarted @('analysis/low-level-api-cfir')
$readerSourceAfter = Get-ReaderSourceFingerprint
Write-Output "$readerLabel final source files=$($readerSourceAfter.Count) SHA256=$($readerSourceAfter.SHA256)"
Write-Output "$readerLabel main exit=$readerMainExit; fixture exit=$readerFixtureExit"
if ($readerSourceBefore.SHA256 -ne $readerSourceAfter.SHA256) {
    Write-Output "$readerLabel source state changed during validation; this run does not accept the final source state."
    exit 79
}
if ($readerMainExit -ne 0) { exit $readerMainExit }
exit $readerFixtureExit
