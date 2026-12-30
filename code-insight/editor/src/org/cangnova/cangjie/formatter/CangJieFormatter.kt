package org.cangnova.cangjie.formatter

import com.intellij.application.options.CodeStyle
import com.intellij.lang.LanguageFormatting
import com.intellij.openapi.application.Application
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.command.CommandProcessor
import com.intellij.psi.codeStyle.CodeStyleManager
import com.intellij.psi.codeStyle.CodeStyleSettings
import org.cangnova.cangjie.lang.CangJieLanguage
import org.cangnova.cangjie.psi.CjFile
import java.awt.EventQueue
import java.util.concurrent.atomic.AtomicReference

/** IDE 与 LSP 共享的格式化执行入口；宿主负责平台装配，本模块只执行统一语言规则。 */
object CangJieFormatter {
    /** 按语言格式化扩展协议提供真实 model builder，不注册平台实现服务。 */
    fun ensureFormattingModelRegistered() {
        if (LanguageFormatting.INSTANCE.forLanguage(CangJieLanguage) == null) {
            LanguageFormatting.INSTANCE.addExplicitExtension(CangJieLanguage, CangJieFormattingModelBuilder())
        }
    }

    /** 复制原 PSI 并使用指定项目代码风格格式化，原文件和撤销状态由宿主管理。 */
    fun format(
        file: CjFile,
        settings: CodeStyleSettings = CodeStyle.getSettings(file),
    ): String =
        formatCopy(file, settings) { workingFile ->
            CodeStyleManager.getInstance(workingFile.project).reformat(workingFile)
        }

    /** 区间格式化仍返回完整文件文本；格式化规则与全文件入口相同。 */
    fun formatRange(
        file: CjFile,
        startOffset: Int,
        endOffset: Int,
        settings: CodeStyleSettings = CodeStyle.getSettings(file),
    ): String =
        formatCopy(file, settings) { workingFile ->
            val start = startOffset.coerceIn(0, workingFile.textLength)
            val end = endOffset.coerceIn(start, workingFile.textLength)
            CodeStyleManager.getInstance(workingFile.project).reformatRange(workingFile, start, end)
        }

    /** 成员修复修改可写 PSI 后，按宿主项目代码风格原地重排同一文件。 */
    fun reformatInPlace(
        file: CjFile,
        settings: CodeStyleSettings = CodeStyle.getSettings(file),
    ) {
        ensureFormattingModelRegistered()
        runInEdtWriteAction(ApplicationManager.getApplication()) {
            CodeStyle.computeWithLocalSettings(file.project, settings) {
                CodeStyleManager.getInstance(file.project).reformat(file)
            }
        }
    }

    private fun formatCopy(
        file: CjFile,
        settings: CodeStyleSettings,
        action: (CjFile) -> Unit,
    ): String {
        ensureFormattingModelRegistered()
        return runInEdtWriteAction(ApplicationManager.getApplication()) {
            val workingFile = file.copy() as CjFile
            CodeStyle.computeWithLocalSettings(workingFile.project, settings) {
                action(workingFile)
                workingFile.text
            }
        }
    }

    /** 写动作、EDT 与 undo-transparent command 是两种宿主共同使用的编辑协议。 */
    private fun <T> runInEdtWriteAction(
        application: Application,
        action: () -> T,
    ): T {
        if (EventQueue.isDispatchThread()) return runUndoTransparentWriteAction(application, action)
        val result = AtomicReference<T>()
        val failure = AtomicReference<Throwable>()
        EventQueue.invokeAndWait {
            try {
                result.set(runUndoTransparentWriteAction(application, action))
            } catch (throwable: Throwable) {
                failure.set(throwable)
            }
        }
        failure.get()?.let { throw it }
        return result.get()
    }

    private fun <T> runUndoTransparentWriteAction(
        application: Application,
        action: () -> T,
    ): T {
        val result = AtomicReference<T>()
        CommandProcessor.getInstance().runUndoTransparentAction {
            result.set(application.runWriteAction<T>(action))
        }
        return result.get()
    }
}
