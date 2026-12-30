package org.cangnova.cangjie

import com.intellij.psi.impl.file.impl.FileManagerEx
import com.intellij.util.concurrency.TransferredWriteActionService

/**
 * Headless 宿主的平台协议边界。SDK API 差异在平台 source set 实现，公共环境不探测或回退 API。
 */
internal interface CangJieHeadlessPlatformAdapter {
    /** VFS 删除事件完成后，同步平台 PSI 文件与目录缓存的有效性。 */
    fun updatePsiAfterDeletion(manager: FileManagerEx)

    /** 为无界面环境创建符合当前 SDK 完整接口的 transferred write action 服务。 */
    fun createTransferredWriteActionService(): TransferredWriteActionService
}
