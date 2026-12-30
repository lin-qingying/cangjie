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

package org.cangnova.cangjie.cfir.analysis.diagnostics

import org.cangnova.cangjie.cfir.analysis.diagnostics.CfirErrors.ARGUMENT_TYPE_MISMATCH
import org.cangnova.cangjie.cfir.analysis.diagnostics.CfirErrors.ARRAY_LITERAL_TYPE_CANNOT_BE_INFERRED
import org.cangnova.cangjie.cfir.analysis.diagnostics.CfirErrors.BUILDER_INFERENCE_MULTI_LAMBDA_RESTRICTION
import org.cangnova.cangjie.cfir.analysis.diagnostics.CfirErrors.CANNOT_INFER_PARAMETER_TYPE
import org.cangnova.cangjie.cfir.analysis.diagnostics.CfirErrors.CLASSIFIER_REDECLARATION
import org.cangnova.cangjie.cfir.analysis.diagnostics.CfirErrors.CONFLICTING_OVERLOADS
import org.cangnova.cangjie.cfir.analysis.diagnostics.CfirErrors.CONST_EVAL_ARITHMETIC_OVERFLOW
import org.cangnova.cangjie.cfir.analysis.diagnostics.CfirErrors.CONST_EVAL_DIVIDE_BY_ZERO
import org.cangnova.cangjie.cfir.analysis.diagnostics.CfirErrors.CONST_EVAL_NEGATIVE_SHIFT_COUNT
import org.cangnova.cangjie.cfir.analysis.diagnostics.CfirErrors.CONST_EVAL_SHIFT_COUNT_OVERFLOW
import org.cangnova.cangjie.cfir.analysis.diagnostics.CfirErrors.INCONSISTENT_ARRAY_LITERAL_ELEMENT_TYPE
import org.cangnova.cangjie.cfir.analysis.diagnostics.CfirErrors.INFERRED_TYPE_VARIABLE_INTO_EMPTY_INTERSECTION
import org.cangnova.cangjie.cfir.analysis.diagnostics.CfirErrors.INFERRED_TYPE_VARIABLE_INTO_POSSIBLE_EMPTY_INTERSECTION
import org.cangnova.cangjie.cfir.analysis.diagnostics.CfirErrors.INVALID_OPERATOR_PARAMETER_COUNT
import org.cangnova.cangjie.cfir.analysis.diagnostics.CfirErrors.LITERAL_NUMERIC_OVERFLOW
import org.cangnova.cangjie.cfir.analysis.diagnostics.CfirErrors.TYPECAST_OVERFLOW
import org.cangnova.cangjie.cfir.analysis.diagnostics.CfirErrors.NEW_INFERENCE_ERROR
import org.cangnova.cangjie.cfir.analysis.diagnostics.CfirErrors.NO_CONSTRUCTOR
import org.cangnova.cangjie.cfir.analysis.diagnostics.CfirErrors.PATTERN_INITIALIZER_TYPE_MISMATCH
import org.cangnova.cangjie.cfir.analysis.diagnostics.CfirErrors.REDECLARATION
import org.cangnova.cangjie.cfir.analysis.diagnostics.CfirErrors.REF_NOT_BE_TYPE
import org.cangnova.cangjie.cfir.analysis.diagnostics.CfirErrors.RETURN_TYPE_MISMATCH
import org.cangnova.cangjie.cfir.analysis.diagnostics.CfirErrors.TYPE_INCOMPATIBLE
import org.cangnova.cangjie.cfir.analysis.diagnostics.CfirErrors.TYPE_INFERENCE_ONLY_INPUT_TYPES_ERROR
import org.cangnova.cangjie.cfir.analysis.diagnostics.CfirErrors.TYPE_MISMATCH
import org.cangnova.cangjie.cfir.analysis.diagnostics.CfirDiagnosticRenderers.CJMP_DIAGNOSTIC_ARGUMENT
import org.cangnova.cangjie.cfir.analysis.diagnostics.CfirDiagnosticRenderers.DECLARATION_NAME
import org.cangnova.cangjie.cfir.analysis.diagnostics.CfirDiagnosticRenderers.LANGUAGE_FEATURE_SUPPORT
import org.cangnova.cangjie.cfir.analysis.diagnostics.CfirDiagnosticRenderers.RENDER_TYPE
import org.cangnova.cangjie.cfir.analysis.diagnostics.CfirDiagnosticRenderers.RENDER_TYPE_LIST
import org.cangnova.cangjie.cfir.diagnostics.CjDiagnosticFactoryToRendererMap
import org.cangnova.cangjie.cfir.diagnostics.CjDiagnosticRenderers.NOT_RENDERED
import org.cangnova.cangjie.cfir.diagnostics.CjDiagnosticRenderers.TO_STRING
import org.cangnova.cangjie.cfir.diagnostics.CjDiagnosticRenderers.VISIBILITY
import org.cangnova.cangjie.cfir.diagnostics.CjDiagnosticRenderers.COLLECTION
import org.cangnova.cangjie.cfir.diagnostics.rendering.BaseDiagnosticRendererFactory
import org.cangnova.cangjie.cfir.diagnostics.rendering.CjDiagnosticRenderers.RENDER_NAME
import org.cangnova.cangjie.cfir.diagnostics.rendering.CjDiagnosticRenderers.RENDER_NAME_LIST
import org.cangnova.cangjie.cfir.diagnostics.rendering.CjDiagnosticRenderers.RENDER_NULLABLE_FQNAME
import org.cangnova.cangjie.cfir.diagnostics.rendering.CjDiagnosticRenderers.RENDER_NULLABLE_NAME
import org.cangnova.cangjie.cfir.diagnostics.rendering.CjDiagnosticRenderers.RENDER_STRING
import org.cangnova.cangjie.cfir.diagnostics.rendering.CjDiagnosticRenderers.RENDER_STRING_LIST

/** CFIR 诊断工厂到默认英文诊断消息和 renderer 的映射表。 */
object CfirErrorsDefaultMessages : BaseDiagnosticRendererFactory() {

    /** 供诊断渲染层查找的 CFIR 默认消息表。 */
    override val MAP: CjDiagnosticFactoryToRendererMap by CjDiagnosticFactoryToRendererMap("FIR") { map ->
        map.put(
            CfirErrors.UNSUPPORTED_FEATURE,
            "{0}",
            LANGUAGE_FEATURE_SUPPORT,
        )
        map.put(NO_CONSTRUCTOR, "No constructor available for this type.")
        map.put(REF_NOT_BE_TYPE, "type name cannot be used as an expression")
        map.put(CfirErrors.NOT_A_TYPE, "''{0}'' is not a type", RENDER_STRING)
        map.put(CfirErrors.INVALID_ACCESS_CONTROL, "Invalid access control.")
        map.put(
            CfirErrors.ENUM_TYPE_CANNOT_BE_USED_AS_CONSTRUCTOR,
            "Enum type ''{0}'' cannot be used as a type constructor; use an enum constructor instead.",
            RENDER_NAME,
        )
        map.put(CONFLICTING_OVERLOADS, "Conflicting overloads: {0}", RENDER_STRING_LIST)
        map.put(REDECLARATION, "Conflicting declarations: {0}", RENDER_STRING_LIST)
        map.put(CLASSIFIER_REDECLARATION, "Redeclaration: {0}", RENDER_STRING_LIST)
        map.put(CfirErrors.IMPORT_CONFLICT, "conflicting imports for name ''{0}''", RENDER_NAME)
        map.put(CfirErrors.IMPORT_ALIAS_CONFLICT, "alias conflict for ''{0}''", RENDER_NAME)
        map.put(CfirErrors.UNRESOLVED_IMPORT, "unresolved import ''{0}''", RENDER_STRING)
        map.put(CfirErrors.SUPER_TYPES_SELF_REFERENCE, "type ''{0}'' cannot inherit from itself", RENDER_NAME)
        map.put(CfirErrors.INHERITANCE_CYCLE, "inheritance cycle detected")
        map.put(CfirErrors.SUPER_TYPES_DUPLICATE, "duplicate super type ''{0}''", RENDER_NAME)
        map.put(CfirErrors.ILLEGAL_EXTENDED_TYPE, "illegal extended type ''{0}''", RENDER_NAME)
        map.put(CfirErrors.EXTEND_DUPLICATE_INTERFACE, "duplicate extend interface ''{0}''", RENDER_NAME)
        map.put(CfirErrors.EXTEND_NOT_INTERFACE, "inherited type ''{0}'' in extend declaration is not an interface", RENDER_NAME)
        map.put(
            CfirErrors.EXTEND_INTERFACE_NOT_EXTENDABLE,
            "interface ''{0}'' cannot be used in an extend declaration",
            RENDER_NAME,
        )
        map.put(CfirErrors.EXTEND_ORPHAN_RULE, "extend declaration violates orphan rule for target ''{0}''", RENDER_NAME)
        map.put(
            CfirErrors.EXTEND_GENERIC_USAGE,
            "extend type parameter(s) ''{0}'' must be used in the extended type",
            RENDER_STRING,
        )
        map.put(
            CfirErrors.EXTEND_IMMUTABLE_MUT_INTERFACE,
            "immutable extend cannot implement interface ''{0}'' because it contains mut property ''{1}''",
            RENDER_NAME,
            RENDER_NAME,
        )
        map.put(
            CfirErrors.EXTEND_IMMUTABLE_MUT_PROPERTY,
            "immutable extend cannot declare mut property ''{0}''",
            RENDER_NAME,
        )
        map.put(
            CfirErrors.EXTEND_IMMUTABLE_INDEX_ASSIGNMENT,
            "immutable extend cannot declare index assignment operator ''{0}''",
            RENDER_NAME,
        )
        map.put(
            CfirErrors.EXTEND_C_TYPE_NOT_ALLOWED,
            "foreign interop type ''{0}'' cannot be the target of an extend declaration",
            RENDER_NAME,
        )
        map.put(
            CfirErrors.EXTEND_SUPER_NOT_ALLOWED,
            "'super' is not allowed inside extend declarations",
        )
        map.put(
            CfirErrors.STRUCT_SUPER_NOT_ALLOWED,
            "'super' is not allowed inside struct declarations",
        )
        map.put(
            CfirErrors.ENUM_SUPER_NOT_ALLOWED,
            "'super' is not allowed inside enum declarations",
        )
        map.put(
            CfirErrors.INTERFACE_SUPER_NOT_ALLOWED,
            "'super' is not allowed inside interface declarations",
        )
        map.put(CfirErrors.EXTEND_SPECIALIZATION_CONFLICT, "specialization conflict detected for interface ''{0}''", RENDER_NAME)
        map.put(
            CfirErrors.EXTEND_DEFAULT_IMPLEMENTATION_CONFLICT,
            "default member ''{0}'' from interface ''{1}'' conflicts across extend declarations",
            RENDER_NAME,
            RENDER_NAME,
        )
        map.put(CfirErrors.INTERFACE_CANNOT_INHERIT_CLASS, "interface ''{0}'' cannot inherit non-interface type ''{1}''", RENDER_NAME, RENDER_NAME)
        map.put(CfirErrors.CLASS_INHERIT_NON_CLASS_NOR_INTERFACE, "class ''{0}'' can only inherit a class or implement interfaces", RENDER_NAME)
        map.put(CfirErrors.TYPE_IMPLEMENT_NON_INTERFACE, "''{0}'' ''{1}'' can only implement interface", RENDER_STRING, RENDER_NAME)
        map.put(CfirErrors.MULTIPLE_CLASS_SUPER_TYPES, "type ''{0}'' has multiple class supertypes: {1}", RENDER_NAME, RENDER_NAME_LIST)
        map.put(CfirErrors.ILLEGAL_MULTI_INHERITANCE, "only one super class may appear in supertype list of class ''{0}''", RENDER_NAME)
        map.put(CfirErrors.SUPERCLASS_MUST_BE_PLACED_AT_FIRST, "super class ''{0}'' must be placed at the beginning of supertype list", RENDER_NAME)
        map.put(CfirErrors.NON_INHERITABLE_SUPER_CLASS, "super class ''{0}'' is not inheritable", RENDER_NAME)
        map.put(CfirErrors.STATIC_CANNOT_BE_OPEN_ABSTRACT_OVERRIDE, "declaration ''{0}'': static declaration cannot be open/abstract/override", RENDER_NULLABLE_NAME)
        map.put(CfirErrors.MISSING_FUNC_BODY, "{0} ''{1}'' can not be abstract", RENDER_STRING, RENDER_NAME)
        map.put(
            CfirErrors.MUT_ONLY_ON_FUNCTION,
            "declaration ''{0}'': mut modifier is only valid on property declarations and function declarations inside struct bodies",
            RENDER_NULLABLE_NAME,
        )
        map.put(CfirErrors.NOTHING_TO_OVERRIDE, "Nothing to override.")
        map.put(CfirErrors.OVERRIDE_STATIC_ERROR, "'override' cannot be used to modify a static ''{0}''.", RENDER_STRING)
        map.put(CfirErrors.REDEF_INSTANCE_ERROR, "'redef' cannot be used to modify an instance ''{0}''.", RENDER_STRING)
        map.put(
            CfirErrors.INVISIBLE_MEMBER,
            "Cannot access member ''{0}'': it is ''{1}'' in this context.",
            RENDER_STRING,
            RENDER_STRING,
        )
        map.put(
            CfirErrors.INVISIBLE_REFERENCE,
            "Cannot access reference ''{0}'': it is ''{1}'' in this context.",
            RENDER_STRING,
            RENDER_STRING,
        )
        map.put(
            CfirErrors.OVERRIDING_RETURN_TYPE_MISMATCH,
            "Return type of overriding declaration for ''{2}'' is ''{0}'', but ''{1}'' was expected.",
            RENDER_TYPE,
            RENDER_TYPE,
            RENDER_NAME,
        )
        map.put(
            CfirErrors.RETURN_TYPE_INCOMPATIBLE,
            "return type of ''{0}'' is not identical or not a subtype of the overridden/redefined/implement function",
            RENDER_NAME,
        )
        map.put(
            CfirErrors.RETURN_TYPE_INVARIANCE,
            "return type of ''{0}'' can only be class/interface type which implements or inherits the interface type ''{1}''",
            RENDER_NAME,
            RENDER_TYPE,
        )
        map.put(
            CfirErrors.PROPERTY_OVERRIDE_IMPLEMENT_TYPE_DIFF,
            "The type of the override/implement property must be the same.",
            RENDER_TYPE,
            RENDER_TYPE,
            RENDER_NAME,
        )
        map.put(CfirErrors.MISSING_ENTRY, "''main'' is missing")
        map.put(CfirErrors.UNEXPECTED_PARAM_FOR_ENTRY, "''main'' cannot be defined with parameter whose type is not ''Array<String>''")
        map.put(CfirErrors.UNEXPECTED_RETURN_TYPE_FOR_ENTRY, "return type of ''main'' is not ''Integer'' or ''Unit''")
        map.put(
            CfirErrors.CANNOT_OVERRIDE_INVISIBLE_MEMBER,
            "Cannot override invisible member ''{0}''.",
            RENDER_NAME,
        )
        map.put(
            CfirErrors.PARAM_NAMED_MISMATCHED,
            "Parameter naming of this declaration does not match overridden member ''{0}''.",
            RENDER_NAME,
        )
        map.put(
            CfirErrors.NO_VALUE_FOR_PARAMETER,
            "No value passed for parameter ''{0}''.",
            RENDER_NAME,
        )
        map.put(
            CfirErrors.TOO_MANY_ARGUMENTS,
            "Too many arguments for ''{0}''.",
            RENDER_NAME,
        )
        map.put(
            CfirErrors.WRONG_NUMBER_OF_ARGUMENTS,
            "Wrong number of arguments for function value call.",
        )
        map.put(
            CfirErrors.PARAMETERS_AND_ARGUMENTS_MISMATCH,
            "parameters and arguments mismatch",
        )
        map.put(
            CfirErrors.NAMED_PARAMETER_NOT_FOUND,
            "No parameter named ''{0}''.",
            RENDER_NAME,
        )
        map.put(
            CfirErrors.UNKNOWN_NAMED_ARGUMENT,
            "Unknown named argument prefix ''{0}:''.",
            RENDER_NAME,
        )
        map.put(
            CfirErrors.ARGUMENT_PASSED_TWICE,
            "Argument already passed for this parameter.",
        )
        map.put(
            CfirErrors.NAMED_ARGUMENTS_NOT_ALLOWED,
            "Named arguments are not allowed for {0}.",
            RENDER_STRING,
        )
        map.put(
            CfirErrors.MIXING_NAMED_AND_POSITIONAL_ARGUMENTS,
            "Positional argument cannot appear after named argument.",
        )
        map.put(
            CfirErrors.NEED_NAMED_ARGUMENT,
            "Missing argument prefix for named parameter ''{0}''.",
            RENDER_NAME,
        )
        map.put(
            CfirErrors.AMBIGUOUS_CONSTRUCTOR_CALL,
            "Ambiguous constructor call for ''{0}''.",
            RENDER_NAME,
        )
        map.put(
            CfirErrors.AMBIGUOUS_FUNCTION_CALL,
            "Ambiguous function call for ''{0}''.",
            RENDER_NAME,
        )
        map.put(
            CfirErrors.AMBIGUOUS_ARG_TYPE,
            "Ambiguous arguments type in call expression.",
            RENDER_NAME,
        )
        map.put(
            CfirErrors.RECURSIVE_CONSTRUCTOR_CALL,
            "Recursive constructor call detected.",
        )
        map.put(
            CfirErrors.MULTIPLE_PRIMARY_CONSTRUCTORS,
            "Class or struct cannot have more than one primary constructor.",
        )
        map.put(
            CfirErrors.VALUE_TYPE_RECURSIVE,
            "Value type recursive detected.",
        )
        map.put(
            CfirErrors.ILLEGAL_THIS_OR_SUPER_CALL,
            "Illegal place of calling ''{0}''.",
            RENDER_STRING,
        )
        map.put(
            CfirErrors.THIS_OR_SUPER_NOT_ALLOWED_TO_INITIALIZE_NON_STATIC_MEMBER,
            "''{0}'' is not allowed to initialize non-static member.",
            RENDER_STRING,
        )
        map.put(
            CfirErrors.THIS_OR_SUPER_NOT_ALLOWED_TO_INITIALIZE_STATIC_MEMBER,
            "''{0}'' is not allowed to initialize static member.",
            RENDER_STRING,
        )
        map.put(
            CfirErrors.THIS_SUPER_USE_ERROR_OUTSIDE_CLASS,
            "''{0}'' cannot be used outside class or struct or interface.",
            RENDER_STRING,
        )
        map.put(
            CfirErrors.INVALID_THIS_CALL_OUTSIDE_CTOR,
            "Invalid calling ''{0}'' outside the constructor.",
            RENDER_STRING,
        )
        map.put(
            CfirErrors.ILLEGAL_SUPER_ALONE,
            "Invalid super expression, it can only be used on the left-hand side of a dot.",
        )
        map.put(
            CfirErrors.ILLEGAL_THIS_OUTSIDE_STRUCT_CONSTRUCTOR,
            "''this'' is only allowed to be used inside constructor or function for struct.",
        )
        map.put(
            CfirErrors.ILLEGAL_PLACE_OF_CALLING_THIS_OR_SUPER,
            "Call to ''{0}'' must be first expression in constructor.",
            RENDER_STRING,
        )
        map.put(
            CfirErrors.ILLEGAL_PLACE_OF_CALLING_THIS_PRIMARY_CONSTRUCTOR,
            "Invalid calling 'this' in primary constructor.",
        )
        map.put(
            CfirErrors.ASSIGNMENT_OF_MEMBER_VARIABLE_CANNOT_USE_THIS_OR_SUPER,
            "Member ''{0}'' cannot be used in {1}.",
            RENDER_STRING,
            RENDER_STRING,
        )
        map.put(
            CfirErrors.ILLEGAL_MEMBER_USED_IN_OPEN_CONSTRUCTOR,
            "instance member {0} ''{1}'' cannot be accessed in the constructor of open class ''{2}''",
            RENDER_STRING,
            RENDER_STRING,
            RENDER_NAME,
        )
        map.put(
            CfirErrors.ABSTRACT_METHOD_CANNOT_BE_ACCESSED_DIRECTLY,
            "abstract method cannot be accessed directly.",
        )
        map.put(
            CfirErrors.THIS_AS_EXPRESSION_IN_FUNC,
            "''this'' cannot be used as an expression in the {0}",
            RENDER_STRING,
        )
        map.put(CfirErrors.STATIC_MEMBERS_CANNOT_CALL_MEMBERS, "non-static variable 'this' cannot be referenced from a static context")
        map.put(
            CfirErrors.ILLEGAL_ACCESS_NON_STATIC_MEMBER,
            "''{0}'' is non-static member, cannot access by type name",
            RENDER_NAME,
        )
        map.put(
            CfirErrors.STATIC_FUNCTION_CANNOT_ACCESS_NON_STATIC_MEMBER,
            "''{0}'' is non-static member, cannot be accessed by static function",
            RENDER_NAME,
        )
        map.put(
            CfirErrors.STATIC_LAMBDA_CANNOT_ACCESS_NON_STATIC,
            "''{0}'' is non-static member, cannot be accessed by static lambda expression",
            RENDER_NAME,
        )
        map.put(
            CfirErrors.STATIC_VARIABLE_CANNOT_ACCESS_NON_STATIC_MEMBER,
            "''{0}'' is non-static member, cannot be accessed by static variable",
            RENDER_NAME,
        )
        map.put(
            CfirErrors.OBJECT_CANNOT_ACCESS_STATIC_MEMBER,
            "object cannot access static member ''{0}''",
            RENDER_NAME,
        )
        map.put(
            CfirErrors.EXPLICIT_SUPER_CALL_REQUIRED,
            "Explicit super constructor call is required.",
        )
        map.put(
            CfirErrors.NO_NON_PARAM_CONSTRUCTOR_IN_SUPER_CLASS,
            "There is no non-parameter constructor in super class; invoke super explicitly.",
        )
        map.put(
            CfirErrors.INVALID_LOOP_CONTROL,
            "'break' or 'continue' must be used inside a loop.",
        )
        map.put(
            CfirErrors.ILLEGAL_USAGE_OF_MEMBER,
            "''{0}'' is not allowed to be accessed before all member variables are initialized",
            RENDER_NAME,
        )
        map.put(
            CfirErrors.ILLEGAL_USAGE_OF_SUPER_MEMBER,
            "super member ''{0}'' is not allowed to be used before calling super()",
            RENDER_NAME,
        )
        map.put(
            CfirErrors.USED_BEFORE_INITIALIZATION,
            "variable ''{0}'' is used before initialization",
            RENDER_NAME,
        )
        map.put(
            CfirErrors.UNDEFINED_VARIABLE,
            "variable ''{0}'' is used before being defined",
            RENDER_NAME,
        )
        map.put(
            CfirErrors.GLOBAL_VAR_USED_BEFORE_INITIALIZATION,
            "global/static variable ''{0}'' is used before initialization during initializing ''{1}''",
            RENDER_NAME,
            RENDER_NAME,
        )
        map.put(
            CfirErrors.CLASS_UNINITIALIZED_FIELD,
            "Member variable ''{0}'' is not initialized in this constructor.",
            RENDER_NAME,
        )
        map.put(
            CfirErrors.GENERIC_NO_MEMBER_MATCH_IN_UPPER_BOUNDS,
            "''{0}'' is not found for generic type ''{1}'' in its upper bounds.",
            RENDER_NAME,
            RENDER_NAME,
        )
        map.put(
            CfirErrors.GENERIC_NO_METHOD_MATCH_IN_UPPER_BOUNDS,
            "Method ''{0}'' is not found for generic type ''{1}'' in its upper bounds.",
            RENDER_NAME,
            RENDER_NAME,
        )
        map.put(
            CfirErrors.CANNOT_MODIFY_VAR,
            "Instance member variable ''{0}'' cannot be modified in immutable function.",
            RENDER_NAME,
        )
        map.put(
            CfirErrors.IMMUTABLE_FUNCTION_CANNOT_ACCESS_MUTABLE_FUNCTION,
            "Immutable function ''{0}'' cannot access mutable function ''{1}''.",
            RENDER_NAME,
            RENDER_NAME,
        )
        map.put(
            CfirErrors.ILLEGAL_CAPTURE_THIS,
            "'this' is not allowed to be captured in constructor of {0}.",
            RENDER_STRING,
        )
        map.put(
            CfirErrors.CAPTURE_THIS_OR_INSTANCE_FIELD_IN_FUNC,
            "''{0}'' cannot be captured in the {1}.",
            RENDER_NAME,
            RENDER_STRING,
        )
        map.put(
            CfirErrors.ANNOTATION_NO_CONST_INIT,
            "class with '@Annotation' should have 'const' constructor.",
        )
        map.put(
            CfirErrors.INVALID_CFUNC_RETURN_TYPE,
            "C function return type must satisfy CType, but ''{0}'' was found.",
            RENDER_TYPE,
        )
        map.put(CfirErrors.ILLEGAL_USE_OF_ANNOTATION, "{0} cannot be modified with ''{1}''", RENDER_STRING, RENDER_STRING)
        map.put(CfirErrors.ANNOTATION_CALLING_CONV_NOT_SUPPORT, "''@CallingConv'' does not support ''{0}''", RENDER_STRING)
        map.put(CfirErrors.ANNOTATION_INVALID_ARGS_TYPE, "''{0}'' argument has an invalid type", RENDER_STRING)
        map.put(CfirErrors.NATIVE_VAR_ERROR, "variable can not be modified with 'foreign' and implicit @C")
        map.put(CfirErrors.CSTRUCT_CANNOT_HAVE_UNIT_FIELDS, "member variables cannot be type Unit in struct with @C")
        map.put(CfirErrors.CSTRUCT_CANNOT_AUTOBOX, "struct with @C cannot implicitly used as ''{0}''", RENDER_TYPE)
        map.put(CfirErrors.ILLEGAL_MEMBER_OF_CSTRUCT, "member variable ''{0}'' of struct ''{1}'' with @C must satisfy CType", RENDER_NAME, RENDER_NAME)
        map.put(
            CfirErrors.ENUM_PATTERN_FUNC_CTYPE_ERROR,
            "enum constructor ''{0}'' in enum ''{1}'' cannot be used with C struct payload",
            RENDER_NAME,
            RENDER_NAME,
        )
        map.put(
            CfirErrors.CONDITIONAL_COMPILATION_NOT_SUPPORT_OP,
            "conditional compilation ''{0}'' does not support operator ''{1}''",
            RENDER_STRING,
            RENDER_STRING,
        )
        map.put(
            CfirErrors.CONDITIONAL_COMPILATION_NOT_SUPPORT_THIS_CONDITION,
            "conditional compilation does not support condition ''{0}''",
            RENDER_STRING,
        )
        map.put(
            CfirErrors.CONDITIONAL_COMPILATION_NOT_SUPPORT_BUILTIN_VALUE,
            "builtin condition ''{0}'' does not support ''{1}'', supported values: ''{2}''",
            RENDER_STRING,
            RENDER_STRING,
            RENDER_STRING,
        )
        map.put(
            CfirErrors.CONDITIONAL_COMPILATION_NOT_SUPPORT_CJC_VERSION_FORMAT,
            "cjc version format should be ''xx.xx.xx''",
        )
        map.put(
            CfirErrors.CONDITIONAL_COMPILATION_INVALID_CONDITION_EXPR,
            "conditional compilation does not support this expression",
        )
        map.put(
            CfirErrors.CONDITIONAL_COMPILATION_NOT_HAVE_CONDITION_EXPR,
            "conditional compilation should have a condition expression",
        )
        map.put(
            CfirErrors.CONDITIONAL_COMPILATION_INVALID_CONDITION_VALUE,
            "conditional compilation condition value must be a string literal without interpolation",
        )
        map.put(CfirErrors.CFUNC_CANNOT_HAVE_NAMED_ARGS, "CFunc cannot have named arguments")
        map.put(CfirErrors.CFUNC_CANNOT_HAVE_UNIT_ARGS, "CFunc cannot have arguments of type Unit")
        map.put(CfirErrors.UNIT_CANNOT_BE_CFUNC_ARGUMENT, "Unit cannot be used as an argument of a C function")
        map.put(CfirErrors.CFUNC_CANNOT_CAPTURE_VAR, "cannot capture variable ''{0}'' in CFunc lambda expression", RENDER_NAME)
        map.put(CfirErrors.CFUNC_CANNOT_CAPTURE_THIS, "''{0}'' is not allowed to be captured in CFunc lambda expression", RENDER_STRING)
        map.put(CfirErrors.FUNC_CAPTURE_VAR_NOT_CTYPE, "captured variable mustn't be struct with @C")
        map.put(CfirErrors.CFFI_CANNOT_HAVE_TYPE_PARAM, "{0} cannot have type parameters", RENDER_STRING)
        map.put(CfirErrors.CFUNC_TYPE, "CFunc type must be a function type")
        map.put(CfirErrors.CFUNC_TOO_MANY_ARGUMENTS, "CFunc constructor requires exactly one argument")
        map.put(CfirErrors.CFUNC_CTOR_MUST_BE_CPOINTER, "CFunc constructor argument must be a CPointer")
        map.put(CfirErrors.POINTER_SINGLE_ELEMENT_TYPE_ERROR, "CPointer constructor argument must be a CPointer or CFunc")
        map.put(CfirErrors.POINTER_TOO_MUCH_ARGUMENT, "CPointer constructor accepts at most one argument")
        map.put(
            CfirErrors.INVALID_CFUNC_PARAMETER_TYPE,
            "arguments type of CFunc must be instantiated with CType, but ''{0}'' was found.",
            RENDER_TYPE,
        )
        map.put(
            CfirErrors.UNSAFE_FUNCTION_INVOKE_FAILED,
            "unsafe function or native function should be invoked in unsafe context.",
        )
        map.put(
            CfirErrors.CFUNC_VAR_CANNOT_HAVE_VAR_PARAM,
            "CFunc with variable-length parameters cannot be assigned to variables",
        )
        map.put(
            CfirErrors.ONLY_CFUNC_CAN_USE_ANNOTATION,
            "only CFunc can use ''{0}''",
            RENDER_STRING,
        )
        map.put(
            CfirErrors.ILLEGAL_SCOPE_USE_OF_ANNOTATION,
            "''{0}'' can only be used in top-level scope",
            RENDER_STRING,
        )
        map.put(
            CfirErrors.THROW_EXPR_WITH_WRONG_TYPE,
            "the object thrown must derive from ''core.Exception''",
        )
        map.put(
            CfirErrors.CATCH_TYPE_MUST_EXTEND_EXCEPTION,
            "the exception catch type must be class and extends from core.Exception or core.Error",
        )
        map.put(
            CfirErrors.MISMATCHING_CATCH_BLOCK,
            "The type of this catch block is ''{0}'', which mismatches the smallest common supertype ''{1}'' of previous branches.",
            RENDER_TYPE,
            RENDER_TYPE,
        )
        map.put(
            CfirErrors.USELESS_EXCEPTION_TYPE,
            "useless exception type",
        )
        map.put(
            CfirErrors.RANGE_STEP_CANNOT_BE_ZERO,
            "step cannot be zero in range expression",
        )
        map.put(
            CfirErrors.EFFECTS_FEATURE_DISABLED,
            "effects feature is disabled for ''{0}''.",
            RENDER_STRING,
        )
        map.put(
            CfirErrors.COMMAND_INCOMPATIBLE_TYPE,
            "the performed expression must implement ''stdx.effect.Command<T>'', but actual type is ''{0}''.",
            RENDER_TYPE,
        )
        map.put(
            CfirErrors.COMMAND_HANDLE_TYPE_ERROR,
            "the command handle type must implement ''stdx.effect.Command<T>'', but actual type is ''{0}''.",
            RENDER_TYPE,
        )
        map.put(
            CfirErrors.IMPLICIT_RESUME_OUTSIDE_HANDLER,
            "''resume'' outside of an immediate handler must have a resumption argument.",
        )
        map.put(
            CfirErrors.RESUME_NO_WITH,
            "a resumption of non-Unit type ''{0}'' must have a ''with'' or ''throwing'' clause.",
            RENDER_TYPE,
        )
        map.put(
            CfirErrors.RESUME_THROWING_MISMATCH_TYPE,
            "the type of ''resume throwing'' must be a subtype of ''std.core.Exception'' or ''std.core.Error'', but actual type is ''{0}''.",
            RENDER_TYPE,
        )
        map.put(
            CfirErrors.MISMATCHING_HANDLE_BLOCK,
            "The type of this handle block is ''{0}'', which mismatches the smallest common supertype ''{1}'' of previous branches.",
            RENDER_TYPE,
            RENDER_TYPE,
        )
        map.put(
            INVALID_OPERATOR_PARAMETER_COUNT,
            "invalid number of parameters for operator ''{0}'': expected {1}, but found {2}",
            RENDER_STRING,
            RENDER_STRING,
            RENDER_STRING,
        )
        map.put(
            CfirErrors.OPERATOR_OVERLOAD_BUILT_IN_UNARY_OPERATOR,
            "operator func ''{0}''() of type ''{1}'' is a built-in function and cannot be overridden",
            RENDER_STRING,
            RENDER_STRING,
        )
        map.put(
            CfirErrors.OPERATOR_OVERLOAD_BUILT_IN_BINARY_OPERATOR,
            "operator func ''{0}''({2}) of type ''{1}'' is a built-in function and cannot be overridden",
            RENDER_STRING,
            RENDER_STRING,
            RENDER_STRING,
        )
        map.put(CfirErrors.REPEATED_MODIFIER, "Repeated modifier ''{0}''.", TO_STRING)
        map.put(CfirErrors.REDUNDANT_MODIFIER, "redundant modifier: ''{0}''", TO_STRING, TO_STRING)
        map.put(CfirErrors.UNSAFE_WILL_BE_IGNORED, "''unsafe'' modifier will be ignored in backend ''{0}''", RENDER_STRING)
        map.put(CfirErrors.CONFUSING_LINE_TERMINATOR, "possibly confusing line terminator")
        map.put(CfirErrors.EMPTY_ANNOTATION_ATTRIBUTE, "empty attribute of annotation ''@{0}''", RENDER_STRING)
        map.put(CfirErrors.DUPLICATED_ANNOTATION_ATTRIBUTE_VALUE, "duplicated attribute value: ''{0}''", RENDER_STRING)
        map.put(CfirErrors.JAVA_MIRROR_PROPERTY_DEPRECATED, "java-mirrored property is deprecated, use field instead")
        map.put(
            CfirErrors.IGNORE_OPEN,
            "the current member should not have 'open' modifier because it is in a non-inheritable class",
        )
        map.put(CfirErrors.INCOMPATIBLE_MODIFIERS, "Incompatible modifiers: ''{0}'' and ''{1}''.", TO_STRING, TO_STRING)
        map.put(CfirErrors.WRONG_MODIFIER_TARGET, "Modifier ''{0}'' is not applicable to ''{1}''.", TO_STRING, RENDER_STRING)
        map.put(
            CfirErrors.WRONG_MODIFIER_CONTAINING_DECLARATION,
            "Modifier ''{0}'' is not applicable inside ''{1}''.",
            TO_STRING,
            RENDER_STRING,
        )
        map.put(CfirErrors.REDUNDANT_MODIFIER_FOR_TARGET, "redundant modifier: ''{0}''", TO_STRING, RENDER_STRING)
        map.put(CfirErrors.DEPRECATED_MODIFIER_FOR_TARGET, "Modifier ''{0}'' is deprecated for ''{1}''.", TO_STRING, RENDER_STRING)
        map.put(
            CfirErrors.DEPRECATED_MODIFIER_CONTAINING_DECLARATION,
            "Modifier ''{0}'' is deprecated inside ''{1}''.",
            TO_STRING,
            RENDER_STRING,
        )
        map.put(CfirErrors.DEPRECATED_MODIFIER_PAIR, "Modifier ''{0}'' is deprecated in combination with ''{1}''.", TO_STRING, TO_STRING)
        map.put(
            CfirErrors.CANNOT_WEAKEN_ACCESS_PRIVILEGE,
            "a deriving member must be at least as visible as its base member. the visibility of the base ''{0}'' is ''{1}''",
            RENDER_NAME,
            VISIBILITY,
        )
        map.put(
            CfirErrors.WEAK_VISIBILITY,
            "a deriving member must be at least as visible as its base member. the visibility of the base ''{0}'' is ''{1}''",
            RENDER_NAME,
            VISIBILITY,
        )
        map.put(CfirErrors.NON_EXHAUSTIVE_MATCH, "match expression is not exhaustive. Missing cases: {0}", RENDER_STRING_LIST)
        map.put(
            CfirErrors.TUPLE_PATTERN_NOT_MATCH,
            "{0} isn't a tuple to match tuple pattern.",
            RENDER_STRING,
        )
        map.put(CfirErrors.TUPLE_PATTERN_WITH_CORRECT_SIZE_EXPECTED, "Tuple pattern with correct size expected.")
        map.put(CfirErrors.MISMATCHED_TYPE_FOR_PATTERN_IN_VARDECL, "The pattern in this variable declaration cannot match its type.")
        map.put(
            CfirErrors.PATTERN_NOT_MATCH,
            "{0} pattern is not matched.",
            RENDER_STRING,
        )
        map.put(
            CfirErrors.ENUM_PATTERN_PARAM_SIZE_ERROR,
            "enum pattern's parameters size is wrong.",
        )
        map.put(
            CfirErrors.FORIN_PATTERN_MUST_BE_IRREFUTABLE,
            "the pattern in for-in expression must be irrefutable.",
        )
        map.put(
            CfirErrors.EXPR_IN_FORIN_MUST_HAS_ITERATOR,
            "the type ''{0}'' of expression in for-in expression does not implement Iterator",
            RENDER_TYPE,
        )
        map.put(
            CfirErrors.NOT_OVERLOAD_IN_MATCH,
            "No overloaded '==' function in match case pattern.",
        )
        map.put(
            CfirErrors.MATCH_CASE_HAS_NO_TYPE,
            "This match case has no type.",
        )
        map.put(
            CfirErrors.MATCH_CASE_MUST_HAVE_DEFAULT,
            "A match expression without a selector must have a default case.",
        )
        map.put(
            CfirErrors.UNDECLARED_TYPE_NAME,
            "Undeclared type name ''{0}''.",
            RENDER_STRING,
        )
        map.put(
            CfirErrors.UNRESOLVED_REFERENCE,
            "Unresolved reference: ''{0}''.",
            RENDER_STRING,
            NOT_RENDERED,
        )
        map.put(
            CfirErrors.INVALID_BINARY_OPERATOR,
            "invalid binary operator ''{0}'' on type ''{1}'' and ''{2}'', you may want to implement ''operator func {0}(right: {2})'' for type ''{1}''",
            RENDER_STRING,
            RENDER_STRING,
            RENDER_STRING,
        )
        map.put(
            CfirErrors.FLOW_EXPRESSIONS_USE_THIS_OR_SUPER,
            // 对齐 C++ DiagnosticSema.def:149 `"'%s' is not allowed to be used in flow expressions"`
            "''{0}'' is not allowed to be used in flow expressions",
            RENDER_STRING,
        )
        map.put(
            CfirErrors.NO_MATCHING_OPERATOR_INVOKE,
            "no matching function for operator ''()'' on type ''{1}''",
            RENDER_STRING,
            RENDER_TYPE,
        )
        map.put(
            CfirErrors.NO_MATCH_FUNCTION_DECLARATION_FOR_CALL,
            "no matching function declaration for function call",
        )
        map.put(
            CfirErrors.NO_MATCH_FUNCTION_DECLARATION_FOR_REF,
            "no matching function declaration for function reference",
        )
        map.put(
            CfirErrors.AMBIGUOUS_FUNCTION_REFERENCE,
            "ambiguous match for function reference ''{0}''",
            RENDER_NAME,
        )
        map.put(
            CfirErrors.NO_MATCH_OPERATOR_FUNCTION_CALL,
            "no matching function for operator ''()'' function call",
        )
        map.put(
            LITERAL_NUMERIC_OVERFLOW,
            "Numeric literal ''{0}'' is out of range for target type ''{1}''.",
            RENDER_STRING,
            RENDER_TYPE,
        )
        map.put(
            TYPECAST_OVERFLOW,
            "Type conversion from ''{0}'' to ''{1}'' would overflow.",
            RENDER_TYPE,
            RENDER_TYPE,
        )
        map.put(
            CONST_EVAL_DIVIDE_BY_ZERO,
            "Constant evaluation failed: operator ''{0}'' has a zero divisor.",
            RENDER_STRING,
        )
        map.put(
            CONST_EVAL_ARITHMETIC_OVERFLOW,
            "Constant evaluation overflow in operator ''{0}''.",
            RENDER_STRING,
        )
        map.put(
            CONST_EVAL_NEGATIVE_SHIFT_COUNT,
            "Shift count is negative during constant evaluation.",
        )
        map.put(
            CONST_EVAL_SHIFT_COUNT_OVERFLOW,
            "Shift count overflow during constant evaluation.",
        )
        map.put(
            TYPE_MISMATCH,
            "Type mismatch: inferred type is ''{1}'', but ''{0}'' was expected.",
            RENDER_TYPE,
            RENDER_TYPE,
            NOT_RENDERED,
        )
        map.put(
            PATTERN_INITIALIZER_TYPE_MISMATCH,
            "Initializer type mismatch: inferred type is ''{1}'', but ''{0}'' was expected for pattern variable.",
            RENDER_TYPE,
            RENDER_TYPE,
            NOT_RENDERED,
        )
        map.put(
            ARGUMENT_TYPE_MISMATCH,
            "Argument type mismatch: actual type is ''{1}'', but ''{0}'' was expected.",
            RENDER_TYPE,
            RENDER_TYPE,
            NOT_RENDERED,
        )
        map.put(
            RETURN_TYPE_MISMATCH,
            "Return type mismatch: expected ''{0}'', actual ''{1}''.",
            RENDER_TYPE,
            RENDER_TYPE,
            NOT_RENDERED,
        )
        map.put(
            CfirErrors.ASSIGNMENT_TYPE_MISMATCH,
            "Assignment type mismatch: expected ''{0}'', actual ''{1}''.",
            RENDER_TYPE,
            RENDER_TYPE,
            NOT_RENDERED,
        )
        map.put(
            TYPE_INCOMPATIBLE,
            "Type incompatible in this {0}.",
            RENDER_STRING,
        )
        map.put(
            CfirErrors.VARRAY_SIZE_MISMATCH,
            "VArray size mismatch: expected size ''{0}'', actual size ''{1}'' for element type ''{2}''.",
            TO_STRING,
            TO_STRING,
            RENDER_TYPE,
        )
        map.put(
            CfirErrors.GENERIC_TYPE_SHOULD_BE_USED_WITH_TYPE_ARGUMENT,
            "generic type ''{0}'' should be used with type argument",
            RENDER_NAME,
        )
        map.put(CfirErrors.INVALID_POSITION_OF_THIS_TYPE, "'This' type is not allowed here")
        map.put(
            CfirErrors.ABSTRACT_MEMBER_NOT_IMPLEMENTED,
            "class ''{0}'' does not implement inherited abstract members",
            RENDER_NAME,
        )

        map.put(CANNOT_INFER_PARAMETER_TYPE, "Cannot infer type for type parameter ''{0}''. Specify it explicitly.", DECLARATION_NAME)
        map.put(NEW_INFERENCE_ERROR, "Inference error: {0}", RENDER_STRING)
        map.put(ARRAY_LITERAL_TYPE_CANNOT_BE_INFERRED, "array literal type cannot be inferred")
        map.put(INCONSISTENT_ARRAY_LITERAL_ELEMENT_TYPE, "inconsistent element type for array literal")
        map.put(
            TYPE_INFERENCE_ONLY_INPUT_TYPES_ERROR,
            "Cannot infer type parameter ''{0}'' only from input positions.",
            DECLARATION_NAME,
        )
        map.put(
            BUILDER_INFERENCE_MULTI_LAMBDA_RESTRICTION,
            "Builder inference cannot infer type parameter ''{0}'' for declaration ''{1}'' across multiple lambda arguments.",
            RENDER_NAME,
            RENDER_NAME,
        )
        map.put(
            CfirErrors.NAME_IN_CONSTRAINT_IS_NOT_A_TYPE_PARAMETER,
            "''{0}'' is not a type parameter of this declaration.",
            RENDER_NAME,
        )
        map.put(
            CfirErrors.ONLY_ONE_CLASS_BOUND_ALLOWED,
            "Only one upper bound can be a concrete class, struct, enum, or primitive type.",
        )
        map.put(
            CfirErrors.REPEATED_BOUND,
            "Type parameter already has this bound.",
        )
        map.put(
            CfirErrors.MULTIPLE_CLASS_UPPER_BOUNDS,
            "Generic parameter cannot have two or more class upper bounds without subtype relation.",
        )
        map.put(
            CfirErrors.CONFLICTING_UPPER_BOUNDS,
            "Type parameter has conflicting upper bounds.",
        )
        map.put(
            INFERRED_TYPE_VARIABLE_INTO_EMPTY_INTERSECTION,
            "Type parameter ''{0}'' was inferred into an empty intersection of {1}. Reason: {2}{3}",
            RENDER_STRING,
            RENDER_TYPE_LIST,
            RENDER_STRING,
            RENDER_STRING,
        )
        map.put(
            INFERRED_TYPE_VARIABLE_INTO_POSSIBLE_EMPTY_INTERSECTION,
            "Type parameter ''{0}'' was inferred into a possibly empty intersection of {1}. Reason: {2}{3}",
            RENDER_STRING,
            RENDER_TYPE_LIST,
            RENDER_STRING,
            RENDER_STRING,
        )

        // ================================================================
        // General
        // ================================================================
        map.put(CfirErrors.INVALID_NODE_AFTER_CHECK, "semantic error")
        map.put(CfirErrors.UNABLE_TO_INFER_DECL, "unable to infer declaration type, please add type annotation")
        map.put(CfirErrors.MISMATCHED_TYPES_MULTIPLE_ASSIGN, "mismatched types, the expression has type ''{0}''", RENDER_TYPE)
        map.put(CfirErrors.MISMATCHED_TYPES_BECAUSE, "mismatched types: expected ''{0}'', found ''{1}'', expected ''{0}'' because of {2}", RENDER_TYPE, RENDER_TYPE, RENDER_STRING)
        map.put(CfirErrors.AMBIGUOUS_USE, "ambiguous use of ''{0}''", RENDER_NAME)
        map.put(CfirErrors.CONFLICT_WITH_SUB_PACKAGE, "top-level declaration ''{0}'' is conflicted with possible sub-package ''{1}''", RENDER_NAME, RENDER_NAME)
        map.put(CfirErrors.CORE_OBJECT_NOT_FOUND_WHEN_NO_PRELUDE, "class 'Object' of package 'std/core' is not found, cannot use '--no-prelude' option")
        map.put(CfirErrors.NO_CORE_OBJECT, "`core` package should be imported")
        map.put(CfirErrors.ACCESSIBILITY_WITH_MAIN_HINT, "''{0}'' declaration uses {2} types", RENDER_STRING, RENDER_NAME, VISIBILITY)
        map.put(CfirErrors.ACCESSIBILITY_ERROR, "''{0}'' declaration uses {1} types", RENDER_STRING, VISIBILITY)
        map.put(CfirErrors.PARAM_COUNT_MISMATCH, "mismatched number of parameters: expected ''{0}'', found ''{1}''", TO_STRING, TO_STRING)

        // ================================================================
        // Function
        // ================================================================
        map.put(CfirErrors.UNABLE_TO_INFER_RETURN_TYPE, "unable to infer return type, please add type annotation")
        map.put(
            CfirErrors.INCOMPATIBLE_FUNC_BODY_AND_RETURN_TYPE,
            "the return type of this function cannot be calculated from the function body and all the return expressions",
        )
        map.put(CfirErrors.UNABLE_TO_INFER_GENERIC_FUNC, "unable to infer generic argument of this function")
        map.put(CfirErrors.INVALID_CALLED_OBJECT, "called object is not a function or constructor")
        map.put(CfirErrors.INVALID_RETURN, "'return' must be used inside a function body")
        map.put(CfirErrors.INVALID_RETURN_IN_STATIC_INIT, "'return' cannot be used inside the static initializer")
        map.put(CfirErrors.INVALID_SUBSCRIPT_ASSIGN_PARAMETER, "overloaded operator '[]' can only have one named parameter 'value'")
        map.put(CfirErrors.INVALID_SUBSCRIPT_ASSIGN_PARAMETER_NUM, "overloaded operator '[]' should have at least one positional parameter for index")
        map.put(CfirErrors.INVALID_SUBSCRIPT_ASSIGN_RETURN, "the return type of subscript assignment must be 'Unit'")
        map.put(CfirErrors.STATIC_FUNCTION_OVERLOAD_CONFLICTS, "overloaded functions ''{0}'' cannot mix static and non-static", RENDER_NAME)
        map.put(CfirErrors.USE_MUTABLE_FUNC_ALONE, "mutable function ''{0}'' cannot be used alone as reference", RENDER_NAME)
        map.put(CfirErrors.UNSAFE_FUNC_CAN_ONLY_BE_CALLED, "the unsafe function can only be called rather than as name reference")
        map.put(CfirErrors.AMBIGUOUS_MATCH_PRIMITIVE_EXTEND, "ambiguous match for function call ''{0}'' of these extended types: {1}", RENDER_NAME, RENDER_NAME_LIST)
        map.put(CfirErrors.CANNOT_HAVE_DEFAULT_PARAM, "optional parameter cannot be used in {0} function", RENDER_STRING)
        map.put(CfirErrors.TRAILING_LAMBDA_CANNOT_USED_FOR_NON_FUNCTION, "trailing lambda cannot be used for non-function type ''{0}''", RENDER_TYPE)
        map.put(CfirErrors.LAMBDA_MUST_HAVE_TYPE_ANNOTATION, "parameters of this lambda expression must have type annotations")
        map.put(CfirErrors.USE_FUNC_CAPTURE_VAR_ALONE, "{0} capturing mutable variables needs to be called directly", RENDER_STRING)
        map.put(CfirErrors.FUNC_CAPTURE_VAR_CANNOT_ASSIGN, "{0} captured a mutable variable {1}, {2} cannot be assigned to a variable", RENDER_STRING, RENDER_STRING, RENDER_STRING)
        map.put(CfirErrors.FUNC_CAPTURE_VAR_CANNOT_RETURN, "{0} captured a mutable variable {1}, {2} cannot be returned", RENDER_STRING, RENDER_STRING, RENDER_STRING)
        map.put(CfirErrors.FUNC_CAPTURE_VAR_CANNOT_PARAM, "{0} captured a mutable variable {1}, {2} cannot be passed as an argument", RENDER_STRING, RENDER_STRING, RENDER_STRING)
        map.put(CfirErrors.FUNC_CAPTURE_VAR_CANNOT_EXPR, "{0} captured a mutable variable {1}, {2} cannot be used as an expression", RENDER_STRING, RENDER_STRING, RENDER_STRING)

        // ================================================================
        // Expression
        // ================================================================
        map.put(CfirErrors.UNABLE_TO_INFER_EXPR, "unable to infer the type of this expression, please add type annotation")
        map.put(CfirErrors.EXCEED_FLOAT_LITERAL_RANGE, "the number ''{0}'' exceeds the value range of floating-point literal", RENDER_STRING)
        map.put(CfirErrors.FLOAT_LITERAL_TOO_LARGE, "magnitude of floating-point literal too large for type ''{0}'', maximum is {1}", RENDER_TYPE, RENDER_STRING)
        map.put(CfirErrors.FLOAT_LITERAL_TOO_SMALL, "magnitude of floating-point literal too small for type ''{0}'', minimum is {1}", RENDER_TYPE, RENDER_STRING)
        map.put(CfirErrors.INVALID_UNARY_EXPR, "invalid unary operator ''{0}'' on type ''{1}''", RENDER_STRING, RENDER_TYPE)
        map.put(CfirErrors.INVALID_UNARY_EXPR_WITH_TARGET, "invalid unary operator ''{0}'' on type ''{1}'' with return type ''{2}''", RENDER_STRING, RENDER_TYPE, RENDER_TYPE)
        map.put(CfirErrors.INVALID_SUBSCRIPT_EXPR, "invalid subscript operator [] on type ''{0}'' with index {1}", RENDER_TYPE, RENDER_STRING)
        map.put(CfirErrors.BUILTIN_INDEX_IN_BOUND, "builtin index is out of bounds")
        map.put(CfirErrors.CANNOT_ASSIGN_TO_SUBSCRIPT, "cannot assign to this subscript expression")
        map.put(CfirErrors.NOT_MEMBER_OF, "''{0}'' is not a member of {1} ''{2}''", RENDER_NAME, RENDER_STRING, RENDER_NAME)
        map.put(CfirErrors.MEMBER_NOT_IMPORTED, "''{0}'' is not imported", RENDER_NAME)
        map.put(CfirErrors.CANNOT_ASSIGN_TO_IMMUTABLE, "cannot assign to immutable value")
        map.put(CfirErrors.INTRINSIC_FUNCTION_MUST_BE_TOPLEVEL, "intrinsic function must be toplevel scope")
        map.put(CfirErrors.INTRINSIC_FUNCTION_CANNOT_HAVE_BODY, "intrinsic function cannot have body")
        map.put(CfirErrors.INTRINSIC_FUNCTION_DUPLICATED, "duplicated intrinsic function ''{0}''", RENDER_STRING)
        map.put(CfirErrors.INVALID_INTRINSIC_DECL, "intrinsic function ''{0}'' cannot be declared in ''{1}'' package", RENDER_STRING, RENDER_STRING)
        map.put(CfirErrors.UNQUALIFIED_LEFT_VALUE_ASSIGNED, "''{0}'' can not be assigned", RENDER_NAME)
        map.put(CfirErrors.DIFFERENT_OR_PATTERN, "patterns connected by '|' should be of the same kind: {0}", RENDER_STRING)
        map.put(CfirErrors.VAR_IN_OR_PATTERN, "cannot introduce variables in patterns connected by '|'")
        map.put(CfirErrors.VAR_IN_OR_CONDITION, "cannot introduce variables in conditions connected by '||'")
        map.put(CfirErrors.UNREACHABLE_PATTERN, "unreachable pattern")
        map.put(CfirErrors.ENUM_CONSTRUCTOR_WITH_PARAM_MUST_HAVE_ARGS, "enum constructor ''{0}'' must be used with arguments", RENDER_NAME)
        map.put(CfirErrors.DUPLICATED_ITEM_IN_ENUM, "''{0}'' is already exist in enum ''{1}''", RENDER_NAME, RENDER_NAME)
        map.put(CfirErrors.OPTIONAL_CHAIN_NON_OPTIONAL, "cannot use optional chaining on non-optional value of type ''{0}''", RENDER_TYPE)
        map.put(CfirErrors.CAPTURE_BEFORE_INITIALIZATION, "cannot capture variable ''{0}'' before initialization", RENDER_NAME)
        map.put(CfirErrors.CAPTURE_HAS_SHADOW_VARIABLE, "captured variable ''{0}'' has a shadow variable in an intermediate scope", RENDER_NAME)
        map.put(CfirErrors.INTERPOLATION_IN_CONST_PATTERN, "cannot use string interpolation in constant pattern")
        map.put(CfirErrors.INVALID_STRING_IMPLEMENTATION, "string interpolation expression must implement 'core.ToString'")
        map.put(CfirErrors.CANNOT_REF_TO_PKG_NAME, "package name cannot be referred independently")
        map.put(CfirErrors.USE_EXPR_WITHOUT_IMPORT, "import ''{0}'' to use the ''{1}'' expression", RENDER_NULLABLE_FQNAME, RENDER_STRING)

        // ================================================================
        // GenericDeep
        // ================================================================
        map.put(CfirErrors.GENERIC_TYPE_INCONSISTENT, "generic types substitutions are inconsistent for ''{0}''", RENDER_NAME)
        map.put(CfirErrors.GENERIC_ARGUMENT_NO_MATCH, "type argument's number does not match type parameter's number")
        map.put(CfirErrors.NON_GENERIC_FUNCTION_WITH_TYPE_ARGUMENT, "non-generic function should not be used with type argument")
        map.put(CfirErrors.INVALID_TYPE_PARAM_OF_ENUM_MEMBER_ACCESS, "type arguments are not allowed on an enum member when its owner is explicit")
        map.put(CfirErrors.GENERIC_TYPE_ARGUMENT_NOT_MATCH_CONSTRAINT, "generic type argument ''{0}'' does not match upper bound ''{1}'' of ''{2}''", RENDER_TYPE, RENDER_TYPE, RENDER_TYPE)
        map.put(CfirErrors.GENERIC_CONSTRAINT_NOT_LOOSER, "the constraint of type parameter is not looser than parent's constraint")
        map.put(CfirErrors.GENERIC_INFINITE_INSTANTIATION, "generic infinite instantiation")
        map.put(CfirErrors.GENERIC_INSTANTIATION_CAUSES_AMBIGUOUS_FUNCTIONS, "generic instantiation ''{0}'' causes ambiguous function ''{1}''", RENDER_NAME, RENDER_NAME)
        map.put(CfirErrors.CANNOT_INSTANTIATED_BY_INCOMPLETE_TYPE, "generic parameter ''{0}'' cannot be instantiated by incomplete type ''{1}''", RENDER_NAME, RENDER_TYPE)
        map.put(CfirErrors.GENERIC_PARAM_EXIST_IN_CLASS_IRRELEVANT_UPPERBOUND_RECURSIVELY, "generic parameter ''{0}'' cannot be used in class irrelevant upper bounds ''{1}''", RENDER_NAME, RENDER_TYPE)
        map.put(CfirErrors.GENERIC_PARAM_DIRECTLY_RECURSIVE, "generic parameter ''{0}'' is bounded directly recursively with ''{1}'' which is forbidden", RENDER_NAME, RENDER_NAME)
        map.put(CfirErrors.UPPER_BOUND_MUST_BE_CLASS_OR_INTERFACE, "the upper bound ''{0}'' of generic parameter ''{1}'' must be class or interface", RENDER_TYPE, RENDER_NAME)
        map.put(CfirErrors.GENERIC_STATIC_ACCESS, "cannot access static member with generic parameter in '@Java' types")
        map.put(CfirErrors.PRIMITIVE_TYPE_AS_GENERICS_ARG, "only reference types are available for '@Java' generics")
        map.put(CfirErrors.MEET_CONSTRAINT_INDIRECTLY, "types that meet constraints by 'extend' cannot be used in '@Java' generics")
        map.put(CfirErrors.GENERIC_UPPER_BOUNDS_MUST_BE_JAVA_IN_JAVA, "generic type's upper bound in types annotated with '@Java' should be annotated with '@Java' too")

        // ================================================================
        // InheritanceDeep
        // ================================================================
        map.put(CfirErrors.INHERIT_MEMBER_KIND_INCONSISTENT, "{0} member ''{1}'' cannot have the same name with {2} member in {3}", RENDER_STRING, RENDER_NAME, RENDER_STRING, RENDER_NAME)
        map.put(
            CfirErrors.STATIC_AND_NON_STATIC_MEMBER_CANNOT_HAVE_SAME_NAME,
            "{0} member ''{1}'' cannot have the same name with {2} member in {3}",
            RENDER_STRING,
            RENDER_NAME,
            RENDER_STRING,
            RENDER_STRING,
        )
        map.put(
            CfirErrors.CANNOT_CONVERT_LITERAL,
            "cannot convert a ''{0}'' literal to type ''{1}''.",
            RENDER_STRING,
            RENDER_TYPE,
        )
        map.put(
            CfirErrors.MEMBER_VARIABLE_CAN_NOT_SHADOW,
            "the variable ''{0}'' must not shadow a member variable of the supertype",
            RENDER_NAME
        )
        map.put(CfirErrors.CANNOT_OVERRIDE, "cannot override {0} ''{1}''", RENDER_STRING, RENDER_NAME)
        map.put(
            CfirErrors.INVALID_OVERRIDE_MEMBER_IN_CLASS,
            "cannot override non-abstract {0} ''{1}'' with abstract {0}",
            RENDER_STRING,
            RENDER_NAME,
        )
        map.put(
            CfirErrors.NEED_MEMBER_IMPLEMENTATION,
            "implementation of function or property is needed in ''{0}''",
            RENDER_STRING,
        )
        map.put(
            CfirErrors.INTERFACE_MEMBER_MUST_BE_IMPLEMENTED,
            "interface {0} ''{1}'' must be implemented in ''{2}''",
            RENDER_STRING,
            RENDER_NAME,
            RENDER_STRING,
        )
        map.put(
            CfirErrors.INCOMPATIBLE_MUT_MODIFIER_BETWEEN_STRUCT_AND_INTERFACE,
            "mut modifier is inconsistent with inherited interface member",
        )
        map.put(CfirErrors.INHERIT_SUPER_MEMBER_KIND_INCONSISTENT, "inherited members ''{0}'' have inconsistent decl types", RENDER_NAME)
        map.put(CfirErrors.INHERIT_MEMBER_TYPE_INCONSISTENT, "{0} of the inherited {1} members ''{2}'' are not identical and not in subtype relation", RENDER_STRING, RENDER_STRING, RENDER_NAME)
        map.put(CfirErrors.INHERIT_ABSTRACT_CLASS_STATIC_UNIMPLEMENT_FUNC, "abstract class ''{0}'' cannot contain unimplemented static {1} ''{2}''", RENDER_NAME, RENDER_STRING, RENDER_NAME)
        map.put(CfirErrors.INVALID_MEMBER_VISIBILITY_IN_CLASS, "the visibility of an ''{0}'' {1} must be 'public' or 'protected'", RENDER_STRING, RENDER_STRING)
        map.put(CfirErrors.CANNOT_INHERIT_SEALED, "cannot {0} {1} 'sealed' {2} ''{3}''", RENDER_STRING, RENDER_STRING, RENDER_STRING, RENDER_NAME)
        map.put(CfirErrors.INHERIT_THREAD_CONTEXT_INVALID, "user defined decl ''{0}'' not support to inherit, implement or extend 'ThreadContext'", RENDER_NAME)
        map.put(CfirErrors.INHERIT_THREAD_CONTEXT_NOT_OPEN, "''{0}'' cannot be modified with 'open' when inherit, implement or extend 'ThreadContext'", RENDER_NAME)
        map.put(CfirErrors.INHERIT_NOT_RETURN_THIS, "an open function that returns 'This' must keep the return type 'This' when overridden")

        // ================================================================
        // Spawn
        // ================================================================
        map.put(CfirErrors.SPAWN_ARG_INVALID, "invalid argument of spawn expr, user-defined 'ThreadContext' types are prohibited now")
        map.put(CfirErrors.SPAWN_ARG_NO_EFFECT, "argument of spawn expr does not take effect at current backend")

        // ================================================================
        // Interface
        // ================================================================
        map.put(CfirErrors.INTERFACE_CALL_WITH_UNIMPLEMENTED_CALL, "static invocation contains unimplemented static {0} ''{1}''", RENDER_STRING, RENDER_NAME)

        // ================================================================
        // ClassStructSemantics
        // ================================================================
        map.put(CfirErrors.TYPE_UNINITIALIZED_STATIC_FIELD, "the static member variable ''{0}'' is not initialized", RENDER_NAME)
        map.put(CfirErrors.INSTANCE_FUNC_CANNOT_BE_USED_IN_FINALIZER, "instance {0} cannot be used in the finalizer", RENDER_STRING)
        map.put(
            CfirErrors.FINALIZER_FORBIDDEN_IN_CLASS,
            "finalizer is not allowed in {1} class ''{0}''",
            RENDER_NAME,
            RENDER_STRING
        )
        map.put(CfirErrors.CANNOT_CURRYING, "{0} cannot be currying function", RENDER_STRING)
        map.put(CfirErrors.CANNOT_HAVE_PARAMETER, "{0} cannot have parameter", RENDER_STRING)
        map.put(CfirErrors.FORBID_GENERIC_FINALIZER, "generic finalizer ''{0}'' is not allowed", RENDER_NAME)
        map.put(CfirErrors.NON_ABSTRACT_CLASS_CANNOT_BE_SEALED, "non-abstract class cannot be modified by 'sealed'")
        map.put(CfirErrors.STATIC_VARIABLE_USE_GENERIC_PARAMETER, "static member cannot depend on generic parameter ''{0}''", RENDER_NAME)
        map.put(CfirErrors.CSTRUCT_CANNOT_IMPL_INTERFACES, "struct with @C cannot implement interfaces")
        map.put(CfirErrors.EXPORT_SAME_PRIVATE_DECL, "currently, it is not possible to export two private declarations with the same name")
        map.put(CfirErrors.FORBID_GENERIC_CONSTRUCTOR, "generic constructor ''{0}'' is not supported", RENDER_NAME)
        map.put(CfirErrors.GENERIC_IN_OPERATOR_OVERLOAD, "generic is not allowed in operator overload function")
        map.put(CfirErrors.ABSTRACT_CLASS_CAN_NOT_BE_INSTANTIATED, "abstract class ''{0}'' can not be instantiated", RENDER_NAME)
        map.put(CfirErrors.NUMERIC_CONVERT_MUST_BE_NUMERIC, "the expression for numeric type conversion must have a numeric type")
        map.put(CfirErrors.INVALID_COALESCING, "type of left operand does not support coalescing operation. coalescing is only valid for 'Option'")
        map.put(CfirErrors.INVALID_TUPLE_FIELD_CTYPE, "tuple member mustn't be struct with @C")
        map.put(CfirErrors.POINTER_UNKNOW_GENERIC_TYPE, "'CPointer' generic type cannot be inferred")
        map.put(
            CfirErrors.TUPLE_ELEMENT_CMP_NOT_BOOL,
            "the '==' operation between type '{0}' and type '{1}' is not evaluated to a Bool",
            RENDER_STRING,
            RENDER_STRING,
        )
        map.put(CfirErrors.INVALID_ENUM_MEMBER_ACCESS, "base of member access can not be enum variable")
        map.put(CfirErrors.PATTERN_CAN_NOT_BE_ASSIGNED, "the pattern isn't irrefutable pattern and it can not be initialized")
        map.put(CfirErrors.REDEFINITION_ENTRY, "multiple 'main's are found in source files")

        // ================================================================
        // ExtendExtra
        // ================================================================
        map.put(CfirErrors.EXTEND_FUNCTION_CANNOT_OVERRIDDEN, "cannot override {0} ''{1}'' in extend of supertype", RENDER_STRING, RENDER_NAME)
        map.put(CfirErrors.EXTEND_MEMBER_CANNOT_SHADOW, "extend member ''{0}'' is not allowed to shadow members of ''{1}''", RENDER_NAME, RENDER_NAME)
        map.put(CfirErrors.EXTEND_ILLEGAL_MEMBER, "illegal extend member, only functions, props, associated types are allowed")
        map.put(CfirErrors.EXTEND_CHECK_SEQUENCE_CANNOT_DECIDE, "unable to decide which extension happens first")
        map.put(CfirErrors.EXPORT_EXTEND_DEPEND_NON_EXPORT_EXTEND, "exported extension cannot indirectly export the functions ''{0}'' of the non-exported extension", RENDER_NAME_LIST)
        map.put(CfirErrors.EXTEND_A_JAVA_TYPE, "types annotated with '@Java' cannot be extended")
        map.put(CfirErrors.EXTEND_REF_TARGET_CANNOT_BE_JAVA_IMPL, "extend declaration ref target cannot be java impl")
        map.put(CfirErrors.TYPE_CANNOT_EXTEND_IMPORTED_INTERFACE, "{0} type ''{1}'' cannot extend imported interface", RENDER_STRING, RENDER_NAME)

        // ================================================================
        // Property
        // ================================================================
        map.put(CfirErrors.PROPERTY_MUST_HAVE_ACCESSORS, "property must have accessors")
        map.put(CfirErrors.IMMUTABLE_PROPERTY_WITH_SETTER, "immutable property cannot have setter")
        map.put(CfirErrors.PROPERTY_HAVE_SAME_DECLARATION_IN_INHERIT_MUT, "property ''{0}'' should have 'mut' modifier", RENDER_NAME)
        map.put(CfirErrors.PROPERTY_HAVE_SAME_DECLARATION_IN_INHERIT_IMMUT, "property ''{0}'' should be immutable", RENDER_NAME)
        map.put(CfirErrors.PROPERTY_MUST_IMPLEMENT_BOTH, "property must implement both getter/setter of interface property ''{0}''", RENDER_NAME)

        // ================================================================
        // ConstDeclaration
        // ================================================================
        map.put(CfirErrors.EXPECT_CONST, "expected 'const' {0}", RENDER_STRING)
        map.put(CfirErrors.CANNOT_DEFINE_VAR_IN_CONST_FUNCTION, "cannot define 'var' variable in 'const' function")
        map.put(CfirErrors.NO_CONST_INIT, "cannot define 'const' member function without 'const' constructor")
        map.put(CfirErrors.CLASS_CONST_INIT_WITH_VAR, "cannot define 'const' constructor with 'var' members in class")

        // ================================================================
        // AnnotationExtra
        // ================================================================
        map.put(CfirErrors.ANNOTATION_ARG_TARGET, "'@Annotation' can only have one named argument 'target'")
        map.put(CfirErrors.ANNOTATION_ARG_TARGET_ARRAY_LIT, "the argument of '@Annotation' should be array literal")
        map.put(CfirErrors.ANNOTATION_NON_PUBLIC, "'@Annotation' modifying non-'public' class is invisible at runtime")
        map.put(CfirErrors.ANNOTATION_CUSTOM_PLACE, "cannot use custom annotation")
        map.put(CfirErrors.ANNOTATION_ERROR_ARG_NUM, "''{0}'' should have {1} arg", RENDER_STRING, RENDER_STRING)
        map.put(CfirErrors.CANNOT_USE_ANNOTATION_JFFI, "cannot use annotation here")
        map.put(CfirErrors.ANNOTATION_NOT_APPLICABLE_JFFI, "'@{0}' not applicable to {1}", RENDER_STRING, RENDER_STRING)

        // ================================================================
        // Inout
        // ================================================================
        map.put(CfirErrors.INOUT_MODIFY_CSTRING_OR_ZEROSIZED, "the expression qualified by 'inout' cannot be of ''{0}''", RENDER_TYPE)
        map.put(CfirErrors.INOUT_MODIFY_NON_CTYPE, "the type of expression qualified by 'inout' must meet 'CType' constraint")
        map.put(CfirErrors.INOUT_MUST_BE_VAR_VARIABLE, "'inout' can only qualify variable defined with 'var'")
        map.put(CfirErrors.INOUT_MODIFY_HEAP_VARIABLE, "the variable qualified by 'inout' cannot be directly or indirectly derived from an instance of a 'class'")
        map.put(CfirErrors.INOUT_CAN_ONLY_USED_IN_CFUNC_CALLING, "'inout' can only be used in a 'CFunc' calling")
        map.put(CfirErrors.INOUT_MISMATCH, "mismatch 'inout' of function argument with type ''{0}''", RENDER_TYPE)
        map.put(CfirErrors.INVALID_INOUT_ARGUMENT, "'inout' argument must be a mutable l-value")
        map.put(CfirErrors.DUPLICATE_INOUT_ARGUMENT, "duplicate 'inout' qualifier on the same argument")

        // ================================================================
        // VArrayExtra
        // ================================================================
        map.put(CfirErrors.VARRAY_ARGS_NUMBER_MISMATCH, "'VArray' constructor accepts only one argument")
        map.put(CfirErrors.VARRAY_SUBSCRIPT_NUM, "'VArray' accepts exactly one subscript index with type of 'Int64'")
        map.put(CfirErrors.VARRAY_IN_CFUNC, "return type of CFunc cannot be 'VArray' type")
        map.put(CfirErrors.VARRAY_ARG_TYPE_WITH_REFTYPE, "''{0}'' directly or indirectly contains an unsupported type", RENDER_TYPE)

        // ================================================================
        // EffectsExtra
        // ================================================================
        map.put(CfirErrors.RESUMPTION_HANDLE_TYPE_ERROR, "the type of the resumption must extend 'effect.Resumption'")
        map.put(CfirErrors.RESUMPTION_INCORRECT_RETURN_TYPE, "the return type of the resumption (''{0}'') does not match the type of the try block (''{1}'')", RENDER_TYPE, RENDER_TYPE)
        map.put(CfirErrors.COMMAND_RESUMPTION_MISMATCH, "the parameter type of the resumption (''{0}'') does not match the result type of the command (''{1}'')", RENDER_TYPE, RENDER_TYPE)
        map.put(CfirErrors.RESUME_WRONG_RESUMPTION_TYPE, "resumptions must be of type 'core.Resumption<T>', but actual type is ''{0}''", RENDER_TYPE)
        map.put(CfirErrors.RETURN_IN_TRY_HANDLE_BLOCK, "Return statements are not allowed within try/handle blocks")
        map.put(CfirErrors.USELESS_COMMAND_TYPE, "useless command type")

        // ================================================================
        // Deprecated
        // ================================================================
        map.put(CfirErrors.DEPRECATED_ARGUMENTS_MUST_BE_LITERAL_CONST, "argument of @Deprecated is not string literal or boolean value. Variables not allowed")
        map.put(CfirErrors.DEPRECATED_ARGUMENT_DUPLICATION, "argument ''{0}'' of @Deprecated can not be duplicated", RENDER_STRING)
        map.put(CfirErrors.DEPRECATED_WRONG_ARGUMENT, "argument ''{0}'' of @Deprecated should be {1}", RENDER_STRING, RENDER_STRING)
        map.put(CfirErrors.DEPRECATED_EMPTY_STRING_ARGUMENT, "argument ''{0}'' of @Deprecated must not be empty string", RENDER_STRING)
        map.put(CfirErrors.DEPRECATED_UNKNOWN_ARGUMENT, "unknown argument ''{0}'' in @Deprecated", RENDER_STRING)
        map.put(CfirErrors.DEPRECATED_INVALID_TARGET, "{0} can not be target of @Deprecated", RENDER_STRING)
        map.put(CfirErrors.DEPRECATED_ERROR, "{0} ''{1}'' is deprecated{2}{3}", RENDER_STRING, RENDER_NAME, RENDER_STRING, RENDER_STRING)
        map.put(CfirErrors.DEPRECATED_WARNING, "{0} ''{1}'' is deprecated{2}{3}", RENDER_STRING, RENDER_NAME, RENDER_STRING, RENDER_STRING)
        map.put(CfirErrors.DEPRECATION_WEAKENING, "strictness of @Deprecated can not be weaken on inheritors")
        map.put(CfirErrors.DEPRECATION_OVERRIDE_ERROR, "overridden {0} ''{1}'' should be marked with @Deprecated", RENDER_STRING, RENDER_NAME)
        map.put(CfirErrors.DEPRECATION_OVERRIDE_WARNING, "overridden {0} ''{1}'' should be marked with @Deprecated", RENDER_STRING, RENDER_NAME)
        map.put(CfirErrors.DEPRECATION_REDEF_ERROR, "redefined {0} ''{1}'' should be marked with @Deprecated", RENDER_STRING, RENDER_NAME)
        map.put(CfirErrors.DEPRECATION_REDEF_WARNING, "redefined {0} ''{1}'' should be marked with @Deprecated", RENDER_STRING, RENDER_NAME)

        // ================================================================
        // CommonSpecific
        // ================================================================
        map.put(CfirErrors.MULTIPLE_COMMON_IMPLEMENTATIONS, "''common'' {0} has several specific implementations", CJMP_DIAGNOSTIC_ARGUMENT)
        map.put(CfirErrors.COMMON_DIRECT_EXTENSION_HAS_DUPLICATE_PRIVATE_MEMBERS, "declaration ''common'' extend ''{0}'' has a conflicting private {1} ''{2}''", CJMP_DIAGNOSTIC_ARGUMENT, CJMP_DIAGNOSTIC_ARGUMENT, RENDER_NAME)
        map.put(CfirErrors.COMMON_DIRECT_EXTENSION_HAS_COMMON_PRIVATE_MEMBERS, "''common'' and ''private'' modifier conflict on {0} ''{1}'' declaration", CJMP_DIAGNOSTIC_ARGUMENT, RENDER_NAME)
        map.put(CfirErrors.NOT_MATCHED, "''{0}'' {1} can not find ''{2}'' match", CJMP_DIAGNOSTIC_ARGUMENT, CJMP_DIAGNOSTIC_ARGUMENT, CJMP_DIAGNOSTIC_ARGUMENT)
        map.put(CfirErrors.SPECIFIC_VAR_NOT_MATCH_LET, "'specific' ''{0}'' can not match 'common' ''{1}''", CJMP_DIAGNOSTIC_ARGUMENT, CJMP_DIAGNOSTIC_ARGUMENT)
        map.put(CfirErrors.SPECIFIC_INIT_COMMON_PRIMARY_CONSTRUCTOR, "'specific' init can not be used to implement primary 'common' constructor")
        map.put(CfirErrors.SPECIFIC_HAS_DIFFERENT_KIND, "''specific'' decl kind({0}) is not equal to ''common''({1})", CJMP_DIAGNOSTIC_ARGUMENT, CJMP_DIAGNOSTIC_ARGUMENT)
        map.put(CfirErrors.GENERIC_MEMBER_TYPE_ARGUMENT_DIFFERENT, "type argument of function ''{0}'' is different in parent class or interfaces", RENDER_NAME)
        map.put(CfirErrors.SPECIFIC_PRIMARY_UNMATCHED_VAR_DECL, "parameter in 'specific' primary constructor must also be a member variable declaration if it's a member variable declaration in 'common' primary constructor")
        map.put(CfirErrors.COMMON_NON_EXHAUSTIVE_PLATFORM_EXHAUSTIVE_MISMATCH, "exhaustive 'common' {0} cannot be matched with non-exhaustive 'specific' {1}", CJMP_DIAGNOSTIC_ARGUMENT, CJMP_DIAGNOSTIC_ARGUMENT)
        map.put(CfirErrors.SPECIFIC_HAS_DIFFERENT_TYPE, "'specific' {0} type is not equal to 'common' type", CJMP_DIAGNOSTIC_ARGUMENT)
        map.put(CfirErrors.SPECIFIC_MEMBER_MUST_HAVE_IMPLEMENTATION, "the member {0} must have body in 'specific' {1}", CJMP_DIAGNOSTIC_ARGUMENT, CJMP_DIAGNOSTIC_ARGUMENT)
        map.put(CfirErrors.SPECIFIC_HAS_DIFFERENT_MODIFIER, "''specific'' {0} modifier is not match ''common'' modifier", CJMP_DIAGNOSTIC_ARGUMENT)
        map.put(CfirErrors.SPECIFIC_HAS_DIFFERENT_ANNOTATION, "'specific' {0} annotation is not match 'common' annotation", CJMP_DIAGNOSTIC_ARGUMENT)
        map.put(CfirErrors.SPECIFIC_HAS_DEPRECATED_ANNOTATION, "''{0}'' annotation is not allowed on specific {1} ''{2}''", RENDER_NAME, CJMP_DIAGNOSTIC_ARGUMENT, RENDER_NAME)
        map.put(CfirErrors.CJMP_PARAMETER_DEFAULT_VALUE_BOTH_SIDES, "parameter default value should be on either 'common' or 'specific' side, not both")
        map.put(CfirErrors.SPECIFIC_HAS_DIFFERENT_PARAMETER, "'specific' function parameter is not match 'common' parameter")
        map.put(CfirErrors.SPECIFIC_HAS_DIFFERENT_SUPER_TYPE, "'specific' {0} super types is not match 'common' super types", CJMP_DIAGNOSTIC_ARGUMENT)
        map.put(CfirErrors.SPECIFIC_HAS_DUPLICATE_EXTENSIONS, "declaration ''specific'' extend ''{0}'' has a conflicting extension", CJMP_DIAGNOSTIC_ARGUMENT)
        map.put(CfirErrors.COMMON_PACKAGE_HAS_MAIN, "main function cannot be used in common package part")
        map.put(CfirErrors.COMMON_STATIC_LET_CANT_BE_INITIALIZED_IN_STATIC_INIT, "'common' static let ''{0}'' can not be initialized in static init", RENDER_NAME)
        map.put(CfirErrors.COMMON_ASSIGN_TO_COMMON_IMMUTABLE_IN_CTOR, "cannot assign to immutable variable ''{0}''", RENDER_NAME)
        map.put(CfirErrors.CJMP_ABSTRACT_CLASS_MEMBER_HAS_NO_EXPLICIT_MODIFIER, "''{0}'' abstract class {1} must have explicit ''{2}'' or 'abstract' modifier", CJMP_DIAGNOSTIC_ARGUMENT, CJMP_DIAGNOSTIC_ARGUMENT, CJMP_DIAGNOSTIC_ARGUMENT)
        map.put(CfirErrors.EXPLICITLY_ABSTRACT_CAN_NOT_HAVE_BODY, "abstract {0} can not have body", CJMP_DIAGNOSTIC_ARGUMENT)
        map.put(CfirErrors.OPEN_ABSTRACT_SPECIFIC_CAN_NOT_REPLACE_OPEN_COMMON, "open common {0} can not be overridden with abstract specific {1}", CJMP_DIAGNOSTIC_ARGUMENT, CJMP_DIAGNOSTIC_ARGUMENT)
        map.put(CfirErrors.CJMP_NON_SPECIFIC_ABSTRACT_MEMBER_IN_SPECIFIC_CLASS, "specific abstract class ''{0}'' cannot have non-specific abstract {1}", RENDER_NAME, CJMP_DIAGNOSTIC_ARGUMENT)
        map.put(CfirErrors.COMMON_GENERIC_FROZEN_NOT_SUPPORTED, "common/specific declaration {0} with generics cannot be @Frozen", CJMP_DIAGNOSTIC_ARGUMENT)
        map.put(CfirErrors.COMMON_SPECIFIC_ANNOTATION_NOT_ALLOWED, "annotation ''{0}'' is not allowed on a common/specific declaration", RENDER_NAME)
        map.put(
            CfirErrors.CJMP_COMMON_CJO_FORMAT_VERSION,
            "common CJO for package ''{0}'' has unsupported format version ''{1}''; supported major is {2} with minor versions through {3}",
            RENDER_STRING,
            RENDER_STRING,
            RENDER_STRING,
            RENDER_STRING,
        )
        map.put(
            CfirErrors.CJMP_COMMON_CJO_PACKAGE_MISMATCH,
            "common CJO package ''{1}'' does not match requested package ''{0}''",
            RENDER_STRING,
            RENDER_STRING,
        )
        map.put(
            CfirErrors.CJMP_COMMON_CJO_FEATURES_NOT_SUBSET,
            "features in common CJO file ''{1}'' for package ''{0}'' are not a subset of the specific feature set: {2}",
            RENDER_STRING,
            RENDER_STRING,
            RENDER_STRING_LIST,
        )
        map.put(
            CfirErrors.CJMP_COMMON_CJO_OPTIONS_MISSING,
            "common CJO for package ''{0}'' has no serialized compiler options; it may have been produced by an older compiler",
            RENDER_STRING,
        )
        map.put(
            CfirErrors.CJMP_COMMON_CJO_DEBUG_MISMATCH,
            "common CJO for package ''{0}'' uses debug mode {1}, but the current compilation uses {2}",
            RENDER_STRING,
            RENDER_STRING,
            RENDER_STRING,
        )
        map.put(
            CfirErrors.CJMP_COMMON_CJO_OPT_LEVEL_MISMATCH,
            "common CJO for package ''{0}'' uses optimization level {1}, but the current compilation uses {2}",
            RENDER_STRING,
            RENDER_STRING,
            RENDER_STRING,
        )
        map.put(
            CfirErrors.CJMP_COMMON_CJO_INPUT_FILE_INVALID,
            "explicit common CJO input for package ''{0}'' is unavailable: {1}",
            RENDER_STRING,
            RENDER_STRING,
        )
        // ================================================================
        // JavaInterop
        // ================================================================
        map.put(CfirErrors.JAVA_INCORRECT_USE_BETWEEN_TYPES, "type annotated with '@Java[\"ext\"]' can only be used within the declaration which has '@Java[\"ext\"]' annotation")
        map.put(CfirErrors.JAVA_NON_JTYPE, "{0} type in {1} ''{2}'' with '@Java' must meet JType constraint", RENDER_STRING, RENDER_STRING, RENDER_NAME)
        map.put(CfirErrors.JAVA_INVALID_UNIT, "{0} type in {1} ''{2}'' with '@Java' can not be 'Unit'", RENDER_STRING, RENDER_STRING, RENDER_NAME)
        map.put(CfirErrors.JAVA_APP_INHERIT_EXT, "only types annotated with '@Java[\"ext\"]' can {0} from a type annotated with '@Java[\"ext\"]'", RENDER_STRING)
        map.put(CfirErrors.JAVA_UNSUPPORTED_DECL, "{0} is not supported in {1} ''{2}'' annotated with '@Java'", RENDER_STRING, RENDER_STRING, RENDER_NAME)
        map.put(CfirErrors.MISSING_JAVA_INTEROP_ANNOTATION, "{0} ''{1}'' should have '@Java' annotation", RENDER_STRING, RENDER_NAME)
        map.put(CfirErrors.SHADOW_CANNOT_IN_TYPE_ARGS, "''{0}'' is not allowed to be used here as type argument, because it shadows field ''{1}'' with its super type ''{2}''", RENDER_NAME, RENDER_NAME, RENDER_TYPE)
        map.put(CfirErrors.UNSUPPORTED_TYPE_ARGUMENT_IN_JAVA_INTEROP, "type argument in java interoperation should meet 'JType' constraint")
        map.put(CfirErrors.STATIC_MEMBER_IN_INTERFACE_MUST_HAS_BODY, "static functions in '@Java'-annotated interfaces must have a body")
        map.put(CfirErrors.DEFINE_JAVA_ANNOTATION, "types annotated with '@Java' cannot be annotated with '@Annotation' together")
        map.put(CfirErrors.INVALID_USE_OF_JAVA_ANNOTATION, "imported Java annotations can only be used with types annotated with '@Java'")
        map.put(CfirErrors.INVALID_USE_OF_ANNOTATION_JFFI, "only imported Java annotations can be used with types annotated with '@Java'")
        map.put(CfirErrors.VARIABLE_OF_JAVA_TYPE, "{0} can not store objects of java interoperability type ''{1}''", RENDER_STRING, RENDER_TYPE)
        map.put(CfirErrors.GENERIC_PARAMETER_OF_JAVA_TYPE, "Can not instantiate generic ''{0}'' with java interoperability type ''{1}''", RENDER_NAME, RENDER_TYPE)
        map.put(CfirErrors.JAVA_INTEROP_NOT_SUPPORTED, "Java interoperability feature ''{0}'' is not yet supported", RENDER_STRING)

        // ================================================================
        // JavaMirror
        // ================================================================
        map.put(CfirErrors.JAVA_MIRROR_CTOR_ARG_MUST_BE_JAVA_MIRROR, "argument type of java-mirrored constructor must be of @JavaMirror type")
        map.put(CfirErrors.JAVA_MIRROR_METHOD_ARG_MUST_BE_JAVA_MIRROR, "argument type of java-mirrored function must be of @JavaMirror type")
        map.put(CfirErrors.JAVA_MIRROR_METHOD_RET_UNSUPPORTED, "return type ''{0}'' of function inside {1} class is not supported", RENDER_TYPE, RENDER_STRING)
        map.put(CfirErrors.JAVA_MIRROR_PROP_MUST_BE_JAVA_MIRROR, "property of java-mirrored declaration must be of @JavaMirror type")
        map.put(CfirErrors.JAVA_MIRROR_SUBTYPE_MUST_BE_ANNOTATED, "super declaration ''{0}'' is inheritable only for declaration annotated with @JavaMirror or @JavaImpl", RENDER_NAME)
        map.put(CfirErrors.JAVA_MIRROR_CANNOT_INHERIT_PURE_CANGJIE_TYPE, "@JavaMirror-annotated declaration cannot inherit pure cangjie type")
        map.put(CfirErrors.JAVA_IMPL_CANNOT_INHERIT_PURE_CANGJIE_TYPE, "@JavaImpl-annotated declaration cannot inherit pure cangjie type")
        map.put(CfirErrors.JAVA_MIRROR_SUBTYPE_ANNO_MUST_INHERIT_MIRROR, "@JavaImpl-annotated declaration must inherit @JavaMirror-annotated declaration")
        map.put(CfirErrors.JAVA_MIRROR_CANNOT_BE_EXTENDED_WITH_INTERFACE, "@JavaMirror class cannot be extended with interface")
        map.put(CfirErrors.JAVA_IMPL_CANNOT_BE_EXTENDED_WITH_INTERFACE, "@JavaImpl class cannot be extended with interface")
        map.put(CfirErrors.JAVA_IMPL_REDEFINITION, "redefinition of java declaration ''{0}''", RENDER_NAME)
        map.put(CfirErrors.JAVA_MIRROR_INTEROPLIB_MUST_BE_IMPORTED, "interoplib.interop must be imported to use java interoperability")
        map.put(CfirErrors.JAVA_HAS_DEFAULT_ANNOTATION_ARGS, "'@JavaHasDefault' can't have arguments")
        map.put(CfirErrors.JAVA_HAS_DEFAULT_ANNOTATION_IS_IN_WRONG_PLACE, "'@JavaHasDefault' can be used only on @JavaMirror interface methods.")
        map.put(CfirErrors.JAVA_HAS_DEFAULT_CONFLICT_WITH_STATIC, "Illegal combination of '@JavaHasDefault' annotation and 'static' modifier.")

        // ================================================================
        // CJMapping
        // ================================================================
        map.put(CfirErrors.CJMAPPING_STRUCT_GENERIC_NOT_SUPPORTED, "cangjie mirror struct type generic {0} is not supported", RENDER_STRING)
        map.put(CfirErrors.CJMAPPING_STRUCT_INHERITANCE_INTERFACE_NOT_SUPPORTED, "cangjie mirror struct type inheritance interface is not supported")
        map.put(CfirErrors.CJMAPPING_DECL_NOT_SUPPORTED, "cangjie mirror decl type is not supported for {0}", RENDER_STRING)
        map.put(CfirErrors.CJMAPPING_METHOD_ARG_NOT_SUPPORTED, "argument type of cangjie mirror decl type member function is not supported")
        map.put(CfirErrors.CJMAPPING_METHOD_RET_UNSUPPORTED, "return type ''{0}'' of function inside {1} type is not supported", RENDER_TYPE, RENDER_STRING)
        map.put(CfirErrors.CJ_MAPPING_GENERIC_METHOD_NOT_GET_INSTANCE_CONFIG, "Instance configuration ''{0}'' has incorrect format.", RENDER_STRING)

        // ================================================================
        // ObjCInterop
        // ================================================================
        map.put(CfirErrors.OBJC_INTEROP_CTOR_PARAM_MUST_BE_OBJC_COMPATIBLE, "param type of {0} constructor must be Objective-C compatible", RENDER_STRING)
        map.put(CfirErrors.OBJC_INTEROP_METHOD_PARAM_MUST_BE_OBJC_COMPATIBLE, "param type of {0} method must be Objective-C compatible", RENDER_STRING)
        map.put(CfirErrors.OBJC_INTEROP_METHOD_RET_MUST_BE_OBJC_COMPATIBLE, "return type of {0} method must be Objective-C compatible", RENDER_STRING)
        map.put(CfirErrors.OBJC_INTEROP_PROP_MUST_BE_OBJC_COMPATIBLE, "{0} property type must be Objective-C compatible", RENDER_STRING)
        map.put(CfirErrors.OBJC_INTEROP_FIELD_MUST_BE_OBJC_COMPATIBLE, "{0} field type must be Objective-C compatible", RENDER_STRING)
        map.put(CfirErrors.OBJC_MIRROR_DECL_CANNOT_INHERIT, "Objective-C mirror cannot inherit other supertypes")
        map.put(CfirErrors.OBJC_MIRROR_SUBTYPE_CANNOT_MULTIPLE_INHERIT, "Objective-C mirror subtype cannot inherit multiple types (only 1 interface or 1 class is allowed)")
        map.put(CfirErrors.OBJC_MIRROR_SUBTYPE_MUST_BE_ANNOTATED, "Objective-C mirror subtype must be annotated with @ObjCMirror or @ObjCImpl")
        map.put(CfirErrors.OBJC_MIRROR_SUBTYPE_MUST_INHERIT_MIRROR, "@ObjCImpl declaration must inherit @ObjCMirror")
        map.put(CfirErrors.OBJC_MIRROR_MUST_INHERIT_MIRROR, "@ObjCMirror declaration cannot inherit not @ObjCMirror declarations")
        map.put(CfirErrors.OBJC_MIRROR_INTEROPLIB_MUST_BE_IMPORTED, "interoplib.objc must be imported to use Objective-C interoperability")
        map.put(CfirErrors.OBJC_INTEROP_NOT_SUPPORTED, "Objective-C interoperability feature ''{0}'' is not yet supported", RENDER_STRING)
        map.put(CfirErrors.OBJC_POINTER_ARGUMENT_MUST_BE_OBJC_COMPATIBLE, "ObjCPointer can only be used with Objective-C compatible types")
        map.put(CfirErrors.OBJC_INTEROP_TOPLEVEL_PARAM_MUST_BE_OBJC_COMPATIBLE, "param type of Objective-C mirror top-level function ''{0}'' must be Objective-C compatible", RENDER_STRING)
        map.put(CfirErrors.OBJC_INTEROP_TOPLEVEL_RET_MUST_BE_OBJC_COMPATIBLE, "return type of Objective-C mirror top-level function ''{0}'' must be Objective-C compatible", RENDER_STRING)
        map.put(CfirErrors.OBJC_METHOD_MUST_HAVE_FOREIGN_NAME, "{0} declaration method ''{1}'' with more than one parameter must have @ForeignName annotation", RENDER_STRING, RENDER_NAME)
        map.put(CfirErrors.OBJC_CTOR_MUST_HAVE_FOREIGN_NAME, "{0} declaration constructor with more than one parameter must have @ForeignName annotation", RENDER_STRING)
        map.put(CfirErrors.OBJC_FUNC_ARGUMENT_MUST_BE_OBJC_COMPATIBLE, "{0} can only be used with function type over Objective-C compatible types", RENDER_STRING)
        map.put(CfirErrors.OBJC_FUNC_CALL_PROPERTY_CAN_ONLY_BE_CALLED, "{0} property 'call' can only be called directly, no other operations are permitted", RENDER_STRING)
        map.put(CfirErrors.OBJC_IMPL_MUST_HAVE_OBJC_MIRROR_SUPER_CLASS, "@ObjCImpl class must have @ObjCMirror super class")
        map.put(CfirErrors.OBJC_SETTER_NAME_ON_IMMUTABLE_PROP, "@ForeignSetterName cannot be specified on immutable property")

        // ================================================================
        // ObjCCJMapping
        // ================================================================
        map.put(CfirErrors.OBJC_CJMAPPING_INHERITANCE_INTERFACE_NOT_SUPPORTED, "cangjie mirror decl type inheritance interface is not supported")
        map.put(CfirErrors.OBJC_CJMAPPING_GENERIC_NOT_SUPPORTED, "cangjie mirror decl type generic {0} is not supported", RENDER_STRING)

        // ================================================================
        // ForeignName
        // ================================================================
        map.put(CfirErrors.FOREIGN_NAME_APPEARED_IN_CHILD, "@{0} could not appear on overridden declaration", RENDER_NAME)
        map.put(CfirErrors.FOREIGN_NAME_CONFLICTING_ANNOTATION, "Declaration ''{0}'' has a conflicting @{1} annotation", RENDER_NAME, RENDER_NAME)
        map.put(CfirErrors.FOREIGN_NAME_CONFLICTING_DERIVED_ANNOTATION, "Declaration ''{0}'' has a conflicting derived @{1} ''{2}''", RENDER_NAME, RENDER_NAME, RENDER_NAME)

        // ================================================================
        // Macro
        // ================================================================
        map.put(CfirErrors.MACRO_NOT_EXPANDED, "macro ''{0}'' was not expanded", RENDER_STRING)
        map.put(CfirErrors.EXPAND_MACRO_REDEFINITION, "redefinition of macro ''{0}''", RENDER_STRING)
        map.put(CfirErrors.MACRO_EXPANSION_FAILED, "macro ''{0}'' expansion failed: {1}", RENDER_STRING, RENDER_STRING)
        map.put(CfirErrors.MACRO_EXPECT_DECLARATION, "expected declaration, but found other node")
        map.put(CfirErrors.MACRO_DIAG_REPORT_ERROR, "{0}{1}", RENDER_STRING, RENDER_STRING)
        map.put(CfirErrors.MACRO_DIAG_REPORT_WARNING, "{0}", RENDER_STRING, RENDER_STRING)
        map.put(CfirErrors.MACRO_UNDEFINED_PACKAGE, "macro package ''{0}'' is undefined: {1}", RENDER_STRING, RENDER_STRING)
        map.put(CfirErrors.MACRO_UNDECLARED_IDENTIFIER, "macro identifier ''{0}'' is undeclared: {1}", RENDER_NAME, RENDER_STRING)
        map.put(CfirErrors.MACRO_EXPECT_MACRO_DEFINITION, "expected macro definition for ''{0}'': {1}", RENDER_STRING, RENDER_STRING)
        map.put(CfirErrors.MACRO_ARTIFACT_UNAVAILABLE, "macro package ''{0}'' needs compiled artifacts: {1}", RENDER_STRING, RENDER_STRING)
        map.put(CfirErrors.MACRO_SEMANTICS_INCOMPLETE, "semantic lookup depends on macro ''{0}'': {1}", RENDER_STRING, RENDER_STRING)
        map.put(CfirErrors.MACRO_DEPENDENCY_COMPILE_FAILED, "macro dependency ''{0}'' failed to compile: {1} {2}", RENDER_STRING, RENDER_STRING, RENDER_STRING)
        map.put(CfirErrors.MACRO_AMBIGUOUS_MATCH, "macro ''{0}'' is ambiguous among: {1}", RENDER_STRING, COLLECTION(RENDER_NULLABLE_FQNAME))
        map.put(CfirErrors.MACRO_CANNOT_FIND_DEPENDENCY_BCHIR, "cannot find BCHIR for macro dependency ''{0}'' at ''{1}''", RENDER_STRING, RENDER_STRING)
        map.put(CfirErrors.MACRO_EXPECT_PLAIN_MACRO, "macro ''{0}'' must be a plain macro: {1}", RENDER_STRING, RENDER_STRING)
        map.put(CfirErrors.MACRO_EXPECT_ATTRIBUTED_MACRO, "macro ''{0}'' must be an attributed macro: {1}", RENDER_STRING, RENDER_STRING)
        map.put(CfirErrors.MACRO_EXPAND_ATEXCL, "macro ''{0}'' cannot be expanded with @!: {1}", RENDER_STRING, RENDER_STRING)
        map.put(CfirErrors.MACRO_INVALID_ATTR_TOKENS, "macro ''{0}'' received invalid attribute tokens: {1}", RENDER_STRING, RENDER_STRING)
        map.put(CfirErrors.MACRO_INVALID_INPUT_TOKENS, "macro ''{0}'' received invalid input tokens: {1}", RENDER_STRING, RENDER_STRING)
        map.put(CfirErrors.MACRO_INVALID_ESCAPE, "macro ''{0}'' has invalid escape: {1}", RENDER_STRING, RENDER_STRING)
        map.put(CfirErrors.MACRO_SAME_PACKAGE_DEF_CALL, "macro ''{0}'' cannot be called in its defining package ''{1}''", RENDER_STRING, RENDER_NULLABLE_FQNAME)
        map.put(CfirErrors.MACRO_ALIAS_CONFLICT, "macro alias ''{0}'' conflicts among: {1}", RENDER_NAME, COLLECTION(RENDER_NULLABLE_FQNAME))
        map.put(CfirErrors.MACRO_EXECUTOR_UNAVAILABLE, "macro executor is unavailable: {0}", RENDER_STRING)
        map.put(CfirErrors.MACRO_CANNOT_OPEN_LIB, "cannot open macro library ''{0}'': {1}", RENDER_STRING, RENDER_STRING)
        map.put(CfirErrors.MACRO_CANNOT_FIND_METHOD, "cannot find method for macro ''{0}'': {1}", RENDER_STRING, RENDER_STRING)
        map.put(CfirErrors.MACRO_EVALUATE_FAILED, "macro ''{0}'' evaluation failed: {1}", RENDER_STRING, RENDER_STRING)
        map.put(CfirErrors.MACRO_EXPAND_FAILED, "macro ''{0}'' expansion failed: {1}", RENDER_STRING, RENDER_STRING)
        map.put(CfirErrors.MACRO_EXPAND_CODE_SHOULD_NOT_HAVE_MACROCALL, "expanded code of macro ''{0}'' must not contain macro calls: {1}", RENDER_STRING, RENDER_STRING)
        map.put(CfirErrors.MACRO_CALL_SAVE_FILE_FAILED, "macro ''{0}'' call save file failed: {1}", RENDER_STRING, RENDER_STRING)
        map.put(CfirErrors.MACRO_EXECUTOR_PROTOCOL_ERROR, "macro executor protocol error: {0}", RENDER_STRING)
        map.put(CfirErrors.MACRO_EXECUTOR_SERVER_DISCONNECTED, "macro executor server disconnected: {0}", RENDER_STRING)
        map.put(CfirErrors.MACRO_EXECUTOR_TIMEOUT, "macro executor timeout: {0}", RENDER_STRING)
        map.put(CfirErrors.MACRO_EXECUTOR_SERVER_CRASH, "macro executor server crashed: {0}", RENDER_STRING)
        map.put(CfirErrors.MACRO_REEVALUATION_FAILED, "macro ''{0}'' reevaluation failed: {1}", RENDER_STRING, RENDER_STRING)
        map.put(CfirErrors.MACRO_UNRESOLVED, "macro ''{0}'' is unresolved", RENDER_NAME)
        map.put(CfirErrors.MACRO_CYCLE, "macro ''{0}'' expansion cycle detected: {1}", RENDER_STRING, RENDER_STRING_LIST)

        // ================================================================
        // IfAvailable
        // ================================================================
        map.put(CfirErrors.IFAVAILABLE_ARG_NO_NAME, "the first argument of @IfAvailable expression must have a name")
        map.put(CfirErrors.IFAVAILABLE_ARG_NOT_LITERAL, "the first argument of @IfAvailable expression must be a literal expression")
        map.put(CfirErrors.IFAVAILABLE_UNKNOWN_ARG_NAME, "unknown parameter name ''{0}''", RENDER_STRING)
        map.put(CfirErrors.IFAVAILABLE_LEVEL_LIMIT, "'@IfAvailable' feature is not available in device where the APILevel is less than 19 due to missing capability in ROM")

        // ================================================================
        // APILevel
        // ================================================================
        map.put(CfirErrors.APILEVEL_MULTI_ANNO, "annotate more than one '@!APILevel'")
        map.put(CfirErrors.APILEVEL_MISSING_ARG, "annotation missing named argument ''{0}'' or unable to read as numerical value", RENDER_NAME)
        map.put(CfirErrors.ONLY_LITERAL_SUPPORT, "only {0} literal values are supported for now", RENDER_STRING)
        map.put(CfirErrors.APILEVEL_REF_HIGHER, "cannot reference ''{0}''(level: {1}) which higher than level of the current scope(level: {2})", RENDER_NAME, TO_STRING, TO_STRING)
        map.put(CfirErrors.APILEVEL_SYSCAP_WARNING, "inappropriate syscap ''{0}''", RENDER_NAME)
        map.put(CfirErrors.APILEVEL_SYSCAP_ERROR, "inappropriate syscap ''{0}''", RENDER_NAME)
        map.put(CfirErrors.APILEVEL_MULTI_DIFF_SYSCAP, "declaration mark with different syscap")

        // ================================================================
        // Hide
        // ================================================================
        map.put(CfirErrors.HIDE_MULTI_ANNOTATION, "cannot be annotated with '@!Hide' more than once")
        map.put(CfirErrors.HIDE_AT_FUNC_PARAM, "function parameter cannot be annotated with '@!Hide'")
        map.put(CfirErrors.HIDE_MISSING_HIDE, "should be marked with '@!Hide' to be hidden")
        map.put(CfirErrors.HIDE_COMPILE_TIME_INVISIBLE, "'Hide' annotation must be visible at compile time")
        map.put(CfirErrors.HIDE_DIFF_PARAM, "the parameter 'isChecked' of '@!Hide' is {0}", RENDER_STRING)
        map.put(CfirErrors.HIDE_MUST_AT_END, "annotation ''{0}'' must be placed below all macros and annotations", RENDER_STRING)

        // ================================================================
        // Unused
        // ================================================================
        map.put(CfirErrors.UNUSED_IMPORT, "unused import ''{0}''", RENDER_NULLABLE_FQNAME)
        map.put(CfirErrors.UNUSED_EXPRESSION, "unused expression")
        map.put(CfirErrors.UNUSED_VARIABLE, "unused variable")
        map.put(CfirErrors.UNUSED_FUNCTION, "unused function")
        map.put(CfirErrors.TYPEALIAS_UNUSED_TYPE_PARAMETERS, "type arg(s) {0} are not used", RENDER_STRING)
        map.put(CfirErrors.TYPEALIAS_CYCLE, "type cycle detected: ''{0}''", RENDER_STRING)
        // 对齐 C++ DiagnosticSema.def:39 `"'%s' type '%s' refers to '%s' type '%s'"`
        map.put(
            CfirErrors.TYPEALIAS_EXTERNAL_REFER_INTERNAL,
            "''{0}'' type ''{1}'' refers to ''{2}'' type ''{3}''",
            VISIBILITY, RENDER_NAME, VISIBILITY, RENDER_NAME,
        )

        // ================================================================
        // Mock
        // ================================================================
        map.put(CfirErrors.MOCK_DISABLED, "mocking features are disabled, you can enable them by passing {0} compilation option explicitly, or using default mode", RENDER_STRING)
        map.put(CfirErrors.MOCK_NOT_IN_TEST_MODE, "mocking features can be used only in the test mode, please pass {0} compilation option to compile the package in the test mode", RENDER_STRING)
        map.put(CfirErrors.MOCK_UNSUPPORTED_TYPE, "only mocking of classes or interfaces is supported")
        map.put(CfirErrors.MOCK_WRONG_STATIC_DECL, "static/top-level declaration to mock shouldn't be private, local, constant or constructor")
        map.put(CfirErrors.MOCK_DOESNT_SUPPORT_MOCKING, "''{0}'' doesn''t support mocking, please be sure that its package ''{1}'' is mock-compatible (was compiled with {2} compilation option)", RENDER_NAME, RENDER_NULLABLE_FQNAME, RENDER_STRING)
        map.put(CfirErrors.MOCK_FROZEN_UNSUPPORTED, "mocking of frozen declarations (marked with @Frozen annotation) are not supported")
        map.put(CfirErrors.MOCK_FROZEN_REQUIRED, "generic wrapper function ''{0}'' for createMock/createSpy calls should be marked with @Frozen annotation", RENDER_NAME)

    }
}
