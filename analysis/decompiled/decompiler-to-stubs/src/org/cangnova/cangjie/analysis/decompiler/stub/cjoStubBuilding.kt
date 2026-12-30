package org.cangnova.cangjie.analysis.decompiler.stub

import PackageFormat.PackageKind
import com.intellij.openapi.progress.ProgressManager
import com.intellij.psi.stubs.StubElement
import com.intellij.util.io.StringRef
import org.cangnova.cangjie.cfir.declarations.*
import org.cangnova.cangjie.cfir.expressions.CfirAnnotationCall
import org.cangnova.cangjie.cfir.expressions.builtInDescriptor
import org.cangnova.cangjie.cfir.types.coneType
import org.cangnova.cangjie.cfir.patterns.bindingVariables
import org.cangnova.cangjie.annotations.CangjieAnnotationIdentity
import org.cangnova.cangjie.annotations.BuiltInAnnotationKind
import org.cangnova.cangjie.annotations.BuiltInAnnotationRegistry
import org.cangnova.cangjie.cfir.serialization.cjo.CjoImportEntry
import org.cangnova.cangjie.lexer.CjTokens
import org.cangnova.cangjie.name.FqName
import org.cangnova.cangjie.name.ClassId
import org.cangnova.cangjie.name.Name
import org.cangnova.cangjie.descriptors.Visibilities
import org.cangnova.cangjie.descriptors.Modality
import org.cangnova.cangjie.psi.CjAnnotations
import org.cangnova.cangjie.psi.CjDotQualifiedExpression
import org.cangnova.cangjie.psi.CjImportList
import org.cangnova.cangjie.psi.CjTypeParameterList
import org.cangnova.cangjie.psi.stubs.CangJieFileStubKind
import org.cangnova.cangjie.psi.stubs.CangJieCompiledDeclarationMetadata
import org.cangnova.cangjie.psi.stubs.CangJieCompiledSetterParameter
import org.cangnova.cangjie.psi.stubs.CangJieCompiledDeclarationStatus
import org.cangnova.cangjie.psi.stubs.CangJieCompiledDeclarationStatus.Flag
import org.cangnova.cangjie.psi.stubs.CangJieImportDirectiveStub
import org.cangnova.cangjie.psi.stubs.ImportPathStubData
import org.cangnova.cangjie.psi.stubs.elements.CjStubElementTypes
import org.cangnova.cangjie.psi.stubs.impl.*

/**
 * `.cjo` file stub 构建入口。
 *
 * 这里只保留 file-stub 和 declaration 分发，不承载 class/callable/type 的细节构造。
 */
internal fun createDecompiledFileStub(
    loadedPackage: LoadedCjoPackage,
    declarations: List<CfirDeclaration>,
): CangJieFileStubImpl {
    val hasTopLevelCallables =
        declarations.any {
            it is CfirNamedFunction ||
                it is CfirMainFunction ||
                it is CfirProperty ||
                it is CfirFieldVariable ||
                it is CfirPatternVariable ||
                it is CfirMacroDeclaration ||
                it is CfirErrorFunction ||
                it is CfirErrorNamedValue
        }
    val stubKind =
        DecompiledFileStubKinds.inferKind(
            packageFqName = loadedPackage.packageFqName,
            sourceFiles = loadedPackage.header.allFiles,
            hasTopLevelCallables = hasTopLevelCallables,
        )
    val fileStub =
        CangJieFileStubImpl(
            file = null,
            kind = stubKind,
        )
    val packageDirectiveStub =
        CangJiePackageDirectiveStubImpl(
            parent = fileStub,
            isMacroPackage = loadedPackage.header.kind == PackageKind.Macro,
        )
    // 包头与源码 parser 使用相同的前缀层级；空注解/修饰符节点也属于 compiled PSI 的正式结构。
    createEmptyDeclarationHeaderStubs(packageDirectiveStub)
    createPackageNameExpressionStubs(packageDirectiveStub, loadedPackage.packageFqName.pathSegments())
    val importListStub = CangJiePlaceHolderStubImpl<CjImportList>(fileStub, CjStubElementTypes.IMPORT_LIST)
    createImportDirectiveStubs(importListStub, fileStub.getPackageFqName(), loadedPackage)

    val context =
        CjoStubBuilderContext(
            packageFqName = loadedPackage.packageFqName,
            packageFacadeOrigin = stubKind.facadeOrigin(),
        )
    declarations.forEach { declaration ->
        createDeclarationStub(fileStub, declaration, context)
    }
    return fileStub
}

/**
 * 从文件 stub kind 中提取 package facade origin。
 *
 * 只有 facade kind 需要 origin 信息；普通 file kind 不参与顶层 callable facade 索引。
 */
private fun CangJieFileStubKind.facadeOrigin(): CangJieStubOrigin.Facade? {
    val facade = this as? CangJieFileStubKind.WithPackage.Facade ?: return null
    return CangJieStubOrigin.Facade(facade.facadeFqName.asString().replace('.', '/'))
}

/**
 * 根据 `.cjo` header 中的 import 信息创建 PSI import directive stub。
 *
 * 新格式优先使用结构化 [CjoImportEntry]；旧格式回退到字符串 import 列表，并继续保留 all-under 标记。
 */
private fun createImportDirectiveStubs(
    parent: StubElement<*>,
    packageFqName: FqName,
    loadedPackage: LoadedCjoPackage,
) {
    val importItems =
        if (loadedPackage.header.fileImportEntries.isNotEmpty()) {
            loadedPackage.header.fileImportEntries.mapNotNull(::toStubImportItemInfo)
        } else {
            loadedPackage.header.imports.filter(String::isNotBlank).map { importPath ->
                CangJieImportDirectiveStub.ImportItemInfo(
                    importedFqName = FqName(importPath.removeSuffix(".*")),
                    isAllUnder = importPath.endsWith(".*"),
                    aliasName = null,
                )
            }
        }
    importItems.forEach { item ->
        val importDirectiveStub = CangJieImportDirectiveStubImpl(parent, packageFqName, isValidSyntax = true)
        val itemStub =
            CangJieImportItemStubImpl(
                importDirectiveStub,
                ImportPathStubData(
                    item.organizationName,
                    item.importedFqName,
                    item.organizationName != null,
                    item.organizationName != null,
                    item.importedFqName != null,
                    true,
                ),
                item.isAllUnder,
                item.aliasName,
            )
        item.organizationName?.let { createNameReferenceStub(itemStub, it) }
        createPackageNameExpressionStubs(itemStub, item.importedFqName?.pathSegments().orEmpty())
        item.aliasName?.takeIf(String::isNotBlank)?.let { aliasName ->
            CangJieImportAliasStubImpl(itemStub, StringRef.fromString(aliasName))
        }
    }
}

/**
 * 按源码 PSI 的 dot-qualified 结构创建 package name 表达式 stub。
 */
private fun createPackageNameExpressionStubs(
    parent: StubElement<*>,
    segments: List<Name>,
) {
    when (segments.size) {
        0 -> {
            Unit
        }

        1 -> {
            createNameReferenceStub(parent, segments.single())
        }

        else -> {
            val dotQualifiedExpressionStub =
                CangJiePlaceHolderStubImpl<CjDotQualifiedExpression>(
                    parent,
                    CjStubElementTypes.DOT_QUALIFIED_EXPRESSION,
                )
            createPackageNameExpressionStubs(dotQualifiedExpressionStub, segments.dropLast(1))
            createNameReferenceStub(dotQualifiedExpressionStub, segments.last())
        }
    }
}

/**
 * 创建单个名称引用表达式 stub。
 */
private fun createNameReferenceStub(
    parent: StubElement<*>,
    name: Name,
) {
    CangJieNameReferenceExpressionStubImpl(parent, StringRef.fromString(name.asString()))
}

/**
 * 源码 parser 会为声明级节点稳定生成空注解列表和空 modifier list。
 *
 * `.cjo` binary stub 也必须保留这一层级及显式传入的声明状态，否则 `CjDecompiledFile.calcStubTree()`
 * 会在 binary stub 与 decompiled text AST stub 之间发生结构不一致。
 */
internal fun createEmptyDeclarationHeaderStubs(
    parent: StubElement<*>,
    modifierMask: Long = 0,
    declaration: CfirDeclaration? = null,
) {
    val annotationsStub = CangJiePlaceHolderStubImpl<CjAnnotations>(parent, CjStubElementTypes.ANNOTATIONS)
    if (declaration == null) {
        CangJieModifierListStubImpl(parent, modifierMask, CjStubElementTypes.MODIFIER_LIST)
        return
    }
    val annotationCalls = declaration.annotations.filterIsInstance<CfirAnnotationCall>()
    annotationCalls.forEach { annotation ->
        val platformIdentity = annotation.annotationIdentity as? CangjieAnnotationIdentity.PlatformDerived
        val name =
            annotation.annotationSourceName
                ?.removePrefix("@!")
                ?.removePrefix("@")
                ?.takeIf(String::isNotBlank)
                ?: platformIdentity?.sourceName
                ?: annotation.annotationClassId?.asSingleFqName()?.asString()
                ?: annotation.builtInDescriptor?.sourceName
                ?: return@forEach
        // Official platform annotations can have an AnnoKind without a
        // constructor target in older CJO revisions.  Preserve the resolved
        // platform identity in the decompiled PSI stub by synthesizing the
        // top-level ClassId from the already-resolved identity; never infer it
        // from the short source spelling.
        val annotationClassId =
            annotation.annotationClassId
                ?: platformIdentity?.classFqName?.let(ClassId::topLevel)
        val annotationStub =
            CangJieAnnotationStubImpl(
                parent = annotationsStub,
                shortName = StringRef.fromString(name.substringAfterLast('.')),
                hasValueArguments = annotation.argumentList.arguments.isNotEmpty(),
                classId = annotationClassId,
                builtInKind = annotation.annotationKind ?: annotation.builtInDescriptor?.kind,
                compileTimeVisible = annotation.isCompileTimeVisible == true,
            )
        createAnnotationChildrenStubs(annotationStub, annotation, name)
    }
    // CJO 的属性位也是注解身份的来源；恢复语法需要的 marker，避免重解析丢失宿主规则。
    // Mirror 属性还会继承到成员上，只有对应源码目标可恢复成显式注解。
    val serialized = declaration.serializedInteropFacts
    val attributeAnnotations =
        buildList {
            if (declaration.annotationInfo?.isIntrinsic == true || serialized?.isIntrinsic == true) {
                add(BuiltInAnnotationKind.INTRINSIC)
            }
            if (declaration is CfirClassLikeDeclaration && serialized?.isJavaMirror == true) {
                add(BuiltInAnnotationKind.JAVA_MIRROR)
            }
            if ((
                    declaration is CfirClassLikeDeclaration ||
                        (declaration is CfirNamedFunction && declaration.symbol.callableId.classId == null)
                ) &&
                serialized?.isObjCMirror == true
            ) {
                add(BuiltInAnnotationKind.OBJ_C_MIRROR)
            }
        }
    for (kind in attributeAnnotations) {
        if (annotationCalls.any { it.annotationKind == kind || it.builtInDescriptor?.kind == kind }) continue
        val descriptor = checkNotNull(BuiltInAnnotationRegistry.findLanguageBuiltIn(kind))
        val annotationStub =
            CangJieAnnotationStubImpl(
                parent = annotationsStub,
                shortName = StringRef.fromString(descriptor.sourceName),
                hasValueArguments = false,
                classId = null,
                builtInKind = kind,
                compileTimeVisible = false,
            )
        createAnnotationChildrenStubs(annotationStub, descriptor.sourceName, emptyList())
    }
    // global wire VarDecl 的语义状态属于唯一 named leaf；无绑定或解构模式回退到容器状态。
    val status =
        when (declaration) {
            is CfirPatternVariable -> {
                val bindings = declaration.pattern.bindingVariables()
                bindings.singleOrNull()?.status ?: declaration.status
            }

            is CfirMemberDeclaration -> {
                declaration.status
            }

            else -> {
                error("CJO declaration header requires a member declaration: ${declaration::class}")
            }
        }
    val property = declaration as? CfirProperty
    val metadata =
        CangJieCompiledDeclarationMetadata(
            status = status.toCompiledStatus(),
            getterStatus = (declaration as? CfirProperty)?.getter?.status?.toCompiledStatus(),
            setterStatus = (declaration as? CfirProperty)?.setter?.status?.toCompiledStatus(),
            declarationIndex =
                if (declaration is CfirProperty) {
                    checkNotNull(declaration.cjoDeclarationIndex)
                    { "CJO property is missing its binary declaration index" }
                } else {
                    declaration.cjoDeclarationIndex
                },
            setterParameter =
                property?.let { prop ->
                    prop.setter?.valueParameters?.single()?.let { parameter ->
                        check(parameter.returnTypeRef.coneType == prop.returnTypeRef.coneType)
                        { "CJO setter parameter type disagrees with its property signature" }
                        CangJieCompiledSetterParameter(
                            parameter.name.asString(),
                            parameter.name.isSpecial,
                            parameter.isNamed,
                            parameter.hasInitialDefaultValue,
                            parameter.status.toCompiledStatus(),
                        )
                    }
                },
        )
    CangJieModifierListStubImpl(parent, modifierMask, CjStubElementTypes.MODIFIER_LIST, metadata)
}

/** 保留 CJO reader 的全部状态事实，不以展示 token、body 占位或声明名字重新推导。 */
private fun CfirDeclarationStatus.toCompiledStatus(): CangJieCompiledDeclarationStatus =
    CangJieCompiledDeclarationStatus(
        visibility = visibility,
        modality = checkNotNull(modality) { "CJO declaration has no effective modality" },
        visibilityExplicitness = CangJieCompiledDeclarationStatus.Explicitness.valueOf(visibilityExplicitness.name),
        modalityExplicitness = CangJieCompiledDeclarationStatus.Explicitness.valueOf(modalityExplicitness.name),
        bodyPresence = CangJieCompiledDeclarationStatus.BodyPresence.valueOf(bodyPresence.name),
        flags =
            buildSet {
                if (isDeclarationFile) add(Flag.DECLARATION_FILE)
                if (isVisibilityExplicit) add(Flag.VISIBILITY_EXPLICIT)
                if (isModalityExplicit) add(Flag.MODALITY_EXPLICIT)
                if (isAbstractExplicit) add(Flag.ABSTRACT_EXPLICIT)
                if (isOverride) add(Flag.OVERRIDE)
                if (isOperator) add(Flag.OPERATOR)
                if (isStatic) add(Flag.STATIC)
                if (isConst) add(Flag.CONST)
                if (isMut) add(Flag.MUT)
                if (isUnsafe) add(Flag.UNSAFE)
                if (isForeign) add(Flag.FOREIGN)
                if (isC) add(Flag.C)
                if (isCommon) add(Flag.COMMON)
                if (isFromCommonPart) add(Flag.FROM_COMMON_PART)
                if (isSpecific) add(Flag.SPECIFIC)
                if (isCommonWithDefault) add(Flag.COMMON_WITH_DEFAULT)
                if (isRedef) add(Flag.REDEF)
                if (isDefault) add(Flag.DEFAULT)
                if (isAbstract) add(Flag.ABSTRACT)
                if (isOpen) add(Flag.OPEN)
                if (isSealed) add(Flag.SEALED)
            },
    )

/**
 * `.cjo` 声明 stub 必须物化源码 PSI 同构的类型参数列表。
 *
 * Low-level stub 反序列化会通过 [org.cangnova.cangjie.psi.CjTypeParameterListOwner.typeParameters]
 * 建立声明局部类型参数作用域；缺失这一层时，签名中的 `T` 会被误判为包名片段。
 */
internal fun createTypeParameterListStub(
    parent: StubElement<*>,
    typeParameters: List<CfirTypeParameter>,
) {
    if (typeParameters.isEmpty()) return
    val typeParameterListStub = CangJiePlaceHolderStubImpl<CjTypeParameterList>(parent, CjStubElementTypes.TYPE_PARAMETER_LIST)
    typeParameters.forEach { typeParameter ->
        CangJieTypeParameterStubImpl(typeParameterListStub, StringRef.fromString(typeParameter.name.asString()))
    }
}

/**
 * 为只关心 operator 状态的 callable 创建修饰符 bit mask。
 */
internal fun createCallableModifierMask(isOperator: Boolean): Long =
    createCallableModifierMask(
        isOperator = isOperator,
        isAbstract = false,
        isStatic = false,
        isForeign = false,
    )

/**
 * 根据 CFIR 声明状态创建 PSI modifier list 使用的 bit mask。
 *
 * 该映射覆盖 abstract/open/static/mut/override/redef/unsafe/operator/foreign 等反编译文本需要展示的修饰符。
 */
internal fun createDeclarationModifierMask(
    declaration: CfirMemberDeclaration,
    isOperator: Boolean = false,
    context: CjoStubBuilderContext? = null,
    isCallable: Boolean = false,
): Long {
    val status = declaration.status
    val forbidVisibilityOnForeign = status.isForeign && declaration !is CfirClassLikeDeclaration
    return ModifierMaskUtils.computeMask(
        hasModifier = { modifier ->
            when (modifier) {
                CjTokens.ABSTRACT_KEYWORD -> {
                    status.isAbstract && (
                        !isCallable ||
                            (status.isAbstractExplicit && status.modalityExplicitness == CfirModifierExplicitness.EXPLICIT) ||
                            context.requiresAbstractModifier(status)
                    )
                }

                CjTokens.OPEN_KEYWORD -> {
                    status.isOpen &&
                        !(declaration is CfirProperty && context?.owningClassIsJavaMirror == true)
                }

                CjTokens.STATIC_KEYWORD -> {
                    status.isStatic
                }

                CjTokens.MUT_KEYWORD -> {
                    status.isMut
                }

                CjTokens.OVERRIDE_KEYWORD -> {
                    status.isOverride
                }

                CjTokens.REDEF_KEYWORD -> {
                    status.isRedef
                }

                CjTokens.UNSAFE_KEYWORD -> {
                    !status.isForeign && status.isUnsafe
                }

                CjTokens.PUBLIC_KEYWORD -> {
                    !status.isForeign && status.visibility == Visibilities.Public
                }

                CjTokens.PRIVATE_KEYWORD -> {
                    !forbidVisibilityOnForeign && status.visibility == Visibilities.Private
                }

                CjTokens.PROTECTED_KEYWORD -> {
                    !forbidVisibilityOnForeign && status.visibility == Visibilities.Protected
                }

                CjTokens.INTERNAL_KEYWORD -> {
                    !forbidVisibilityOnForeign && status.visibility == Visibilities.Internal
                }

                CjTokens.COMMON_KEYWORD -> {
                    status.isCommon && context?.owningClassIsJavaMirror != true
                }

                CjTokens.SPECIFIC_KEYWORD -> {
                    status.isSpecific && context?.owningClassIsJavaMirror != true
                }

                CjTokens.OPERATOR_KEYWORD -> {
                    isOperator
                }

                else -> {
                    false
                }
            }
        },
        hasAdditionalModifier = { keyword ->
            when (keyword) {
                CjTokens.FOREIGN_KEYWORD -> status.isForeign
                CjTokens.CONST_KEYWORD -> declaration is CfirNamedFunction && status.isConst
                else -> false
            }
        },
    )
}

/**
 * 构造器只投影其语法允许的修饰符。
 *
 * 官方 static init 隐含 private，但 STATIC 与访问修饰符互斥；主构造器没有 static/CJMP 修饰符。
 * const 是函数和构造器修饰符，在追加编码位中保存，不改变既有掩码位序。
 */
internal fun createConstructorModifierMask(
    declaration: CfirCallableDeclaration,
    isPrimary: Boolean,
): Long {
    val status = declaration.status
    return ModifierMaskUtils.computeMask(
        hasModifier = { modifier ->
            when (modifier) {
                CjTokens.STATIC_KEYWORD -> !isPrimary && status.isStatic
                CjTokens.PUBLIC_KEYWORD -> !status.isStatic && status.visibility == Visibilities.Public
                CjTokens.PRIVATE_KEYWORD -> !status.isStatic && status.visibility == Visibilities.Private
                CjTokens.PROTECTED_KEYWORD -> !status.isStatic && status.visibility == Visibilities.Protected
                CjTokens.INTERNAL_KEYWORD -> !status.isStatic && status.visibility == Visibilities.Internal
                CjTokens.COMMON_KEYWORD -> !isPrimary && status.isCommon
                CjTokens.SPECIFIC_KEYWORD -> !isPrimary && status.isSpecific
                else -> false
            }
        },
        hasAdditionalModifier = { keyword -> keyword == CjTokens.CONST_KEYWORD && status.isConst },
    )
}

/** extend 本身没有访问修饰符；CJMP 的 common/specific 是其独立的合法声明身份。 */
internal fun createExtendModifierMask(declaration: CfirExtend): Long =
    ModifierMaskUtils.computeMask(
        hasModifier = { modifier ->
            when (modifier) {
                CjTokens.COMMON_KEYWORD -> declaration.status.isCommon
                CjTokens.SPECIFIC_KEYWORD -> declaration.status.isSpecific
                else -> false
            }
        },
    )

/** CJMP 与 JavaMirror 抽象类的成员需要 abstract 修饰符才能在重解析时保留抽象性。 */
private fun CjoStubBuilderContext?.requiresAbstractModifier(status: CfirDeclarationStatus): Boolean {
    val host = this ?: return false
    val hostStatus = host.owningClassStatus ?: return false
    return host.owningClassKind == CjoStubHostKind.CLASS && hostStatus.modality == Modality.ABSTRACT &&
        (host.owningClassIsJavaMirror || hostStatus.isCommon || hostStatus.isSpecific || status.isCommon)
}

/**
 * 根据显式布尔值创建 callable 修饰符 bit mask。
 *
 * 该重载主要服务于测试和没有完整 [CfirDeclarationStatus] 的 callable stub 构造场景。
 */
internal fun createCallableModifierMask(
    isOperator: Boolean = false,
    isAbstract: Boolean = false,
    isOpen: Boolean = false,
    isStatic: Boolean = false,
    isForeign: Boolean = false,
): Long =
    ModifierMaskUtils.computeMask(
        hasModifier = { modifier ->
            when (modifier) {
                CjTokens.OPERATOR_KEYWORD -> isOperator
                CjTokens.ABSTRACT_KEYWORD -> isAbstract
                CjTokens.OPEN_KEYWORD -> isOpen
                CjTokens.STATIC_KEYWORD -> isStatic
                else -> false
            }
        },
        hasAdditionalModifier = { keyword ->
            keyword == CjTokens.FOREIGN_KEYWORD && isForeign
        },
    )

/** 按 CJO 的组织分隔标记和路径段构造单项，不经过文本渲染再解析。 */
private fun toStubImportItemInfo(entry: CjoImportEntry): CangJieImportDirectiveStub.ImportItemInfo? {
    val organization = if (entry.hasDoubleColon) entry.prefixPaths.firstOrNull()?.let(Name::identifier) ?: return null else null
    val prefix = if (entry.hasDoubleColon) entry.prefixPaths.drop(1) else entry.prefixPaths
    val segments = if (entry.isAllUnder) prefix else prefix + entry.identifier
    if (segments.isEmpty() || segments.any(String::isBlank)) return null
    return CangJieImportDirectiveStub.ImportItemInfo(
        importedFqName = FqName.fromSegments(segments),
        isAllUnder = entry.isAllUnder,
        aliasName = entry.aliasName,
        organizationName = organization,
    )
}

/**
 * 根据 CFIR 声明实际类型分派到对应的 `.cjo` stub 构建入口。
 *
 * 不具备独立 PSI 声明形态的宏展开承载节点、accessor、code fragment、匿名函数、类型参数和值参数等节点在这里跳过；
 * 它们会作为所属声明的附属结构由更具体的 builder 处理。
 */
internal fun createDeclarationStub(
    parent: StubElement<*>,
    declaration: CfirDeclaration,
    context: CjoStubBuilderContext,
) {
    ProgressManager.checkCanceled()
    when (declaration) {
        is CfirMainFunction -> {
            createMainFunctionStub(parent, declaration, context)
        }

        is CfirFinalizer -> {
            createFinalizerStub(parent, declaration, context)
        }

        is CfirErrorFunction -> {
            createErrorFunctionStub(parent, declaration, context)
        }

        is CfirErrorNamedValue -> {
            createErrorNamedValueStub(parent, declaration, context)
        }

        is CfirEnumConstructor -> {
            createEnumConstructorStub(parent, declaration, context)
        }

        is CfirEnum -> {
            createEnumStub(parent, declaration, context)
        }

        is CfirExtend -> {
            createExtendStub(parent, declaration, context)
        }

        is CfirClass -> {
            createClassStub(parent, declaration, context)
        }

        is CfirInterface -> {
            createInterfaceStub(parent, declaration, context)
        }

        is CfirStruct -> {
            createStructStub(parent, declaration, context)
        }

        is CfirTypeAlias -> {
            createTypeAliasStub(parent, declaration, context)
        }

        is CfirNamedFunction -> {
            createFunctionStub(parent, declaration, context)
        }

        is CfirMacroDeclaration -> {
            createMacroStub(parent, declaration, context)
        }

        is CfirProperty -> {
            createPropertyStub(parent, declaration, context)
        }

        is CfirFieldVariable -> {
            createFieldStub(parent, declaration, context)
        }

        is CfirPatternVariable -> {
            createPatternVariableStub(parent, declaration, context)
        }

        is org.cangnova.cangjie.cfir.declarations.CfirResourceVariable -> {
            error("Resource variables belong to executable bodies and cannot be library declaration roots")
        }

        is CfirConstructor -> {
            createConstructorStub(parent, declaration, context)
        }

        is CfirPropertyAccessor,
        is CfirMacroExpansionDeclaration,
        is CfirCodeFragment,
        is CfirFile,
        is CfirInvalidDeclaration,
        is CfirAnonymousFunction,
        is CfirPatternBindingVariable,
        is CfirPrimitiveTypeDeclaration,
        is CfirBuiltInDeclaration,
        is CfirTypeParameter,
        is CfirValueParameter,
        -> {
            Unit
        }
    }
}
