

package org.cangnova.cangjie.analysis.low.level.api.cfir.api.targets

import org.cangnova.cangjie.cfir.CfirElementWithResolveState
import org.cangnova.cangjie.cfir.declarations.CfirClassDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirExtend
import org.cangnova.cangjie.cfir.declarations.CfirFile

/**
 * This interface describes how to process nested declarations.
 *
 * @see LLCfirResolveTarget
 */
internal interface LLCfirResolveTargetVisitor {
    /**
     * Access to [CfirFile] declaration will be performed inside [action].
     */
    fun withFile(
        cfirFile: CfirFile,
        action: () -> Unit,
    ): Unit = action()

    /**
     * Access to elements inside [CfirClassDeclaration] will be performed inside [action].
     * Will be called for each nested class-like declaration on the path.
     */
    fun withClassLike(
        cfirClassLike: CfirClassDeclaration,
        action: () -> Unit,
    ): Unit = action()

    /**
     * Access to elements inside [CfirExtend] will be performed inside [action].
     * Will be called for each nested `extend` container on the path.
     */
    fun withExtend(
        cfirExtend: CfirExtend,
        action: () -> Unit,
    ): Unit = action()

    /**
     * This method will be performed on some target element depends on [LLCfirResolveTarget] implementation.
     */
    fun performAction(element: CfirElementWithResolveState)
}
