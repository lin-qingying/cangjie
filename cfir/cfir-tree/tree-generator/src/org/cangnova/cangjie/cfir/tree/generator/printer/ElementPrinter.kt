package org.cangnova.cangjie.cfir.tree.generator.printer

import org.cangnova.cangjie.cfir.tree.generator.CfirTree
import org.cangnova.cangjie.cfir.tree.generator.cfirImplementationDetailType
import org.cangnova.cangjie.cfir.tree.generator.cfirRendererType
import org.cangnova.cangjie.cfir.tree.generator.cfirTransformerType
import org.cangnova.cangjie.cfir.tree.generator.cfirVisitorType
import org.cangnova.cangjie.cfir.tree.generator.cfirVisitorVoidType
import org.cangnova.cangjie.cfir.tree.generator.model.Element
import org.cangnova.cangjie.cfir.tree.generator.model.Field
import org.cangnova.cangjie.cfir.tree.generator.model.ListField
import org.cangnova.cangjie.cfir.tree.generator.util.replaceFunctionDeclaration
import org.cangnova.cangjie.generators.tree.AbstractElementPrinter
import org.cangnova.cangjie.generators.tree.AbstractFieldPrinter
import org.cangnova.cangjie.generators.tree.ImplementationKind
import org.cangnova.cangjie.generators.tree.StandardTypes
import org.cangnova.cangjie.generators.tree.TypeRefWithNullability
import org.cangnova.cangjie.generators.tree.TypeVariable
import org.cangnova.cangjie.generators.tree.printer.FunctionParameter
import org.cangnova.cangjie.generators.tree.printer.ImportCollectingPrinter
import org.cangnova.cangjie.generators.tree.printer.printAcceptChildrenMethod
import org.cangnova.cangjie.generators.tree.printer.printAcceptChildrenVoidMethod
import org.cangnova.cangjie.generators.tree.printer.printAcceptMethod
import org.cangnova.cangjie.generators.tree.printer.printAcceptVoidMethod
import org.cangnova.cangjie.generators.tree.printer.printFunctionDeclaration
import org.cangnova.cangjie.generators.tree.printer.printTransformChildrenMethod
import org.cangnova.cangjie.generators.tree.printer.printTransformMethod
import org.cangnova.cangjie.generators.tree.withArgs
import org.cangnova.cangjie.utils.withIndent

/**
 * source 字段 replace 方法不沿父字段强制 override 的元素集合。
 */
private val elementsWithReplaceSource = emptySet<Element>()

/**
 * CFIR 元素接口/抽象类源码打印器。
 */
internal class ElementPrinter(printer: ImportCollectingPrinter) : AbstractElementPrinter<Element, Field>(printer) {
    /**
     * 创建元素字段打印器。
     */
    override fun makeFieldPrinter(printer: ImportCollectingPrinter): AbstractFieldPrinter<Field> =
        /**
         * 元素接口字段使用通用字段打印逻辑。
         */
        object : AbstractFieldPrinter<Field>(printer) {}

    /**
     * 打印 CFIR 元素额外的 visitor、transform、replace 方法。
     */
    override fun ImportCollectingPrinter.printAdditionalMethods(element: Element) {
        val kind = element.kind ?: error("Expected non-null element kind")
        with(element) {
            if (patternTreeRootFieldName != null) {
                println()
                val abstractModifier = if (kind == ImplementationKind.Interface || kind == ImplementationKind.SealedInterface) "" else "abstract "
                println("${abstractModifier}override fun patternTreeRoot(): org.cangnova.cangjie.cfir.CfirElement")
                println("${abstractModifier}override fun validatePatternTreeRoot(newPatternTreeRoot: org.cangnova.cangjie.cfir.CfirElement)")
                println("${abstractModifier}override fun replacePatternTreeRoot(newPatternTreeRoot: org.cangnova.cangjie.cfir.CfirElement)")
            }

            val treeName = "CFIR"
            println()
            println("/** 访问本节点拥有的完整来源子图；独立于 ordinary visitor 的语法子树。 */")
            println("@", cfirImplementationDetailType.render())
            val resultParameter = TypeVariable("R")
            val dataParameter = TypeVariable("D")
            printFunctionDeclaration(
                name = "acceptSourceChildren",
                parameters =
                    listOf(
                        FunctionParameter("visitor", cfirVisitorType.withArgs(resultParameter, dataParameter)),
                        FunctionParameter("data", dataParameter),
                    ),
                returnType = StandardTypes.unit,
                typeParameters = listOf(resultParameter, dataParameter),
                override = !isRootElement,
                allParametersOnSeparateLines = true,
            )
            println(" {")
            withIndent {
                for (field in allFields) {
                    val traversal = field.sourceTraversalKind ?: if (field.isChild && field.containsElement)
                        Field.SourceTraversalKind.ELEMENT else null
                    val access = if (field.typeRef.nullable) "?." else "."
                    when (traversal) {
                        Field.SourceTraversalKind.ELEMENT -> if (field is ListField) {
                            println(field.name, access, "forEach { it.accept(visitor, data) }")
                        } else {
                            println(field.name, access, "accept(visitor, data)")
                        }
                        Field.SourceTraversalKind.MAP_VALUES -> println(field.name, access, "values.forEach { it.accept(visitor, data) }")
                        Field.SourceTraversalKind.ARGUMENT_VIEW -> println(field.name, access, "acceptSourceChildren(visitor, data)")
                        null -> {}
                    }
                }
            }
            println("}")
            if (isRootElement) {
                println()
                println("@", cfirImplementationDetailType.render())
                println("fun acceptSourceChildren(visitor: ", cfirVisitorVoidType.render(), ") = acceptSourceChildren(visitor, null)")
            }
            printAcceptMethod(element, cfirVisitorType, hasImplementation = true, treeName = treeName)
            printTransformMethod(
                element = element,
                transformerClass = cfirTransformerType,
                implementation = "transformer.transform${element.name}(this, data)",
                returnType = TypeVariable("E", listOf(CfirTree.rootElement)),
                treeName = treeName,
            )

            fun Field.replaceDeclaration(
                override: Boolean,
                overriddenType: TypeRefWithNullability? = null,
                forceNullable: Boolean = false,
            ) {
                println()
                if (name == "source") {
                    println("@", cfirImplementationDetailType.render())
                }
                replaceFunctionDeclaration(this, override, kind, overriddenType, forceNullable)
                println()
            }

            allFields.filter { it.withReplace }.forEach { field ->
                val clazz = field.typeRef.copy(nullable = false)
                val clazzRender = clazz.render()
                val overriddenClasses = field.overriddenFields
                    .map { it.typeRef.copy(nullable = false) }
                    .distinctBy { it.render() }

                val override = (field.replaceOverride || overriddenClasses.any { it.render() == clazzRender }) && !(field.name == "source" && element in elementsWithReplaceSource)
                field.replaceDeclaration(override, forceNullable = field.receiveNullableTypeInReplace)

                for (overriddenClass in overriddenClasses.filter { it.render() != clazzRender }) {
                    field.replaceDeclaration(true, overriddenType = overriddenClass)
                }
            }

            for (field in allFields) {
                if (!field.withTransform) continue
                println()
                transformFunctionDeclaration(
                    field = field,
                    returnType = element.withSelfArgs(),
                    override = field.overriddenFields.any { it.withTransform },
                    implementationKind = kind,
                )
                println()
            }

            if (needTransformOtherChildren) {
                println()
                transformOtherChildrenFunctionDeclaration(
                    element.withSelfArgs(),
                    override = element.elementParents.any { it.element.needTransformOtherChildren },
                    kind,
                )
                println()
            }

            if (isRootElement) {
                println()
                printAcceptVoidMethod(cfirVisitorVoidType, treeName)
                printAcceptChildrenMethod(
                    element = element,
                    visitorClass = cfirVisitorType,
                    visitorResultType = TypeVariable("R"),
                )
                println()
                println()
                printAcceptChildrenVoidMethod(cfirVisitorVoidType)
                printTransformChildrenMethod(
                    element = element,
                    transformerClass = cfirTransformerType,
                    returnType = CfirTree.rootElement,
                )
                println()
            }
        }

        if (element == CfirTree.declaration) {
            println()
            println("override fun toString(): String = ${cfirRendererType.render()}.withReadability().renderElementAsString(this)")
            println()
        }
    }
}
