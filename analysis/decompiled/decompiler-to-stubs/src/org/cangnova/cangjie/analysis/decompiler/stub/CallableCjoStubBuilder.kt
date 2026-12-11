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

package org.cangnova.cangjie.analysis.decompiler.stub

import com.intellij.psi.stubs.StubElement
import com.intellij.util.io.StringRef
import org.cangnova.cangjie.builtins.StandardNames.MAIN
import org.cangnova.cangjie.cfir.declarations.*
import org.cangnova.cangjie.cfir.declarations.utils.hasSerializedInitializer
import org.cangnova.cangjie.cfir.patterns.*
import org.cangnova.cangjie.cfir.expressions.CfirExpression
import org.cangnova.cangjie.cfir.expressions.CfirNamedAccessExpression
import org.cangnova.cangjie.cfir.references.CfirNamedReference
import org.cangnova.cangjie.cfir.references.CfirResolvedNamedReference
import org.cangnova.cangjie.cfir.resolve.toSymbol
import org.cangnova.cangjie.cfir.symbols.CfirEnumSymbol
import org.cangnova.cangjie.cfir.types.CfirImplicitTypeRef
import org.cangnova.cangjie.cfir.types.coneTypeOrNull
import org.cangnova.cangjie.psi.CjEnumConstructorTypeEntry
import org.cangnova.cangjie.psi.CjPrimaryConstructor
import org.cangnova.cangjie.psi.CjPropertyBody
import org.cangnova.cangjie.psi.CjDotQualifiedExpression
import org.cangnova.cangjie.psi.CjTypeArgumentList
import org.cangnova.cangjie.psi.CjSecondaryConstructor
import org.cangnova.cangjie.psi.stubs.PatternKind
import org.cangnova.cangjie.psi.stubs.elements.CjStubElementTypes
import org.cangnova.cangjie.psi.stubs.impl.*

/** CJO 二进制 stub 与反编译文本共享此名称，表示不可见的已编译初始化器。 */
public const val COMPILED_DEFAULT_INITIALIZER: String = "COMPILED_CODE"

/**
 * `.cjo` callable stub 构建器。
 *
 * 这里只负责 callable / constructor / pattern variable 以及它们的附属 stub。
 */
internal fun createMainFunctionStub(
    parent: StubElement<*>,
    declaration: org.cangnova.cangjie.cfir.declarations.CfirMainFunction,
    context: CjoStubBuilderContext,
) {
    val fqName = context.packageFqName.firstSegment()?.let { firstSegment ->
        org.cangnova.cangjie.name.FqName(firstSegment.asString()).child(MAIN)
    } ?: context.packageFqName.child(MAIN)
    val functionStub = CangJieMainFunctionStubImpl(
        parent = parent,
        element = CjStubElementTypes.MAIN_FUNC,
        nameRef = StringRef.fromString(MAIN.asString()),
        fqName = fqName,
        origin = context.packageFacadeOrigin,
    )
    createEmptyDeclarationHeaderStubs(
        functionStub,
        createDeclarationModifierMask(declaration, context = context),
        declaration,
    )
    context.typeStubBuilder.createCallableParameterListStub(
        parent = functionStub,
        valueParameters = declaration.valueParameters,
        createEmptyList = true,
    )
    context.typeStubBuilder.createCallableReturnTypeReferenceStub(functionStub, declaration.returnTypeRef)
}

/**
 * 错误函数仍然需要参与 callable 级 stub 视图，
 * 否则包级名字索引会在出错情况下丢失声明轮廓。
 */
internal fun createErrorFunctionStub(
    parent: StubElement<*>,
    declaration: CfirErrorFunction,
    context: CjoStubBuilderContext,
) {
    val fallbackName = declaration.symbol.name
    val functionStub = CangJieNamedFunctionStubImpl(
        parent = parent,
        element = CjStubElementTypes.FUNCTION,
        nameRef = StringRef.fromString(fallbackName.asString()),
        isTopLevel = parent is CangJieFileStubImpl,
        fqName = callableFqName(parent, context, fallbackName),
        hasEmptyBlockBody = false,
        hasBlockBody = false,
        hasBody = false,
        hasTypeParameterListBeforeFunctionName = false,
        origin = context.packageFacadeOrigin.takeIf { parent is CangJieFileStubImpl },
    )
    createEmptyDeclarationHeaderStubs(
        functionStub,
        createDeclarationModifierMask(declaration, context = context, isCallable = true),
        declaration,
    )
}

/**
 * 错误 named-value 统一投影为 property 级 stub，
 * 保证索引层至少保留“名字 + 包归属 + 返回类型存在性”这组稳定轮廓。
 */
internal fun createErrorNamedValueStub(
    parent: StubElement<*>,
    declaration: CfirErrorNamedValue,
    context: CjoStubBuilderContext,
) {
    val propertyStub = CangJiePropertyStubImpl(
        parent = parent,
        name = StringRef.fromString(declaration.name.asString()),
        fqName = callableFqName(parent, context, declaration.name),
        origin = context.packageFacadeOrigin.takeIf { parent is CangJieFileStubImpl },
    )
    createEmptyDeclarationHeaderStubs(
        propertyStub,
        createDeclarationModifierMask(declaration, context = context, isCallable = true),
        declaration,
    )
}

/**
 * 为 CFIR finalizer 构建反编译 PSI stub。
 *
 * finalizer 只存在于类型成员上下文，参数列表固定为空，body 遵循统一的 callable 投影规则。
 */
internal fun createFinalizerStub(
    parent: StubElement<*>,
    declaration: CfirFinalizer,
    context: CjoStubBuilderContext,
) {
    val finalizerStub = CangJieFinalizerStubImpl(
        parent = parent,
        elementType = CjStubElementTypes.FINALIZER,
        containingClassName = StringRef.fromString(context.owningClassSimpleName ?: "finalizer"),
        hasBody = compiledCallableHasBody(declaration, context),
    )
    createEmptyDeclarationHeaderStubs(finalizerStub, modifierMask = 0, declaration = declaration)
    context.typeStubBuilder.createCallableParameterListStub(
        parent = finalizerStub,
        valueParameters = emptyList(),
        createEmptyList = true,
    )
}

/**
 * 为普通函数或特殊成员函数构建反编译 PSI stub。
 *
 * 成员名为 `~init` 或 `init` 时会投影为 finalizer/secondary constructor；
 * 其它函数保留名称、类型参数、值参数、返回类型和可见修饰符。
 */
internal fun createFunctionStub(
    parent: StubElement<*>,
    declaration: CfirNamedFunction,
    context: CjoStubBuilderContext,
) {
    if (context.owningClassSimpleName != null && declaration.name.asString() == "~init") {
        val finalizerStub = CangJieFinalizerStubImpl(
            parent = parent,
            elementType = CjStubElementTypes.FINALIZER,
            containingClassName = StringRef.fromString(context.owningClassSimpleName),
            hasBody = compiledCallableHasBody(declaration, context),
        )
        createEmptyDeclarationHeaderStubs(finalizerStub, modifierMask = 0, declaration = declaration)
        context.typeStubBuilder.createCallableParameterListStub(
            parent = finalizerStub,
            valueParameters = emptyList(),
            createEmptyList = true,
        )
        return
    }

    if (context.owningClassSimpleName != null && declaration.name.asString() == "init") {
        val constructorStub = CangJieConstructorStubImpl<CjSecondaryConstructor>(
            parent = parent,
            elementType = CjStubElementTypes.SECONDARY_CONSTRUCTOR,
            containingClassName = StringRef.fromString(context.owningClassSimpleName),
            hasBody = compiledCallableHasBody(declaration, context),
            isPrimary = false,
        )
        createEmptyDeclarationHeaderStubs(
            constructorStub,
            createConstructorModifierMask(declaration, isPrimary = false),
            declaration,
        )
        context.typeStubBuilder.createCallableParameterListStub(
            parent = constructorStub,
            valueParameters = declaration.valueParameters,
            createEmptyList = true,
        )
        return
    }

    val hasBody = compiledCallableHasBody(declaration, context)
    val functionStub = CangJieNamedFunctionStubImpl(
        parent = parent,
        element = CjStubElementTypes.FUNCTION,
        nameRef = StringRef.fromString(declaration.name.asString()),
        isTopLevel = parent is CangJieFileStubImpl,
        fqName = callableFqName(parent, context, declaration.name),
        hasEmptyBlockBody = false,
        hasBlockBody = hasBody,
        hasBody = hasBody,
        hasTypeParameterListBeforeFunctionName = false,
        origin = context.packageFacadeOrigin.takeIf { parent is CangJieFileStubImpl },
    )
    createEmptyDeclarationHeaderStubs(
        functionStub,
        createDeclarationModifierMask(declaration, isOperator = declaration.status.isOperator, context = context, isCallable = true),
        declaration,
    )
    createTypeParameterListStub(functionStub, declaration.typeParameters)
    context.typeStubBuilder.createCallableParameterListStub(functionStub, declaration.valueParameters, createEmptyList = true)
    context.typeStubBuilder.createCallableReturnTypeReferenceStub(functionStub, declaration.returnTypeRef)
}

/**
 * 为宏声明构建反编译 PSI stub。
 *
 * 宏与函数共享 callable 头部结构，但使用独立的 `MACRO` stub element type，
 * 以便索引和反编译文本保留仓颉宏声明形态。
 */
internal fun createMacroStub(
    parent: StubElement<*>,
    declaration: CfirMacroDeclaration,
    context: CjoStubBuilderContext,
) {
    val hasBody = compiledCallableHasBody(declaration, context)
    val macroStub = CangJieMacroStubImpl(
        parent = parent,
        element = CjStubElementTypes.MACRO,
        nameRef = StringRef.fromString(declaration.name.asString()),
        isTopLevel = parent is CangJieFileStubImpl,
        fqName = callableFqName(parent, context, declaration.name),
        hasBlockBody = hasBody,
        hasBody = hasBody,
        hasTypeParameterListBeforeFunctionName = false,
        origin = context.packageFacadeOrigin.takeIf { parent is CangJieFileStubImpl },
    )
    createEmptyDeclarationHeaderStubs(
        macroStub,
        createDeclarationModifierMask(declaration, context = context, isCallable = true),
        declaration,
    )
    createTypeParameterListStub(macroStub, declaration.typeParameters)
    context.typeStubBuilder.createCallableParameterListStub(macroStub, declaration.valueParameters, createEmptyList = true)
    context.typeStubBuilder.createCallableReturnTypeReferenceStub(macroStub, declaration.returnTypeRef)
}

/**
 * 为属性声明构建反编译 PSI stub。
 *
 * 属性 stub 会记录名称、全限定名、声明修饰符、声明类型以及必要的 getter/setter body stub。
 */
internal fun createPropertyStub(
    parent: StubElement<*>,
    declaration: CfirProperty,
    context: CjoStubBuilderContext,
) {
    val propertyStub = CangJiePropertyStubImpl(
        parent = parent,
        name = StringRef.fromString(declaration.name.asString()),
        fqName = callableFqName(parent, context, declaration.name),
        origin = context.packageFacadeOrigin.takeIf { parent is CangJieFileStubImpl },
    )
    createEmptyDeclarationHeaderStubs(
        propertyStub,
        createDeclarationModifierMask(declaration, context = context, isCallable = true),
        declaration,
    )
    context.typeStubBuilder.createDeclaredTypeReferenceStub(propertyStub, declaration.returnTypeRef)
    createPropertyBodyStub(propertyStub, declaration, context)
}

/**
 * 为字段变量构建反编译 PSI stub。
 *
 * 顶层字段在仓颉 PSI 中投影为 variable/binding pattern；类型成员字段则投影为 field stub，
 * 两条路径都保留 const/mut、CJO 中存在有效 wire 引用的 initializer 与类型引用信息。
 */
internal fun createFieldStub(
    parent: StubElement<*>,
    declaration: CfirFieldVariable,
    context: CjoStubBuilderContext,
) {
    val hasInitializer = declaration.initializer != null || declaration.hasSerializedInitializer
    if (parent is CangJieFileStubImpl) {
        val variableStub = CangJieVariableStubImpl(
            parent = parent,
            patternKind = PatternKind.BINDING,
            isVar = declaration.isVar,
            isConst = declaration.status.isConst,
            isTopLevel = true,
            hasInitializer = hasInitializer,
            hasReturnTypeRef = declaration.returnTypeRef !is CfirImplicitTypeRef,
            origin = context.packageFacadeOrigin,
        )
        createEmptyDeclarationHeaderStubs(
            variableStub,
            createDeclarationModifierMask(declaration, context = context),
            declaration,
        )
        val bindingPatternStub = CangJieBindingPatternStubImpl(
            parent = variableStub,
            nameRef = StringRef.fromString(declaration.name.asString()),
            fqName = context.packageFqName.child(declaration.name),
        )
        CangJieNameReferenceExpressionStubImpl(bindingPatternStub, StringRef.fromString(declaration.name.asString()))
        context.typeStubBuilder.createDeclaredTypeReferenceStub(variableStub, declaration.returnTypeRef)
        if (hasInitializer) createCompiledInitializerReferenceStub(variableStub)
        return
    }

    val fieldStub = CangJieFieldStubImpl(
        parent = parent,
        name = StringRef.fromString(declaration.name.asString()),
        fqName = callableFqName(parent, context, declaration.name),
        isVar = declaration.isVar,
        isConst = declaration.status.isConst,
        hasInitializer = hasInitializer,
        hasReturnTypeRef = declaration.returnTypeRef !is CfirImplicitTypeRef,
        origin = context.packageFacadeOrigin.takeIf { parent is CangJieFileStubImpl },
    )
    createEmptyDeclarationHeaderStubs(
        fieldStub,
        createDeclarationModifierMask(declaration, context = context),
        declaration,
    )
    context.typeStubBuilder.createDeclaredTypeReferenceStub(fieldStub, declaration.returnTypeRef)
    if (hasInitializer) createCompiledInitializerReferenceStub(fieldStub)
}

/**
 * 为模式变量构建反编译 PSI stub。
 *
 * 该入口保留变量层面的 mut/const/initializer/类型信息，并递归构造具体 pattern stub。
 */
internal fun createPatternVariableStub(
    parent: StubElement<*>,
    declaration: CfirPatternVariable,
    context: CjoStubBuilderContext,
) {
    validateDeclarationPattern(declaration, declaration.pattern, "pattern")
    check(context.owningClassFqName == null || declaration.pattern is CfirBindingPattern) {
        "Invalid declaration pattern at pattern (${declaration.pattern::class.simpleName}), " +
            "source=${declaration.cjoDeclarationOrigin ?: declaration.source}: a nominal member requires a binding declaration pattern"
    }
    val hasInitializer = declaration.initializer != null || declaration.hasSerializedInitializer ||
        declaration.pattern.bindingVariables().any { it.hasSerializedInitializer }
    val variableStub = CangJieVariableStubImpl(
        parent = parent,
        patternKind = declaration.pattern.toPatternKind(),
        isVar = declaration.isVar,
        isConst = declaration.status.isConst,
        isTopLevel = parent is CangJieFileStubImpl,
        hasInitializer = hasInitializer,
        hasReturnTypeRef = declaration.returnTypeRef !is CfirImplicitTypeRef,
        origin = context.packageFacadeOrigin.takeIf { parent is CangJieFileStubImpl },
    )
    createEmptyDeclarationHeaderStubs(
        variableStub,
        createDeclarationModifierMask(declaration, context = context),
        declaration,
    )
    createPatternStub(declaration.pattern, variableStub, context, parent)
    context.typeStubBuilder.createDeclaredTypeReferenceStub(variableStub, declaration.returnTypeRef)
    if (hasInitializer) createCompiledInitializerReferenceStub(variableStub)
}

/** 为 binary initializer placeholder 构建与反编译文本相同的引用表达式子树。 */
internal fun createCompiledInitializerReferenceStub(parent: StubElement<*>) {
    CangJieNameReferenceExpressionStubImpl(
        parent = parent,
        referencedName = StringRef.fromString(COMPILED_DEFAULT_INITIALIZER),
    )
}

/**
 * 为构造函数构建 primary 或 secondary constructor stub。
 *
 * 反序列化出的构造函数通过 CFIR 的 `isPrimary` 语义标记区分 primary/secondary，
 * 并使用上下文中的所属类型短名作为 constructor stub 的 containing class name。
 */
internal fun createConstructorStub(
    parent: StubElement<*>,
    declaration: CfirConstructor,
    context: CjoStubBuilderContext,
) {
    val containingClassSimpleName = context.owningClassSimpleName ?: declaration.symbol.callableId.callableName.asString()
    val isPrimary = declaration.isPrimary
    if (isPrimary) {
        val constructorStub = CangJieConstructorStubImpl<CjPrimaryConstructor>(
            parent = parent,
            elementType = CjStubElementTypes.PRIMARY_CONSTRUCTOR,
            containingClassName = StringRef.fromString(containingClassSimpleName),
            hasBody = compiledCallableHasBody(declaration, context),
            isPrimary = true,
        )
        createEmptyDeclarationHeaderStubs(
            constructorStub,
            createConstructorModifierMask(declaration, isPrimary = true),
            declaration,
        )
        context.typeStubBuilder.createCallableParameterListStub(
            parent = constructorStub,
            valueParameters = declaration.valueParameters,
            createEmptyList = true,
        )
    } else {
        val constructorStub = CangJieConstructorStubImpl<CjSecondaryConstructor>(
            parent = parent,
            elementType = CjStubElementTypes.SECONDARY_CONSTRUCTOR,
            containingClassName = StringRef.fromString(containingClassSimpleName),
            hasBody = compiledCallableHasBody(declaration, context),
            isPrimary = false,
        )
        createEmptyDeclarationHeaderStubs(
            constructorStub,
            createConstructorModifierMask(declaration, isPrimary = false),
            declaration,
        )
        context.typeStubBuilder.createCallableParameterListStub(
            parent = constructorStub,
            valueParameters = declaration.valueParameters,
            createEmptyList = true,
        )
    }
}

/**
 * 为枚举构造项构建反编译 PSI stub。
 *
 * 枚举构造项参数在 stub 层以类型列表保存，后续文本渲染会把这些类型渲染为 enum entry 参数。
 */
internal fun createEnumConstructorStub(
    parent: StubElement<*>,
    declaration: CfirEnumConstructor,
    context: CjoStubBuilderContext,
) {
    val enumConstructorStub = CangJieEnumConstructorStubImpl(
        type = CjStubElementTypes.ENUM_CONSTRUCTOR,
        parent = parent,
        name = StringRef.fromString(declaration.name.asString()),
        typeCount = declaration.valueParameters.size,
        enumFqName = StringRef.fromString(context.owningClassFqName?.asString()),
    )
    // 对齐其它声明 stub 入口：parser 解析 enum 构造项时稳定生成空 ANNOTATIONS 与空 MODIFIER_LIST，
    // 缺失会导致 stub 数与 AST 节点数不对账，在 calcStubTree reconcile 时抛 AssertionError。
    createEmptyDeclarationHeaderStubs(enumConstructorStub, modifierMask = 0, declaration = declaration)
    if (declaration.valueParameters.isNotEmpty()) {
        val typeListStub = CangJiePlaceHolderStubImpl<CjEnumConstructorTypeEntry>(
            enumConstructorStub,
            CjStubElementTypes.TYPE_LIST,
        )
        declaration.valueParameters.forEach { valueParameter ->
            context.typeStubBuilder.createDeclaredTypeReferenceStub(typeListStub, valueParameter.returnTypeRef)
        }
    }
}

/**
 * 递归构建 CFIR pattern 对应的 PSI pattern stub。
 *
 * 只构造已经完整验证的声明模式；表达式模式不丢弃宿主后伪装为变量声明。
 */
private fun createPatternStub(
    pattern: CfirPattern,
    parent: StubElement<*>,
    context: CjoStubBuilderContext,
    declarationParent: StubElement<*>,
) {
    when (pattern) {
        is CfirBindingPattern -> {
            val bindingStub = CangJieBindingPatternStubImpl(
                parent = parent,
                nameRef = StringRef.fromString(pattern.name.asString()),
                fqName = if (pattern.bindingVariable!!.isLocal) null else callableFqName(declarationParent, context, pattern.name),
            )
            CangJieNameReferenceExpressionStubImpl(bindingStub, StringRef.fromString(pattern.name.asString()))
        }

        is CfirTuplePattern -> {
            val tupleStub = CangJieTuplePatternStubImpl(parent)
            pattern.elements.forEach { element ->
                createPatternStub(element, tupleStub, context, declarationParent)
            }
        }

        is CfirEnumPattern -> {
            val enumStub = CangJieEnumPatternStubImpl(parent)
            createPatternConstructorStub(enumStub, pattern.constructor, context)
            pattern.arguments.forEach { argument ->
                createPatternStub(argument, enumStub, context, declarationParent)
            }
        }

        is CfirWildcardPattern -> CangJieWildcardPatternStubImpl(parent)

        is CfirTypePattern, is CfirCatchPattern, is CfirCommandTypePattern,
        is CfirVarOrEnumPattern, is CfirConstPattern, is CfirExpressionPattern, is CfirOrPattern ->
            error("This pattern cannot form a declaration header: ${pattern::class.simpleName}")
    }
}

/** 在创建任何变量/子模式 stub 前验证完整声明域，错误保留真实声明来源和子项位置。 */
private fun validateDeclarationPattern(declaration: CfirPatternVariable, pattern: CfirPattern, path: String) {
    fun requirePattern(valid: Boolean, reason: String) {
        check(valid) { "Invalid declaration pattern at $path (${pattern::class.simpleName}), " +
            "source=${declaration.cjoDeclarationOrigin ?: declaration.source}: $reason" }
    }
    when (pattern) {
        is CfirBindingPattern -> {
            requirePattern(pattern.nestedPattern == null, "a binding has no nested declaration pattern")
            val variable = pattern.bindingVariable
            requirePattern(variable != null && variable.symbol.isBound && variable.symbol.cfir === variable,
                "the binding requires its completed declaration")
            requirePattern(variable!!.name == pattern.name && variable.symbol.callableId.callableName == pattern.name,
                "the pattern name must match its completed binding identity")
        }
        is CfirWildcardPattern -> Unit
        is CfirTuplePattern -> pattern.elements.forEachIndexed { index, element ->
            validateDeclarationPattern(declaration, element, "$path.tuple[$index]")
        }
        is CfirEnumPattern -> {
            val session = declaration.moduleData.session
            val enumType = pattern.semanticTypeRef?.coneTypeOrNull?.expandedPatternEnumType(session)
            val enumSymbol = enumType?.lookupTag?.toSymbol(session) as? CfirEnumSymbol
            val constructor = (pattern.constructorReference as? CfirResolvedNamedReference)?.resolvedSymbol
            requirePattern(enumSymbol != null && enumSymbol.isBound &&
                enumSymbol.cfir.declarations.filterIsInstance<CfirEnumConstructor>().singleOrNull()?.symbol === constructor,
                "an irrefutable enum pattern requires its actual single constructor")
            requirePattern((constructor?.cfir as? CfirEnumConstructor)?.valueParameters?.size == pattern.arguments.size,
                "enum arguments must match the completed constructor")
            validatePatternConstructor(pattern.constructor)
            pattern.arguments.forEachIndexed { index, argument ->
                validateDeclarationPattern(declaration, argument, "$path.enum[$index]")
            }
        }
        is CfirTypePattern, is CfirCatchPattern, is CfirCommandTypePattern,
        is CfirVarOrEnumPattern, is CfirConstPattern, is CfirExpressionPattern, is CfirOrPattern ->
            requirePattern(false, "this pattern cannot form a declaration header")
    }
}

/** enum 构造器保留真实引用路径；不从类型或第一个绑定名反推构造器。 */
private fun validatePatternConstructor(expression: CfirExpression) {
    val access = expression as? CfirNamedAccessExpression
        ?: error("An enum declaration pattern requires its actual constructor reference")
    check(access.calleeReference is CfirNamedReference)
    access.explicitReceiver?.let(::validatePatternConstructor)
}

private fun createPatternConstructorStub(parent: StubElement<*>, expression: CfirExpression, context: CjoStubBuilderContext) {
    val access = expression as CfirNamedAccessExpression
    val receiver = access.explicitReceiver
    val referenceParent = if (receiver == null) parent else {
        CangJiePlaceHolderStubImpl<CjDotQualifiedExpression>(parent, CjStubElementTypes.DOT_QUALIFIED_EXPRESSION).also {
            createPatternConstructorStub(it, receiver, context)
        }
    }
    val reference = access.calleeReference as CfirNamedReference
    val referenceStub = CangJieNameReferenceExpressionStubImpl(referenceParent, StringRef.fromString(reference.name.asString()))
    if (access.typeArguments.isNotEmpty()) {
        val arguments = CangJiePlaceHolderStubImpl<CjTypeArgumentList>(referenceStub, CjStubElementTypes.TYPE_ARGUMENT_LIST)
        access.typeArguments.forEach { argument ->
            val projection = CangJieTypeProjectionStubImpl(arguments, 0)
            context.typeStubBuilder.createTypeReferenceStub(projection, argument)
        }
    }
}

/**
 * 为可带实现的 compiled property 创建 getter/setter body stub。
 *
 * abstract/foreign 属性不产生 body；mut 属性额外创建 setter accessor。
 */
private fun createPropertyBodyStub(
    propertyStub: CangJiePropertyStubImpl,
    declaration: CfirProperty,
    context: CjoStubBuilderContext,
) {
    if (!compiledPropertyHasBody(declaration.status, context)) return

    val propertyBodyStub = CangJiePlaceHolderStubImpl<CjPropertyBody>(
        propertyStub,
        CjStubElementTypes.PROPERTY_BODY,
    )
    createPropertyAccessorStub(
        parent = propertyBodyStub,
        isGetter = true,
        context = context,
    )
    if (declaration.status.isMut) {
        val setterParameterName =
            declaration.setter
                ?.valueParameters
                ?.singleOrNull()
                ?.name
                ?.takeUnless { it.isSpecial }
                ?.asString()
                ?: PROPERTY_SETTER_PARAMETER_NAME
        createPropertyAccessorStub(
            parent = propertyBodyStub,
            isGetter = false,
            context = context,
            setterParameterName = setterParameterName,
        )
    }
}

/**
 * 创建单个 property accessor stub。
 *
 * 必须与反编译文本 reparse 后的 AST stubbable 节点一一对应：
 * - getter：空 VALUE_PARAMETER_LIST（对齐 `get()` / 函数空参列表）
 * - setter：无类型 `value` 参数（对齐反编译文本 `set(value)` 的 PSI 结构）
 *
 * 否则 `std.core.cjo` 等大体量文件会在 calcStubTree reconcile 时失败。
 */
private fun createPropertyAccessorStub(
    parent: StubElement<*>,
    isGetter: Boolean,
    context: CjoStubBuilderContext,
    setterParameterName: String = PROPERTY_SETTER_PARAMETER_NAME,
) {
    val accessorStub = CangJiePropertyAccessorStubImpl(
        parent = parent,
        isGetter = isGetter,
        hasBody = true,
        hasBlockBody = true,
    )
    // getter/setter 独立拥有声明前缀，不能因反编译文本没有显式注解或修饰符就省略这两个节点。
    createEmptyDeclarationHeaderStubs(accessorStub)
    if (isGetter) {
        // 对齐 createCallableParameterListStub(..., createEmptyList = true) 与 parsePropertyGet
        context.typeStubBuilder.createEmptyParameterListStub(accessorStub)
    } else {
        context.typeStubBuilder.createSimpleParameterListStub(
            parent = accessorStub,
            parameterNames = listOf(setterParameterName),
        )
    }
}

/**
 * 判断 compiled property 是否应该在反编译文本中显示 body 占位。
 */
private fun compiledPropertyHasBody(status: CfirDeclarationStatus, context: CjoStubBuilderContext): Boolean {
    // JavaMirror 属性在源码中只保留属性签名；官方 parser 自行插入访问器签名。
    return !context.owningClassIsJavaMirror && !status.isAbstract && !status.isForeign
}

/**
 * 反编译 setter accessor 默认参数名。
 */
private const val PROPERTY_SETTER_PARAMETER_NAME = "value"

/**
 * 将 CFIR pattern 类型映射为 PSI variable stub 使用的 pattern kind。
 */
private fun CfirPattern.toPatternKind(): PatternKind = when (this) {
    is CfirBindingPattern -> PatternKind.BINDING
    is CfirTuplePattern -> PatternKind.TUPLE
    is CfirEnumPattern -> PatternKind.ENUM
    is CfirWildcardPattern -> PatternKind.WILDCARD
    is CfirTypePattern, is CfirCatchPattern, is CfirCommandTypePattern,
    is CfirVarOrEnumPattern, is CfirConstPattern, is CfirExpressionPattern, is CfirOrPattern ->
        error("This pattern cannot form a declaration header: ${this::class.simpleName}")
}

/**
 * 计算 callable 声明在反编译 stub 中应记录的全限定名。
 *
 * 顶层声明和 extend body 声明需要可索引的 FqName；普通成员声明由所属类型结构承载 owner，
 * 因此返回 `null`。
 */
private fun callableFqName(
    parent: StubElement<*>,
    context: CjoStubBuilderContext,
    name: org.cangnova.cangjie.name.Name,
): org.cangnova.cangjie.name.FqName? {
    return if (parent is CangJieFileStubImpl || context.isExtendBody) {
        composeQualifiedName(context.packageFqName, context.owningClassFqName, name)
    } else {
        null
    }
}

/**
 * 判断 compiled callable 是否应该在反编译文本中显示 body 占位。
 */
private fun compiledCallableHasBody(declaration: CfirMemberDeclaration, context: CjoStubBuilderContext): Boolean {
    val modality = declaration.status.modality
    return !context.owningClassIsJavaMirror &&
            (modality == org.cangnova.cangjie.descriptors.Modality.FINAL ||
                    modality == org.cangnova.cangjie.descriptors.Modality.OPEN) &&
            !declaration.status.isAbstract &&
            !declaration.status.isForeign &&
            declaration.annotationInfo?.isIntrinsic != true &&
            declaration.serializedInteropFacts?.isIntrinsic != true
}
