package org.cangnova.cangjie.parsing

import org.cangnova.cangjie.parsing.CjModifierKind.*

/** 官方 ParserModifierRules.cpp 的完整声明／作用域表；冲突列表保留原生方向和优先序。 */
internal object CjModifierSyntaxRuleTables {
    /** 原生 AGGREGATE_BODY_INSTANCE_INIT_MODIFIERS：primary 与成员参数共享同一有序规则。 */
    private val instanceInitializerModifiers: Map<CjModifierKind, List<CjModifierKind>> =
        mapOf(
            PUBLIC to listOf(PROTECTED, INTERNAL, PRIVATE, STATIC),
            PROTECTED to listOf(PUBLIC, INTERNAL, PRIVATE, STATIC),
            INTERNAL to listOf(PUBLIC, PROTECTED, PRIVATE, STATIC),
            PRIVATE to listOf(PUBLIC, PROTECTED, INTERNAL, STATIC),
            CONST to emptyList(),
        )

    private val current: Map<CjmpModifierDeclarationKind, Map<CjScopeKind, Map<CjModifierKind, List<CjModifierKind>>>> =
        mapOf(
            CjmpModifierDeclarationKind.FUNCTION to
                mapOf(
                    CjScopeKind.TOPLEVEL to
                        mapOf(
                            CONST to listOf(FOREIGN, COMMON, SPECIFIC),
                            PUBLIC to listOf(PRIVATE, INTERNAL, PROTECTED, FOREIGN),
                            PRIVATE to listOf(PUBLIC, INTERNAL, PROTECTED, FOREIGN, COMMON),
                            INTERNAL to listOf(PUBLIC, PRIVATE, PROTECTED, FOREIGN),
                            PROTECTED to listOf(PUBLIC, PRIVATE, INTERNAL, FOREIGN),
                            FOREIGN to listOf(CONST, PUBLIC, PRIVATE, INTERNAL, PROTECTED, UNSAFE, COMMON),
                            UNSAFE to listOf(FOREIGN),
                            COMMON to listOf(CONST, PRIVATE, FOREIGN, SPECIFIC),
                            SPECIFIC to listOf(CONST, PRIVATE, COMMON),
                        ),
                    CjScopeKind.CLASS_BODY to
                        mapOf(
                            CONST to listOf(OPEN, COMMON, SPECIFIC),
                            STATIC to listOf(OVERRIDE, OPEN, OPERATOR),
                            PUBLIC to listOf(PRIVATE, INTERNAL, PROTECTED),
                            PRIVATE to listOf(PUBLIC, INTERNAL, PROTECTED, OPEN),
                            INTERNAL to listOf(PUBLIC, PRIVATE, PROTECTED, OPEN),
                            PROTECTED to listOf(PUBLIC, PRIVATE, INTERNAL),
                            OVERRIDE to listOf(STATIC, REDEF),
                            REDEF to listOf(OVERRIDE, OPEN, OPERATOR),
                            ABSTRACT to emptyList(),
                            OPEN to listOf(CONST, STATIC, PRIVATE, INTERNAL, REDEF),
                            UNSAFE to emptyList(),
                            OPERATOR to listOf(STATIC, REDEF),
                            COMMON to listOf(CONST, SPECIFIC),
                            SPECIFIC to listOf(CONST, COMMON),
                        ),
                    CjScopeKind.INTERFACE_BODY to
                        mapOf(
                            CONST to listOf(COMMON, SPECIFIC),
                            STATIC to listOf(OVERRIDE, OPEN, MUT, OPERATOR),
                            PUBLIC to emptyList(),
                            OVERRIDE to listOf(STATIC, REDEF),
                            REDEF to listOf(OVERRIDE, OPEN, OPERATOR),
                            OPEN to listOf(STATIC, REDEF),
                            MUT to listOf(STATIC),
                            UNSAFE to emptyList(),
                            OPERATOR to listOf(STATIC),
                            COMMON to listOf(CONST, SPECIFIC),
                            SPECIFIC to listOf(CONST, COMMON),
                        ),
                    CjScopeKind.STRUCT_BODY to
                        mapOf(
                            CONST to listOf(MUT, COMMON, SPECIFIC),
                            STATIC to listOf(MUT, OPERATOR),
                            PUBLIC to listOf(PRIVATE, INTERNAL, PROTECTED),
                            PRIVATE to listOf(PUBLIC, INTERNAL, PROTECTED),
                            INTERNAL to listOf(PUBLIC, PRIVATE, PROTECTED),
                            PROTECTED to listOf(PUBLIC, PRIVATE, INTERNAL),
                            OVERRIDE to listOf(STATIC, REDEF),
                            REDEF to listOf(OVERRIDE, OPEN, OPERATOR),
                            MUT to listOf(CONST, STATIC),
                            UNSAFE to emptyList(),
                            OPERATOR to listOf(STATIC),
                            COMMON to listOf(CONST, SPECIFIC),
                            SPECIFIC to listOf(CONST, COMMON),
                        ),
                    CjScopeKind.EXTEND_BODY to
                        mapOf(
                            CONST to emptyList(),
                            STATIC to listOf(MUT, OPERATOR),
                            PUBLIC to listOf(PRIVATE, INTERNAL, PROTECTED),
                            PRIVATE to listOf(PUBLIC, INTERNAL, PROTECTED),
                            INTERNAL to listOf(PUBLIC, PRIVATE, PROTECTED),
                            PROTECTED to listOf(PUBLIC, PRIVATE, INTERNAL),
                            MUT to listOf(STATIC),
                            UNSAFE to emptyList(),
                            OPERATOR to listOf(STATIC),
                            COMMON to listOf(SPECIFIC),
                            SPECIFIC to listOf(COMMON),
                        ),
                    CjScopeKind.FUNC_BODY to
                        mapOf(
                            CONST to emptyList(),
                            UNSAFE to emptyList(),
                        ),
                    CjScopeKind.ENUM_BODY to
                        mapOf(
                            CONST to listOf(COMMON, SPECIFIC),
                            STATIC to listOf(OPERATOR),
                            PUBLIC to listOf(PRIVATE, INTERNAL, PROTECTED),
                            PRIVATE to listOf(PUBLIC, INTERNAL, PROTECTED),
                            INTERNAL to listOf(PUBLIC, PRIVATE, PROTECTED),
                            PROTECTED to listOf(PUBLIC, PRIVATE, INTERNAL),
                            OVERRIDE to listOf(STATIC, REDEF),
                            REDEF to listOf(OVERRIDE, OPERATOR),
                            UNSAFE to emptyList(),
                            OPERATOR to listOf(STATIC),
                            COMMON to listOf(CONST, SPECIFIC),
                            SPECIFIC to listOf(CONST, COMMON),
                        ),
                ),
            CjmpModifierDeclarationKind.MAIN to
                mapOf(
                    CjScopeKind.TOPLEVEL to
                        mapOf(
                            UNSAFE to emptyList(),
                        ),
                ),
            CjmpModifierDeclarationKind.MACRO to
                mapOf(
                    CjScopeKind.TOPLEVEL to
                        mapOf(
                            PUBLIC to listOf(PRIVATE, INTERNAL, PROTECTED),
                            PRIVATE to listOf(PUBLIC, INTERNAL, PROTECTED),
                            INTERNAL to listOf(PUBLIC, PRIVATE, PROTECTED),
                            PROTECTED to listOf(PUBLIC, PRIVATE, INTERNAL),
                        ),
                ),
            CjmpModifierDeclarationKind.CLASS to
                mapOf(
                    CjScopeKind.TOPLEVEL to
                        mapOf(
                            PUBLIC to listOf(PRIVATE, INTERNAL, PROTECTED, FOREIGN),
                            PRIVATE to listOf(PUBLIC, INTERNAL, PROTECTED, SEALED, COMMON, SPECIFIC),
                            INTERNAL to listOf(PUBLIC, PRIVATE, PROTECTED, SEALED),
                            PROTECTED to listOf(PUBLIC, PRIVATE, INTERNAL, SEALED),
                            ABSTRACT to emptyList(),
                            SEALED to listOf(PRIVATE, INTERNAL, PROTECTED),
                            OPEN to emptyList(),
                            FOREIGN to listOf(PUBLIC),
                            COMMON to listOf(PRIVATE, SPECIFIC),
                            SPECIFIC to listOf(PRIVATE, COMMON),
                        ),
                ),
            CjmpModifierDeclarationKind.INTERFACE to
                mapOf(
                    CjScopeKind.TOPLEVEL to
                        mapOf(
                            PUBLIC to listOf(PRIVATE, INTERNAL, PROTECTED, FOREIGN),
                            PRIVATE to listOf(PUBLIC, INTERNAL, PROTECTED, SEALED, COMMON, SPECIFIC),
                            INTERNAL to listOf(PUBLIC, PRIVATE, PROTECTED, SEALED),
                            PROTECTED to listOf(PUBLIC, PRIVATE, INTERNAL, SEALED),
                            SEALED to listOf(PRIVATE, INTERNAL, PROTECTED),
                            OPEN to emptyList(),
                            FOREIGN to listOf(PUBLIC),
                            COMMON to listOf(PRIVATE, SPECIFIC),
                            SPECIFIC to listOf(PRIVATE, COMMON),
                        ),
                ),
            CjmpModifierDeclarationKind.VARIABLE to
                mapOf(
                    CjScopeKind.TOPLEVEL to
                        mapOf(
                            CONST to listOf(FOREIGN, COMMON, SPECIFIC),
                            PUBLIC to listOf(PRIVATE, INTERNAL, PROTECTED, FOREIGN),
                            PRIVATE to listOf(PUBLIC, INTERNAL, PROTECTED, COMMON, SPECIFIC),
                            INTERNAL to listOf(PUBLIC, PRIVATE, PROTECTED),
                            PROTECTED to listOf(PUBLIC, PRIVATE, INTERNAL),
                            FOREIGN to listOf(CONST, PUBLIC, UNSAFE, COMMON, SPECIFIC),
                            COMMON to listOf(CONST, PRIVATE, FOREIGN, SPECIFIC),
                            SPECIFIC to listOf(CONST, PRIVATE, FOREIGN, COMMON),
                        ),
                    CjScopeKind.CLASS_BODY to
                        mapOf(
                            CONST to listOf(COMMON, SPECIFIC),
                            STATIC to emptyList(),
                            PUBLIC to listOf(PRIVATE, INTERNAL, PROTECTED),
                            PRIVATE to listOf(PUBLIC, INTERNAL, PROTECTED),
                            INTERNAL to listOf(PUBLIC, PRIVATE, PROTECTED),
                            PROTECTED to listOf(PUBLIC, PRIVATE, INTERNAL),
                            COMMON to listOf(CONST, SPECIFIC),
                            SPECIFIC to listOf(CONST, COMMON),
                        ),
                    CjScopeKind.STRUCT_BODY to
                        mapOf(
                            CONST to listOf(COMMON, SPECIFIC),
                            STATIC to emptyList(),
                            PUBLIC to listOf(PRIVATE, INTERNAL, PROTECTED),
                            PRIVATE to listOf(PUBLIC, INTERNAL, PROTECTED),
                            INTERNAL to listOf(PUBLIC, PRIVATE, PROTECTED),
                            PROTECTED to listOf(PUBLIC, PRIVATE, INTERNAL),
                            COMMON to listOf(CONST, SPECIFIC),
                            SPECIFIC to listOf(CONST, COMMON),
                        ),
                    CjScopeKind.FUNC_BODY to
                        mapOf(
                            CONST to emptyList(),
                        ),
                    CjScopeKind.MACRO_BODY to
                        mapOf(
                            CONST to emptyList(),
                        ),
                    CjScopeKind.PRIMARY_CONSTRUCTOR_BODY_FOR_CLASS to instanceInitializerModifiers,
                    CjScopeKind.PRIMARY_CONSTRUCTOR_BODY_FOR_STRUCT to instanceInitializerModifiers,
                ),
            CjmpModifierDeclarationKind.ENUM to
                mapOf(
                    CjScopeKind.TOPLEVEL to
                        mapOf(
                            PUBLIC to listOf(PRIVATE, INTERNAL, PROTECTED),
                            PRIVATE to listOf(PUBLIC, INTERNAL, PROTECTED, COMMON, SPECIFIC),
                            INTERNAL to listOf(PUBLIC, PRIVATE, PROTECTED),
                            PROTECTED to listOf(PUBLIC, PRIVATE, INTERNAL),
                            COMMON to listOf(PRIVATE, SPECIFIC),
                            SPECIFIC to listOf(PRIVATE, COMMON),
                        ),
                ),
            CjmpModifierDeclarationKind.STRUCT to
                mapOf(
                    CjScopeKind.TOPLEVEL to
                        mapOf(
                            PUBLIC to listOf(PRIVATE, INTERNAL, PROTECTED),
                            PRIVATE to listOf(PUBLIC, INTERNAL, PROTECTED, COMMON, SPECIFIC),
                            INTERNAL to listOf(PUBLIC, PRIVATE, PROTECTED),
                            PROTECTED to listOf(PUBLIC, PRIVATE, INTERNAL),
                            COMMON to listOf(PRIVATE, SPECIFIC),
                            SPECIFIC to listOf(PRIVATE, COMMON),
                        ),
                ),
            CjmpModifierDeclarationKind.EXTEND to
                mapOf(
                    CjScopeKind.TOPLEVEL to emptyMap(),
                ),
            CjmpModifierDeclarationKind.TYPE_ALIAS to
                mapOf(
                    CjScopeKind.TOPLEVEL to
                        mapOf(
                            PUBLIC to listOf(PRIVATE, INTERNAL, PROTECTED),
                            PRIVATE to listOf(PUBLIC, INTERNAL, PROTECTED),
                            INTERNAL to listOf(PUBLIC, PRIVATE, PROTECTED),
                            PROTECTED to listOf(PUBLIC, PRIVATE, INTERNAL),
                        ),
                ),
            CjmpModifierDeclarationKind.SECONDARY_CONSTRUCTOR to
                mapOf(
                    CjScopeKind.CLASS_BODY to
                        mapOf(
                            CONST to emptyList(),
                            STATIC to listOf(PUBLIC, PRIVATE, INTERNAL, PROTECTED),
                            PUBLIC to listOf(STATIC, PRIVATE, INTERNAL, PROTECTED),
                            PRIVATE to listOf(STATIC, PUBLIC, INTERNAL, PROTECTED),
                            INTERNAL to listOf(STATIC, PUBLIC, PRIVATE, PROTECTED),
                            PROTECTED to listOf(STATIC, PUBLIC, PRIVATE, INTERNAL),
                            COMMON to listOf(SPECIFIC),
                            SPECIFIC to listOf(COMMON),
                        ),
                    CjScopeKind.STRUCT_BODY to
                        mapOf(
                            CONST to emptyList(),
                            STATIC to listOf(PUBLIC, PRIVATE, INTERNAL, PROTECTED),
                            PUBLIC to listOf(STATIC, PRIVATE, INTERNAL, PROTECTED),
                            PRIVATE to listOf(STATIC, PUBLIC, INTERNAL, PROTECTED),
                            INTERNAL to listOf(STATIC, PUBLIC, PRIVATE, PROTECTED),
                            PROTECTED to listOf(STATIC, PUBLIC, PRIVATE, INTERNAL),
                            COMMON to listOf(SPECIFIC),
                            SPECIFIC to listOf(COMMON),
                        ),
                ),
            CjmpModifierDeclarationKind.PRIMARY_CONSTRUCTOR to
                mapOf(
                    CjScopeKind.CLASS_BODY to instanceInitializerModifiers,
                    CjScopeKind.STRUCT_BODY to instanceInitializerModifiers,
                ),
            CjmpModifierDeclarationKind.PROPERTY to
                mapOf(
                    CjScopeKind.CLASS_BODY to
                        mapOf(
                            STATIC to listOf(OVERRIDE, OPEN),
                            PUBLIC to listOf(PRIVATE, INTERNAL, PROTECTED),
                            PRIVATE to listOf(PUBLIC, INTERNAL, PROTECTED, OPEN),
                            INTERNAL to listOf(PUBLIC, PRIVATE, PROTECTED, OPEN),
                            PROTECTED to listOf(PUBLIC, PRIVATE, INTERNAL),
                            OVERRIDE to listOf(STATIC, REDEF),
                            REDEF to listOf(OVERRIDE, OPEN),
                            ABSTRACT to emptyList(),
                            OPEN to listOf(STATIC, PRIVATE, INTERNAL, REDEF),
                            MUT to emptyList(),
                            COMMON to listOf(SPECIFIC),
                            SPECIFIC to listOf(COMMON),
                        ),
                    CjScopeKind.INTERFACE_BODY to
                        mapOf(
                            STATIC to listOf(OVERRIDE, OPEN),
                            PUBLIC to emptyList(),
                            OVERRIDE to listOf(STATIC, REDEF),
                            REDEF to listOf(OVERRIDE, OPEN),
                            OPEN to listOf(STATIC, REDEF),
                            MUT to emptyList(),
                            COMMON to listOf(SPECIFIC),
                            SPECIFIC to listOf(COMMON),
                        ),
                    CjScopeKind.STRUCT_BODY to
                        mapOf(
                            STATIC to listOf(OVERRIDE),
                            PUBLIC to listOf(PRIVATE, INTERNAL, PROTECTED),
                            PRIVATE to listOf(PUBLIC, INTERNAL, PROTECTED),
                            INTERNAL to listOf(PUBLIC, PRIVATE, PROTECTED),
                            PROTECTED to listOf(PUBLIC, PRIVATE, INTERNAL),
                            OVERRIDE to listOf(STATIC, REDEF),
                            REDEF to listOf(OVERRIDE),
                            MUT to emptyList(),
                            COMMON to listOf(SPECIFIC),
                            SPECIFIC to listOf(COMMON),
                        ),
                    CjScopeKind.EXTEND_BODY to
                        mapOf(
                            STATIC to emptyList(),
                            PUBLIC to listOf(PRIVATE, INTERNAL, PROTECTED),
                            PRIVATE to listOf(PUBLIC, INTERNAL, PROTECTED),
                            INTERNAL to listOf(PUBLIC, PRIVATE, PROTECTED),
                            PROTECTED to listOf(PUBLIC, PRIVATE, INTERNAL),
                            MUT to emptyList(),
                            COMMON to listOf(SPECIFIC),
                            SPECIFIC to listOf(COMMON),
                        ),
                    CjScopeKind.ENUM_BODY to
                        mapOf(
                            STATIC to listOf(OVERRIDE),
                            PUBLIC to listOf(PRIVATE, INTERNAL, PROTECTED),
                            PRIVATE to listOf(PUBLIC, INTERNAL, PROTECTED),
                            INTERNAL to listOf(PUBLIC, PRIVATE, PROTECTED),
                            PROTECTED to listOf(PUBLIC, PRIVATE, INTERNAL),
                            OVERRIDE to listOf(STATIC, REDEF),
                            REDEF to listOf(OVERRIDE),
                            COMMON to listOf(SPECIFIC),
                            SPECIFIC to listOf(COMMON),
                        ),
                ),
            CjmpModifierDeclarationKind.FINALIZER to
                mapOf(
                    CjScopeKind.CLASS_BODY to emptyMap(),
                ),
            CjmpModifierDeclarationKind.PACKAGE to
                mapOf(
                    CjScopeKind.TOPLEVEL to
                        mapOf(
                            PUBLIC to listOf(INTERNAL, PROTECTED),
                            INTERNAL to listOf(PUBLIC, PROTECTED),
                            PROTECTED to listOf(PUBLIC, INTERNAL),
                        ),
                ),
        )

    /** alpha.65 的同一个 native macro 同时允许 COMMON/PLATFORM；alpha.66 将它们移到 secondary。 */
    private val beforeAlpha66InitializerModifiers =
        instanceInitializerModifiers +
            mapOf(
                COMMON to listOf(SPECIFIC),
                SPECIFIC to listOf(COMMON),
            )

    private val beforeAlpha66 =
        current +
            mapOf(
                CjmpModifierDeclarationKind.PRIMARY_CONSTRUCTOR to
                    mapOf(
                        CjScopeKind.CLASS_BODY to beforeAlpha66InitializerModifiers,
                        CjScopeKind.STRUCT_BODY to beforeAlpha66InitializerModifiers,
                    ),
                CjmpModifierDeclarationKind.VARIABLE to (
                    current.getValue(CjmpModifierDeclarationKind.VARIABLE) +
                        mapOf(
                            CjScopeKind.PRIMARY_CONSTRUCTOR_BODY_FOR_CLASS to beforeAlpha66InitializerModifiers,
                            CjScopeKind.PRIMARY_CONSTRUCTOR_BODY_FOR_STRUCT to beforeAlpha66InitializerModifiers,
                        )
                ),
            )

    /** 单次编译的不可变版本上下文同时决定 allowed、conflicts 和属性返回规则。 */
    fun forContext(
        context: CjmpParsingContext,
    ): Map<CjmpModifierDeclarationKind, Map<CjScopeKind, Map<CjModifierKind, List<CjModifierKind>>>> =
        if ((context as? CjmpParsingContext.Compilation)?.primaryConstructorRoleModifiersAvailable == true) {
            beforeAlpha66
        } else {
            current
        }
}
