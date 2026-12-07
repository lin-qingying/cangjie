/*
 * Copyright 2026 LinQingYing. and contributors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * The use of this source code is governed by the Apache License 2.0,
 * which allows users to freely use, modify, and distribute the code,
 * provided they adhere to the terms of the license.
 *
 * The software is provided "as-is", and the authors are not responsible for
 * any damages or issues arising from its use.
 *
 */

package org.cangnova.cangjie.cfir.entrypoint.configuration

import org.cangnova.cangjie.cfir.diagnostics.CjRegisteredDiagnosticFactoriesStorage
import org.cangnova.cangjie.cfir.session.CfirInteropTarget
import org.cangnova.cangjie.cfir.session.CfirCjmpMode
import org.cangnova.cangjie.cfir.session.CfirCjmpOptimizationLevel
import org.cangnova.cangjie.cfir.session.CfirConditionalCompilationSettings
import org.cangnova.cangjie.LanguageFeature
import org.cangnova.cangjie.config.CjmpCommonPartInputs
import org.cangnova.cangjie.config.CompilerConfiguration
import org.cangnova.cangjie.config.CompilerConfigurationKey
import org.cangnova.cangjie.config.languageVersionSettings
import org.cangnova.cangjie.name.FqName
import java.io.File

/**
 * 前端阶段配置键集合。
 *
 * 对齐 Kotlin 声明：`org.jetbrains.kotlin.cli.FrontendConfigurationKeys`。
 */
object CfirFrontendConfigurationKeys {
    /** 诊断工厂存储键。对齐 Kotlin 键：`DIAGNOSTIC_FACTORIES_STORAGE`。 */
    @JvmField
    val DIAGNOSTIC_FACTORIES_STORAGE =
        CompilerConfigurationKey.create<CjRegisteredDiagnosticFactoriesStorage>("DIAGNOSTIC_FACTORIES_STORAGE")

    /** 是否关闭 prelude。 */
    @JvmField
    val NO_PRELUDE =
        CompilerConfigurationKey.create<Boolean>("NO_PRELUDE")

    /** 是否按无子包模式编译当前源码包。 */
    @JvmField
    val NO_SUB_PACKAGE =
        CompilerConfigurationKey.create<Boolean>("NO_SUB_PACKAGE")

    /** 测试/命令行注入的项目 API level。 */
    @JvmField
    val API_LEVEL =
        CompilerConfigurationKey.create<Int>("API_LEVEL")

    /** 测试/命令行注入的 syscap 配置文件路径。 */
    @JvmField
    val API_LEVEL_SYSCAP_CONFIG_PATH =
        CompilerConfigurationKey.create<String>("API_LEVEL_SYSCAP_CONFIG_PATH")

    /** syscap 配置内相对文件引用的调用方工作目录。 */
    @JvmField
    val API_LEVEL_SYSCAP_BASE_PATH =
        CompilerConfigurationKey.create<String>("API_LEVEL_SYSCAP_BASE_PATH")

    /** 是否按可执行编译目标检查程序入口。 */
    @JvmField
    val CHECK_PROGRAM_ENTRY =
        CompilerConfigurationKey.create<Boolean>("CHECK_PROGRAM_ENTRY")

    /** 是否启用官方 CJMapping 派生。 */
    @JvmField
    val ENABLE_INTEROP_CJMAPPING =
        CompilerConfigurationKey.create<Boolean>("ENABLE_INTEROP_CJMAPPING")

    /** CJMapping 的目标互操作语言。 */
    @JvmField
    val TARGET_INTEROP_LANGUAGE =
        CompilerConfigurationKey.create<CfirInteropTarget>("TARGET_INTEROP_LANGUAGE")

    /** compiler invocation 显式注入的 `@When` 条件环境；禁止由 session 自行补默认值。 */
    @JvmField
    val CONDITIONAL_COMPILATION_SETTINGS =
        CompilerConfigurationKey.create<CfirConditionalCompilationSettings>("CONDITIONAL_COMPILATION_SETTINGS")

    /** 平台入口显式授权的隐式系统注解 ClassId 集合。 */
    @JvmField
    val IMPLICIT_SYSTEM_ANNOTATIONS =
        CompilerConfigurationKey.create<Set<FqName>>("IMPLICIT_SYSTEM_ANNOTATIONS")

    /** 本次编译唯一的 common-part 输入解析结果。 */
    @JvmField
    val CJMP_COMMON_PART_INPUT_RESOLUTION =
        CompilerConfigurationKey.create<CjmpCommonPartInputResolution>("CJMP_COMMON_PART_INPUT_RESOLUTION")

    /** 当前调用是否为 CHIR 输出模式（官方 `outputMode == CHIR` 对位，即编译 common part）。 */
    @JvmField
    val CJMP_CHIR_OUTPUT =
        CompilerConfigurationKey.create<Boolean>("CJMP_CHIR_OUTPUT")

    /** 显式注入的 CJMP 编译模式（测试 `// CJMP_MODE` 与 IDE 模块 kind 用；不设则由选项推导）。 */
    @JvmField
    val CJMP_MODE =
        CompilerConfigurationKey.create<CfirCjmpMode>("CJMP_MODE")

    /** 写出 common part cjo 时内嵌的 debug 选项（官方 `Option::debug` 对位）。 */
    @JvmField
    val CJMP_MODULE_DEBUG =
        CompilerConfigurationKey.create<Boolean>("CJMP_MODULE_DEBUG")

    /** 写出 common part cjo 时内嵌的优化级别（官方 `Option` 优化级别对位）。 */
    @JvmField
    val CJMP_MODULE_OPT_LEVEL =
        CompilerConfigurationKey.create<CfirCjmpOptimizationLevel>("CJMP_MODULE_OPT_LEVEL")
}

/**
 * 诊断工厂存储扩展属性。
 *
 * 对齐 Kotlin 声明：`CompilerConfiguration.diagnosticFactoriesStorage`。
 */
var CompilerConfiguration.diagnosticFactoriesStorage: CjRegisteredDiagnosticFactoriesStorage?
    get() = get(CfirFrontendConfigurationKeys.DIAGNOSTIC_FACTORIES_STORAGE)
    set(value) {
        put(
            CfirFrontendConfigurationKeys.DIAGNOSTIC_FACTORIES_STORAGE,
            requireNotNull(value) { "nullable values are not allowed" },
        )
    }

/**
 * 是否关闭默认 prelude 注入。
 *
 * 该开关影响源码 session 初始化时注册的 [CfirPreludeSettingsComponent]，用于测试或特殊 CLI
 * 场景显式屏蔽标准 prelude 声明。
 */
var CompilerConfiguration.noPrelude: Boolean
    get() = getBoolean(CfirFrontendConfigurationKeys.NO_PRELUDE)
    set(value) {
        put(CfirFrontendConfigurationKeys.NO_PRELUDE, value)
    }

/**
 * 是否按无子包模式编译当前源码包。
 *
 * 官方编译器仅在该模式下把 `internal import` 纳入未使用导入检查；未显式配置时保持
 * 支持子包的默认编译行为。
 */
var CompilerConfiguration.noSubPackage: Boolean
    get() = getBoolean(CfirFrontendConfigurationKeys.NO_SUB_PACKAGE)
    set(value) {
        put(CfirFrontendConfigurationKeys.NO_SUB_PACKAGE, value)
    }

/**
 * 当前项目声明的 API level。
 *
 * 返回 `null` 表示配置未显式提供 API level，后续由 syscap 配置或
 * [CfirApiLevelProvider.DISABLED] 决定最终行为。
 */
var CompilerConfiguration.apiLevel: Int?
    get() = get(CfirFrontendConfigurationKeys.API_LEVEL)
    set(value) {
        if (value == null) return
        put(CfirFrontendConfigurationKeys.API_LEVEL, value)
    }

/**
 * API level 与 syscap 配置文件路径。
 *
 * 该路径由前端 session factory 解析为 [CfirApiLevelProvider]，用于统一生产入口与测试 facade
 * 的 API/syscap 能力判断。
 */
var CompilerConfiguration.apiLevelSyscapConfigPath: String?
    get() = get(CfirFrontendConfigurationKeys.API_LEVEL_SYSCAP_CONFIG_PATH)
    set(value) {
        if (value == null) return
        put(CfirFrontendConfigurationKeys.API_LEVEL_SYSCAP_CONFIG_PATH, value)
    }

/**
 * syscap 配置内部相对路径的解析基准。
 *
 * 官方 cjc 按调用方工作目录解释 JSON 中的设备文件路径；测试 facade 将测试数据目录
 * 显式注入这里，生产入口未设置时使用当前进程工作目录。
 */
var CompilerConfiguration.apiLevelSyscapBasePath: String?
    get() = get(CfirFrontendConfigurationKeys.API_LEVEL_SYSCAP_BASE_PATH)
    set(value) {
        if (value == null) return
        put(CfirFrontendConfigurationKeys.API_LEVEL_SYSCAP_BASE_PATH, value)
    }

/**
 * 是否按可执行目标检查程序入口。
 *
 * 该配置最终进入 [CfirProgramEntrySettingsComponent]，由声明 checker 在完成 resolve 后决定是否
 * 上报缺失入口诊断。
 */
var CompilerConfiguration.checkProgramEntry: Boolean
    get() = getBoolean(CfirFrontendConfigurationKeys.CHECK_PROGRAM_ENTRY)
    set(value) {
        put(CfirFrontendConfigurationKeys.CHECK_PROGRAM_ENTRY, value)
    }

/** 是否启用官方 `--enable-interop-cjmapping` 语义。 */
var CompilerConfiguration.enableInteropCJMapping: Boolean
    get() = getBoolean(CfirFrontendConfigurationKeys.ENABLE_INTEROP_CJMAPPING)
    set(value) {
        put(CfirFrontendConfigurationKeys.ENABLE_INTEROP_CJMAPPING, value)
    }

/** 当前 CJMapping 目标互操作语言。 */
var CompilerConfiguration.targetInteropLanguage: CfirInteropTarget
    get() = get(
        CfirFrontendConfigurationKeys.TARGET_INTEROP_LANGUAGE,
        CfirInteropTarget.NONE,
    )
    set(value) {
        put(CfirFrontendConfigurationKeys.TARGET_INTEROP_LANGUAGE, value)
    }

/** 读取/注入显式 `@When` 条件环境。 */
var CompilerConfiguration.conditionalCompilationSettings: CfirConditionalCompilationSettings?
    get() = get(CfirFrontendConfigurationKeys.CONDITIONAL_COMPILATION_SETTINGS)
    set(value) {
        if (value == null) {
            remove(CfirFrontendConfigurationKeys.CONDITIONAL_COMPILATION_SETTINGS)
        } else {
            put(CfirFrontendConfigurationKeys.CONDITIONAL_COMPILATION_SETTINGS, value)
        }
    }

/**
 * 平台入口注入的隐式系统注解授权。
 *
 * 该配置只表达编译调用方已经确认的能力；解析器和 CJO loader 不得根据路径或包名猜测。
 * 未被调用方显式覆盖时，缺省授权取语言注册表的系统注解集合
 * （[org.cangnova.cangjie.annotations.BuiltInAnnotationRegistry.defaultImplicitSystemAnnotations]），
 * 对齐官方 cjc 对 `.cj.d` 裸 `@APILevel` / `@Hide` 的初始作用域事实。
 */
var CompilerConfiguration.implicitSystemAnnotations: Set<FqName>
    get() = get(CfirFrontendConfigurationKeys.IMPLICIT_SYSTEM_ANNOTATIONS)
        ?: org.cangnova.cangjie.annotations.BuiltInAnnotationRegistry.defaultImplicitSystemAnnotations
    set(value) = put(CfirFrontendConfigurationKeys.IMPLICIT_SYSTEM_ANNOTATIONS, value.toSet())




/** 本次编译唯一的 common-part 输入解析结果；未配置输入时等价于空输入。 */
val CompilerConfiguration.cjmpCommonPartInputResolution: CjmpCommonPartInputResolution
    get() = get(CfirFrontendConfigurationKeys.CJMP_COMMON_PART_INPUT_RESOLUTION)
        ?: CjmpCommonPartInputResolution.Valid(CjmpCommonPartInputs.EMPTY)

/** 当前调用是否为 CHIR 输出模式（编译 common part）。 */
var CompilerConfiguration.cjmpChirOutput: Boolean
    get() = getBoolean(CfirFrontendConfigurationKeys.CJMP_CHIR_OUTPUT)
    set(value) = put(CfirFrontendConfigurationKeys.CJMP_CHIR_OUTPUT, value)

/** 显式注入的 CJMP 编译模式；未设置时由 common-part 选项与输出模式推导。 */
var CompilerConfiguration.cjmpMode: CfirCjmpMode?
    get() = get(CfirFrontendConfigurationKeys.CJMP_MODE)
    set(value) {
        if (value == null) return
        put(CfirFrontendConfigurationKeys.CJMP_MODE, value)
    }

/** 写出 common part cjo 时内嵌的 debug 选项。 */
var CompilerConfiguration.cjmpModuleDebug: Boolean
    get() = getBoolean(CfirFrontendConfigurationKeys.CJMP_MODULE_DEBUG)
    set(value) = put(CfirFrontendConfigurationKeys.CJMP_MODULE_DEBUG, value)

/** 写出 common part cjo 时内嵌的优化级别。 */
var CompilerConfiguration.cjmpModuleOptLevel: CfirCjmpOptimizationLevel
    get() = get(CfirFrontendConfigurationKeys.CJMP_MODULE_OPT_LEVEL)
        ?: CfirCjmpOptimizationLevel.O0
    set(value) = put(CfirFrontendConfigurationKeys.CJMP_MODULE_OPT_LEVEL, value)

/**
 * 按当前语言版本和消费边界归一化 common-part 输入，并写入唯一解析结果。
 *
 * pipeline、测试 facade、depends-on 图与 CJO manager 必须消费该结果；失败时不发布部分输入，
 * 调用方必须报告 [CjmpCommonPartInputResolution.Invalid.message] 并终止。
 */
fun CompilerConfiguration.configureCjmpCommonPartInputs(
    commonPartCjoPaths: List<String>,
    commonPartChirPaths: List<String>,
    consumer: CjmpCommonPartInputConsumer = CjmpCommonPartInputConsumer.FRONTEND,
): CjmpCommonPartInputResolution {
    val protocolResolution = CjmpCommonPartInputResolver.resolve(
        commonPartCjoPaths = commonPartCjoPaths,
        commonPartChirPaths = commonPartChirPaths,
        languageVersionSettings = languageVersionSettings,
        consumer = consumer,
    )
    val resolution =
        when (protocolResolution) {
            is CjmpCommonPartInputResolution.Invalid -> {
                protocolResolution
            }

            is CjmpCommonPartInputResolution.Valid -> {
                // 旧协议只选择最后一个 CJO；丢弃的 argv 路径不能重新成为实际加载输入。
                val inputs = protocolResolution.inputs
                val invalidPath =
                    (inputs.commonPartCjoPaths.asSequence() + inputs.commonPartChirPaths.asSequence())
                        .firstOrNull { path -> !File(path).isFile || !File(path).canRead() }
                if (invalidPath == null) {
                    protocolResolution
                } else {
                    CjmpCommonPartInputResolution.Invalid(
                        kind = CjmpCommonPartInputErrorKind.COMMON_PART_INPUT_FILE_INVALID,
                        commonCjoCount = inputs.commonPartCjoPaths.size,
                        commonChirCount = inputs.commonPartChirPaths.size,
                        inputPath = invalidPath,
                    )
                }
            }
        }
    put(CfirFrontendConfigurationKeys.CJMP_COMMON_PART_INPUT_RESOLUTION, resolution)
    return resolution
}

/**
 * 返回本次编译唯一的 CJMP 输入事实；参数解析失败时不允许进入 session 装配。
 */
fun CompilerConfiguration.requireCjmpCommonPartInputs(): CjmpCommonPartInputs =
    when (val resolution = cjmpCommonPartInputResolution) {
        is CjmpCommonPartInputResolution.Valid -> resolution.inputs
        is CjmpCommonPartInputResolution.Invalid -> error(resolution.message)
    }
