package org.cangnova.cangjie

import com.intellij.psi.impl.file.impl.FileManagerEx
import com.intellij.util.concurrency.TransferredWriteActionService

/** 262 使用新的 VFS move/delete PSI 更新入口，并补全后台 transferred write 协议。 */
internal object CangJieHeadlessPlatform : CangJieHeadlessPlatformAdapter {
    override fun updatePsiAfterDeletion(manager: FileManagerEx) {
        manager.updatePsiAfterVfsMoveOrDelete()
    }

    override fun createTransferredWriteActionService(): TransferredWriteActionService =
        object : TransferredWriteActionService {
            // Headless 没有 EDT 切换，保留调用者已有的写动作执行线程。
            override fun runOnEdtWithTransferredWriteActionAndWait(action: Runnable) = action.run()

            override fun <T> runOnBackgroundThreadWithTransferredWriteActionAndWait(action: Runnable) = action.run()
        }
}
