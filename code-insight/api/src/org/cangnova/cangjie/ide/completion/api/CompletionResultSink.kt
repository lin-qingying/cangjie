package org.cangnova.cangjie.ide.completion.api

/**
 * 补全批次的公开交付合同。每批只包含已冻结的快照；正常完成时发送唯一的收尾通知，
 * 取消或失败仍向调用方传播，不能用收尾通知把未完成请求伪装成完成。
 */
interface CompletionResultSink {
    fun consume(
        batch: List<CompletionSnapshot>,
        isLast: Boolean,
    )
}
