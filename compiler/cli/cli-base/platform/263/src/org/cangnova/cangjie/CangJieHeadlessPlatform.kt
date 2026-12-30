package org.cangnova.cangjie

import com.intellij.psi.impl.file.impl.FileManagerEx
import com.intellij.util.concurrency.TransferredWriteActionService

/** 263 的后台 transferred write 接口移除了 262 的无结果泛型参数。 */
internal object CangJieHeadlessPlatform : CangJieHeadlessPlatformAdapter {
    override fun updatePsiAfterDeletion(manager: FileManagerEx) {
        manager.updatePsiAfterVfsMoveOrDelete()
    }

    override fun createTransferredWriteActionService(): TransferredWriteActionService =
        object : TransferredWriteActionService {
            // Headless 没有 EDT 切换，保留调用者已有的写动作执行线程。
            override fun runOnEdtWithTransferredWriteActionAndWait(action: Runnable) = action.run()

            override fun runOnBackgroundThreadWithTransferredWriteActionAndWait(action: Runnable) = action.run()
        }
}
