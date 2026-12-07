$env:JAVA_HOME = 'C:/Users/lin17/.jdks/corretto-17.0.17'
$env:CANGJIE_HOME = 'C:/Users/lin17/.cangjie/sdks/cangjie-sdk-windows-x64-1.1.3/cangjie'
$env:CANGJIE_STDLIB_ROOT = Join-Path $env:CANGJIE_HOME 'modules/windows_x86_64_cjnative'
$env:CANGJIE_STDLIB_MODULE = $env:CANGJIE_STDLIB_ROOT
$readerTasks = @(
    ':psi:test', '--tests', '*OperatorFunctionNameStubTest*',
    ':cfir:cfir-tree:test',
    ':cfir:checkers:test', '--tests', '*CfirClassCheckerDispatchTest*',
    ':cfir:resolve:test', '--tests', '*CfirTypeResolverTypeAliasExpansionTest*',
    ':cfir:providers:test',
    '--tests', '*CfirDeclarationInheritanceScopeTest*',
    '--tests', '*CfirScopeCacheLifecycleTest*',
    ':cfir:cfir-serialization:test',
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
    ':analysis:decompiled:decompiler-to-stubs:test',
    '--tests', '*CompiledOperatorNameStubTest*',
    '--tests', '*CjoDeclarationLoaderSymbolProviderIsolationTest*',
    ':compiler:frontend:test',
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
    ':analysis:analysis-api-cfir:test',
    '--tests', '*TypeScopeExecutionTest*',
    '--tests', '*ScopeProviderBridgeCoverageTest*',
    '--tests', '*CompiledDeclarationSymbolPathTest*',
    '--tests', '*ResourceDependencySemanticsTest*',
    ':analysis:low-level-api-cfir:test',
    '--tests', '*CfirCjmpLlBinaryModuleGraphTest*',
    '--tests', '*CompiledDeclarationModuleResolutionTest*',
    '--tests', '*CjoImportedModuleIdentityTest*',
    '--tests', '*CjoBinaryDeclarationStatusTest*',
    '--tests', '*SourcePostSemaDiagnosticsTest*',
    '--continue', '--max-workers=2', '--console=plain'
)
& "$env:JAVA_HOME/bin/java.exe" -jar D:/code/intellij/cangjie/gradle-queue-cli/build/libs/gradle-queue-cli-2.jar `
    --project-dir C:/Users/lin17/.codex/worktrees/pr20-source-dec03/cangjie @readerTasks 2>&1 |
    Tee-Object -FilePath .gradle/pr20-reader-unified-r48.log
exit $LASTEXITCODE
