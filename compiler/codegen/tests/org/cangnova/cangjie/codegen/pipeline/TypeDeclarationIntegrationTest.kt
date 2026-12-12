package org.cangnova.cangjie.codegen.pipeline

import org.cangnova.cangjie.chir.core.controlflow.ChirBlock
import org.cangnova.cangjie.chir.core.controlflow.ChirReturnTerminator
import org.cangnova.cangjie.chir.core.declaration.DefaultChirClassDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirFunctionDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirVariableDeclaration
import org.cangnova.cangjie.chir.core.expression.ChirMemoryExpression
import org.cangnova.cangjie.chir.core.identity.ChirSemanticId
import org.cangnova.cangjie.chir.core.model.ChirModule
import org.cangnova.cangjie.chir.core.model.ChirPackage
import org.cangnova.cangjie.chir.core.model.ChirPackageMembers
import org.cangnova.cangjie.chir.core.type.ChirBoxType
import org.cangnova.cangjie.chir.core.type.ChirClassType
import org.cangnova.cangjie.chir.core.type.ChirEnumCaseType
import org.cangnova.cangjie.chir.core.type.ChirEnumType
import org.cangnova.cangjie.chir.core.type.ChirNamedType
import org.cangnova.cangjie.chir.core.type.ChirPrimitiveType
import org.cangnova.cangjie.chir.core.type.ChirResolvedTypeRef
import org.cangnova.cangjie.chir.core.type.ChirStructType
import org.cangnova.cangjie.chir.core.type.ChirTypeDeclarationId
import org.cangnova.cangjie.chir.core.type.ChirThisType
import org.cangnova.cangjie.chir.core.value.ChirConstant
import org.cangnova.cangjie.chir.core.value.ChirConstantValue
import org.cangnova.cangjie.codegen.api.ChirCodegenInput
import org.cangnova.cangjie.codegen.api.CodegenOptions
import org.cangnova.cangjie.codegen.diagnostics.CodegenLoweringException
import org.cangnova.cangjie.codegen.context.CGContext
import org.cangnova.cangjie.codegen.structured.StructuredChirLowering
import org.cangnova.cangjie.codegen.types.llvmNominalTypeName
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

/**
 * LLVM nominal type declaration 收集与发射的集成测试。
 */
class TypeDeclarationIntegrationTest {
    /** 空类实例按托管引用传递，独立查询 LLVM 布局确认有效载荷可计算且大小为零。 */
    @Test
    fun `emits a sized empty class layout`() {
        val classId = ChirTypeDeclarationId("demo", "EmptyClass")
        val classType = ChirResolvedTypeRef(ChirClassType(classId))
        val intType = ChirResolvedTypeRef(ChirPrimitiveType.INT32)
        val function = DefaultChirFunctionDeclaration(
            semanticId = ChirSemanticId("fn:empty-class-layout"),
            name = "emptyClassLayout",
            returnType = intType,
            parameters = listOf(
                DefaultChirVariableDeclaration(
                    semanticId = ChirSemanticId("param:empty-class-layout"),
                    name = "value",
                    type = classType,
                    mutable = false,
                ),
            ),
            blocks = listOf(
                ChirBlock(
                    semanticId = ChirSemanticId("block:empty-class-layout"),
                    name = "entry",
                    expressions = emptyList(),
                    terminator = ChirReturnTerminator(
                        semanticId = ChirSemanticId("term:empty-class-layout:return"),
                        returnValue = ChirConstantValue(ChirSemanticId("const:empty-class-layout"), intType, ChirConstant.Integer(java.math.BigInteger.valueOf(0L))),
                    ),
                ),
            ),
            entryBlockId = ChirSemanticId("block:empty-class-layout"),
        )

        val pkg = ChirPackage(
            semanticId = ChirSemanticId("pkg:empty-class-layout"),
            name = "empty_class_layout",
            modules = listOf(
                ChirModule(
                    semanticId = ChirSemanticId("mod:empty-class-layout"),
                    name = "main",
                    declarations = listOf(function),
                ),
            ),
            typeDefinitions = listOf(
                DefaultChirClassDeclaration(
                    semanticId = ChirSemanticId("type:empty-class-layout"),
                    name = classId.qualifiedName,
                    typeDeclarationId = classId,
                ),
            ),
        )
        val ir = generateIr(pkg)
        val layouts = StructuredChirLowering(CGContext(pkg, CodegenOptions(targetDataLayout = "e-p:64:64-p1:64:64")))
            .calculateClassPayloadLayouts()
        assertEquals(0L, layouts.layouts.values.single().size)
        assertTrue("define i32 @emptyClassLayout(ptr addrspace(1) %value)" in ir, ir)
        assertTrue("%class.demo_EmptyClass = type opaque" !in ir, ir)
    }

    /**
     * 验证所有 CHIR 使用点中的 nominal 类型都会收集为 LLVM type declaration。
     */
    @Test
    fun `emits nominal type declarations from all CHIR use sites`() {
        val intType = ChirResolvedTypeRef(ChirPrimitiveType.INT32)
        val recordType = ChirResolvedTypeRef(
            ChirStructType(
                declarationId = ChirTypeDeclarationId("demo", "Record"),
                fieldTypes = listOf(intType),
                typeArguments = listOf(intType),
            ),
        )
        val boxRecordType = ChirResolvedTypeRef(ChirBoxType(recordType))
        val resultEnumType = ChirResolvedTypeRef(
            ChirEnumType(
                declarationId = ChirTypeDeclarationId("demo", "Result"),
                cases = listOf(ChirEnumCaseType("ok", payloadTypes = listOf(recordType))),
            ),
        )

        val function = DefaultChirFunctionDeclaration(
            semanticId = ChirSemanticId("fn:make_record"),
            name = "make_record",
            returnType = recordType,
            parameters = listOf(
                DefaultChirVariableDeclaration(
                    semanticId = ChirSemanticId("param:box"),
                    name = "box",
                    type = boxRecordType,
                    mutable = false,
                ),
                DefaultChirVariableDeclaration(
                    semanticId = ChirSemanticId("param:state"),
                    name = "state",
                    type = resultEnumType,
                    mutable = false,
                ),
            ),
            blocks = listOf(
                ChirBlock(
                    semanticId = ChirSemanticId("block:entry"),
                    name = "entry",
                    expressions = emptyList(),
                    terminator = ChirReturnTerminator(
                        semanticId = ChirSemanticId("term:return"),
                        returnValue = ChirConstantValue(
                            semanticId = ChirSemanticId("const:record"),
                            type = recordType,
                            constant = ChirConstant.Zero,
                        ),
                    ),
                ),
            ),
            entryBlockId = ChirSemanticId("block:entry"),
        )

        val ir = generateIr(
            ChirPackage(
                semanticId = ChirSemanticId("pkg:types"),
                name = "types",
                modules = listOf(
                    ChirModule(
                        semanticId = ChirSemanticId("mod:types"),
                        name = "types",
                        declarations = listOf(function),
                    ),
                ),
            ),
        )

        assertTrue(ir.contains("%struct.demo_Record_int32 = type { i32 }"), ir)
        assertTrue(ir.contains("%box.demo_Record_int32 = type { %struct.demo_Record_int32 }"), ir)
        assertTrue(ir.contains("%enum.demo_Result = type { i32, %struct.demo_Record_int32 }"), ir)
        assertTrue(
            ir.contains("define %struct.demo_Record_int32 @make_record(%box.demo_Record_int32 %box, %enum.demo_Result %state)"),
            ir,
        )
    }

    /**
     * 验证声明类、命名类型和 this 类型使用统一 canonical LLVM 名称。
     */
    @Test
    fun `uses canonical names for declared class named and this types`() {
        val intType = ChirResolvedTypeRef(ChirPrimitiveType.INT32)
        val aliasType = ChirResolvedTypeRef(
            ChirNamedType(
                name = "demo:Alias",
                typeArguments = listOf(intType),
            ),
        )
        val thisType = ChirResolvedTypeRef(ChirThisType("demo:Widget"))
        val classType = ChirResolvedTypeRef(
            ChirClassType(
                declarationId = ChirTypeDeclarationId("demo", "Widget"),
                fieldTypes = listOf(intType),
            ),
        )

        val function = DefaultChirFunctionDeclaration(
            semanticId = ChirSemanticId("fn:alias"),
            name = "alias",
            returnType = aliasType,
            parameters = listOf(
                DefaultChirVariableDeclaration(
                    semanticId = ChirSemanticId("param:this"),
                    name = "self",
                    type = thisType,
                    mutable = false,
                ),
                DefaultChirVariableDeclaration(
                    semanticId = ChirSemanticId("param:widget"),
                    name = "widget",
                    type = classType,
                    mutable = false,
                ),
            ),
            blocks = listOf(
                ChirBlock(
                    semanticId = ChirSemanticId("block:entry"),
                    name = "entry",
                    expressions = emptyList(),
                    terminator = ChirReturnTerminator(
                        semanticId = ChirSemanticId("term:return"),
                        returnValue = ChirConstantValue(
                            semanticId = ChirSemanticId("const:alias"),
                            type = aliasType,
                            constant = ChirConstant.Zero,
                        ),
                    ),
                ),
            ),
            entryBlockId = ChirSemanticId("block:entry"),
        )

        val pkg = ChirPackage(
            semanticId = ChirSemanticId("pkg:canonical"),
            name = "canonical",
            modules = listOf(
                ChirModule(
                    semanticId = ChirSemanticId("mod:canonical"),
                    name = "canonical",
                    declarations = listOf(function),
                ),
            ),
            typeDefinitions = listOf(
                DefaultChirClassDeclaration(
                    semanticId = ChirSemanticId("type:widget"),
                    name = "demo:Widget",
                    typeDeclarationId = ChirTypeDeclarationId("demo", "Widget"),
                    memberDeclarations = listOf(
                        DefaultChirVariableDeclaration(
                            semanticId = ChirSemanticId("field:value"),
                            name = "value",
                            type = intType,
                            mutable = true,
                        ),
                    ),
                ),
            ),
        )
        assertEquals("class.demo_Widget", llvmNominalTypeName(classType.type))
        assertEquals("type.demo_Alias_int32", llvmNominalTypeName(aliasType.type))
        assertEquals("this.demo_Widget", llvmNominalTypeName(thisType.type))
        // 未展开的别名没有可按值返回的布局。解析别名后，this 和声明类共享托管指针 ABI。
        val error = assertThrows<CodegenLoweringException> { generateIr(pkg) }
        assertTrue(error.message.orEmpty().contains("demo:Alias"), error.message)
        val resolved = function.copy(returnType = classType, blocks = listOf(function.blocks.single().copy(
            terminator = ChirReturnTerminator(ChirSemanticId("term:return"),
                ChirConstantValue(ChirSemanticId("const:alias"), classType, ChirConstant.Zero)),
        )))
        val ir = generateIr(pkg.copy(modules = listOf(pkg.modules.single().copy(declarations = listOf(resolved)))))
        assertTrue("define ptr addrspace(1) @alias(ptr addrspace(1) %self, ptr addrspace(1) %widget)" in ir, ir)
        val layout = StructuredChirLowering(CGContext(pkg, CodegenOptions(targetDataLayout = "e-p:64:64-p1:64:64")))
            .calculateClassPayloadLayouts().layouts.values.single()
        assertEquals(4L, layout.fields.single().size)
    }

    /**
     * 验证 memory lowering 的 alloca 结果不是 pointer/ref 契约时会失败。
     */
    @Test
    fun `rejects memory lowering without pointer result contract`() {
        val intType = ChirResolvedTypeRef(ChirPrimitiveType.INT32)
        val function = DefaultChirFunctionDeclaration(
            semanticId = ChirSemanticId("fn:broken_alloca"),
            name = "broken_alloca",
            returnType = intType,
            parameters = emptyList(),
            blocks = listOf(
                ChirBlock(
                    semanticId = ChirSemanticId("block:entry"),
                    name = "entry",
                    expressions = listOf(
                        ChirMemoryExpression(
                            semanticId = ChirSemanticId("expr:alloca"),
                            operation = "alloca",
                            address = ChirConstantValue(
                                semanticId = ChirSemanticId("const:count"),
                                type = intType,
                                constant = ChirConstant.Integer(java.math.BigInteger.valueOf(1L)),
                            ),
                            resultType = intType,
                        ),
                    ),
                    terminator = ChirReturnTerminator(
                        semanticId = ChirSemanticId("term:return"),
                        returnValue = ChirConstantValue(
                            semanticId = ChirSemanticId("const:zero"),
                            type = intType,
                            constant = ChirConstant.Integer(java.math.BigInteger.valueOf(0L)),
                        ),
                    ),
                ),
            ),
            entryBlockId = ChirSemanticId("block:entry"),
        )

        val error = assertThrows<CodegenLoweringException> {
            generateIr(
                ChirPackage(
                    semanticId = ChirSemanticId("pkg:broken_alloca"),
                    name = "broken_alloca",
                    modules = listOf(
                        ChirModule(
                            semanticId = ChirSemanticId("mod:broken_alloca"),
                            name = "broken_alloca",
                            declarations = listOf(function),
                        ),
                    ),
                ),
                validateBeforeLowering = false,
            )
        }

        assertTrue(error.message?.contains("memory operation requires pointer/ref type") == true, error.message)
    }

    /**
     * 验证聚合类型全局变量缺少显式 initializer 时会失败。
     */
    @Test
    fun `rejects aggregate global without explicit initializer`() {
        val intType = ChirResolvedTypeRef(ChirPrimitiveType.INT32)
        val recordType = ChirResolvedTypeRef(
            ChirStructType(
                declarationId = ChirTypeDeclarationId("demo", "GlobalRecord"),
                fieldTypes = listOf(intType),
            ),
        )

        val error = assertThrows<CodegenLoweringException> {
            generateIr(
                ChirPackage(
                    semanticId = ChirSemanticId("pkg:broken_global"),
                    name = "broken_global",
                    modules = listOf(
                        ChirModule(
                            semanticId = ChirSemanticId("mod:broken_global"),
                            name = "broken_global",
                            declarations = emptyList(),
                        ),
                    ),
                    members = ChirPackageMembers(
                        globalVariables = listOf(
                            DefaultChirVariableDeclaration(
                                semanticId = ChirSemanticId("global:record"),
                                name = "record",
                                type = recordType,
                                mutable = true,
                            ),
                        ),
                    ),
                ),
            )
        }

        assertTrue(error.message?.contains("requires an explicit initializer") == true, error.message)
    }

    /**
     * 生成单 module package 的 LLVM IR 文本。
     */
    private fun generateIr(
        chirPackage: ChirPackage,
        validateBeforeLowering: Boolean = true,
    ): String {
        val output = DefaultChirToLlvmCodeGenerator().generate(
            ChirCodegenInput(
                chirPackage = chirPackage,
                options = CodegenOptions(
                    enabled = true,
                    validateChirBeforeLowering = validateBeforeLowering,
                    emitBitcode = false,
                ),
            ),
        )
        return output.modules.single().ir
    }
}
