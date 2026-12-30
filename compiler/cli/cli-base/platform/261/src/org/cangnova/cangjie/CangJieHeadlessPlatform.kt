package org.cangnova.cangjie

import com.intellij.psi.impl.file.impl.FileManagerEx
import com.intellij.util.concurrency.TransferredWriteActionService

/** 261 的 PSI 缓存和 transferred write action 协议。 */
internal object CangJieHeadlessPlatform : CangJieHeadlessPlatformAdapter {
    override fun updatePsiAfterDeletion(manager: FileManagerEx) {
        manager.removeInvalidFilesAndDirs(false)
    }

    override fun createTransferredWriteActionService(): TransferredWriteActionService =
        object : TransferredWriteActionService {
            // Headless 没有 EDT 切换，调用者持有的写动作在当前执行线程内完成。
            override fun runOnEdtWithTransferredWriteActionAndWait(action: Runnable) = action.run()
        }
}
