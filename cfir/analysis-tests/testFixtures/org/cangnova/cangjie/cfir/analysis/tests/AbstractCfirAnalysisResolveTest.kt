package org.cangnova.cangjie.cfir.analysis.tests

import org.cangnova.cangjie.cfir.declarations.CfirFile
import org.cangnova.cangjie.cfir.declarations.CfirResolvePhase
import org.cangnova.cangjie.cfir.resolve.CfirDiagnosticCollector
import org.cangnova.cangjie.cfir.resolve.transformers.CfirFileReplacingResolveProcessor
import org.cangnova.cangjie.cfir.resolve.transformers.CfirGlobalResolveProcessor
import org.cangnova.cangjie.cfir.resolve.transformers.CfirTransformerBasedResolveProcessor
import org.cangnova.cangjie.cfir.session.CfirSession
import org.cangnova.cangjie.cfir.session.diagnosticReporter
import org.cangnova.cangjie.cfir.session.phaseResolverRegistry
import java.io.File

/**
 * CFIR analysis-tests 基类：对齐 Kotlin CFIR analysis-tests 的“测试数据驱动”模式。
 *
 * 流程：
 * 1. `.cj` -> Raw CFIR
 * 2. 逐阶段推进到目标 resolve phase（默认 BODY_RESOLVE）
 * 3. dump 最终 CFIR，并与 `.cfir.txt` 对比
 */
abstract class AbstractCfirAnalysisResolveTest : AbstractCfirAnalysisTestCase() {

    /**
     * 当前 resolve 测试推进到的目标阶段。
     *
     * 默认覆盖完整 body resolve；子类可覆盖该属性以验证中间阶段的 CFIR 形态。
     */
    protected open val targetPhase: CfirResolvePhase = CfirResolvePhase.BODY_RESOLVE

    /**
     * 执行单个 CFIR resolve golden 测试。
     *
     * 方法读取 `.cj` 测试数据，构建并 resolve CFIR，随后与同名 `.cfir.txt`
     * golden 文件比较。
     */
    protected fun runAnalysisTest(testDataFilePath: String) {
        val sourceFile = resolveTestDataPath(testDataFilePath)
        val sourceText = loadFile(sourceFile.path).trim()
        val cjFile = createCjFile(sourceFile.nameWithoutExtension, sourceText)

        val session = createTestSession()
        val cfirFile = cjFile.toCfirFile(session = session)
        resolveToPhase(cfirFile, session, targetPhase)

        val actual = dumpCfirFile(cfirFile)
        val expectedFile = File(sourceFile.path.replace(".cj", ".cfir.txt"))
        assertEqualsToFile(expectedFile, actual)
    }

    /**
     * 将指定 CFIR 文件推进到目标 resolve 阶段。
     *
     * 使用工厂已注册的同代 processor、scope 与 provider，不重新安装组件或替换其持有的 reporter。
     * 返回实际处理器使用的 collector，保证断言消费真实解析诊断。
     */
    protected fun resolveToPhase(
        cfirFile: CfirFile,
        session: CfirSession,
        targetPhase: CfirResolvePhase,
        fromPhase: CfirResolvePhase = CfirResolvePhase.RAW_CFIR,
    ): CfirDiagnosticCollector {
        require(fromPhase <= targetPhase)
        var files = listOf(cfirFile)
        for (phase in CfirResolvePhase.entries.filter { it > fromPhase && it <= targetPhase && !it.noProcessor }) {
            val processor = checkNotNull(session.phaseResolverRegistry.getProcessor(phase))
            processor.beforePhase()
            try {
                when (processor) {
                    is CfirFileReplacingResolveProcessor -> files = processor.processAndReplace(files)
                    is CfirGlobalResolveProcessor -> processor.process(files)
                    is CfirTransformerBasedResolveProcessor -> files.forEach(processor::processFile)
                }
            } finally {
                processor.afterPhase()
            }
        }
        return session.diagnosticReporter as CfirDiagnosticCollector
    }
}
