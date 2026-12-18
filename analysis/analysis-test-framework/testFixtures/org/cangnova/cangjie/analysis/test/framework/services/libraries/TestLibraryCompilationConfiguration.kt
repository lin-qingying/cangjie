package org.cangnova.cangjie.analysis.test.framework.services.libraries

import org.cangnova.cangjie.test.builders.TestConfigurationBuilder
import org.cangnova.cangjie.test.directives.CangjieTestDirectives
import org.cangnova.cangjie.test.services.CommonEnvironmentConfigurator

/** 与编译器测试共用配置根的生产入口，模块工厂只消费配置结果，不重新解析指令。 */
fun TestConfigurationBuilder.configurePlatformEnvironmentConfigurators() {
    useDirectives(CangjieTestDirectives)
    useConfigurators(::CommonEnvironmentConfigurator)
}

/**
 * 为测试配置注册 library 编译、反编译与产物缓存服务。
 */
fun TestConfigurationBuilder.configureLibraryCompilationSupport() {
    useAdditionalService<TestModuleCompiler> { CjcTestModuleCompiler }
    useAdditionalService<TestModuleDecompiler> { TestModuleDecompilerDirectory() }
    useAdditionalService(::CompiledLibraryProvider)
}
