package com.example.codecopychat

import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.CommonDataKeys.PSI_ELEMENT
import com.intellij.openapi.actionSystem.CommonDataKeys
import com.intellij.openapi.actionSystem.LangDataKeys
import com.intellij.openapi.ide.CopyPasteManager
import com.intellij.openapi.roots.ProjectRootManager
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.openapi.vfs.VfsUtilCore
import com.intellij.psi.PsiDirectory
import com.intellij.psi.PsiElement
import java.awt.datatransfer.StringSelection
import java.nio.file.Path
import com.intellij.terminal.ui.TerminalWidget
import org.jetbrains.plugins.terminal.ShellTerminalWidget
import org.jetbrains.plugins.terminal.TerminalToolWindowManager

class CopySelectionForChatAction : AnAction() {
    override fun actionPerformed(e: AnActionEvent) {
        val editor = e.getData(CommonDataKeys.EDITOR) ?: return
        val file = e.getData(CommonDataKeys.VIRTUAL_FILE) ?: return
        val project = e.project
        val selectionModel = editor.selectionModel

        if (!selectionModel.hasSelection()) return

        val result = buildChatContent(project, file, editor) ?: return

        CopyPasteManager.getInstance().setContents(StringSelection(result))
    }

    override fun update(e: AnActionEvent) {
        val editor = e.getData(CommonDataKeys.EDITOR)
        e.presentation.isEnabledAndVisible = editor?.selectionModel?.hasSelection() == true
    }

}

class CopyToTerminalAction : AnAction() {
    override fun getActionUpdateThread(): ActionUpdateThread = ActionUpdateThread.BGT

    override fun actionPerformed(e: AnActionEvent) {
        val editor = e.getData(CommonDataKeys.EDITOR) ?: return
        val project = e.project ?: return
        val file = e.getData(CommonDataKeys.VIRTUAL_FILE) ?: return
        val content = buildChatContent(project, file, editor) ?: return

        val terminal: TerminalWidget = currentTerminalWidget(project)
            ?: return

        CopyPasteManager.getInstance().setContents(StringSelection(content))
        writeToTerminal(terminal, content)
    }

    override fun update(e: AnActionEvent) {
        val editor = e.getData(CommonDataKeys.EDITOR)
        val project = e.project
        e.presentation.isEnabledAndVisible =
            editor?.selectionModel?.hasSelection() == true && project?.let(::currentTerminalWidget) != null
    }
}

class CopyFilePathFromProjectViewAction : AnAction() {
    override fun getActionUpdateThread(): ActionUpdateThread = ActionUpdateThread.BGT

    override fun actionPerformed(e: AnActionEvent) {
        val project = e.project
        val files = extractSelectedFiles(e)
            ?: return

        val content = buildProjectViewContent(project, files)

        CopyPasteManager.getInstance().setContents(StringSelection(content))
    }

    override fun update(e: AnActionEvent) {
        e.presentation.isVisible = true
        e.presentation.isEnabled = true
    }
}

class CopyProjectViewToTerminalAction : AnAction() {
    override fun getActionUpdateThread(): ActionUpdateThread = ActionUpdateThread.BGT

    override fun actionPerformed(e: AnActionEvent) {
        val project = e.project ?: return
        val files = extractSelectedFiles(e) ?: return
        val terminal: TerminalWidget = currentTerminalWidget(project) ?: return
        val content = buildProjectViewContent(project, files)

        CopyPasteManager.getInstance().setContents(StringSelection(content))
        writeToTerminal(terminal, content)

    }

    override fun update(e: AnActionEvent) {
        val project = e.project
        e.presentation.isEnabledAndVisible =
            extractSelectedFiles(e)?.isNotEmpty() == true && project?.let(::currentTerminalWidget) != null
    }
}

private fun extractSelectedFiles(e: AnActionEvent): List<VirtualFile>? {
    e.getData(CommonDataKeys.VIRTUAL_FILE_ARRAY)
        ?.filterNot { it.isDirectory }
        ?.takeIf { it.isNotEmpty() }
        ?.let { return it }

    e.getData(CommonDataKeys.VIRTUAL_FILE)
        ?.takeIf { !it.isDirectory }
        ?.let { return listOf(it) }

    e.getData(LangDataKeys.PSI_ELEMENT_ARRAY)
        ?.mapNotNull { it.toVirtualFile() }
        ?.filterNot { it.isDirectory }
        ?.distinctBy { it.path }
        ?.takeIf { it.isNotEmpty() }
        ?.let { return it }

    e.getData(PSI_ELEMENT)
        ?.toVirtualFile()
        ?.takeIf { !it.isDirectory }
        ?.let { return listOf(it) }

    return null
}

private fun PsiElement.toVirtualFile(): VirtualFile? {
    return when (this) {
        is PsiDirectory -> virtualFile
        else -> containingFile?.virtualFile ?: navigationElement.containingFile?.virtualFile
    }
}

private fun currentTerminalWidget(project: com.intellij.openapi.project.Project): TerminalWidget? {
    return TerminalToolWindowManager.getInstance(project).toolWindow
        ?.contentManager
        ?.selectedContent
        ?.let { TerminalToolWindowManager.findWidgetByContent(it) }
}

private fun writeToTerminal(terminal: TerminalWidget, content: String) {
    val shellWidget = ShellTerminalWidget.asShellJediTermWidget(terminal)
    val prefix = if (shellWidget?.typedShellCommand.isNullOrEmpty()) "\n" else ""
    val terminalContent = prefix + content.trimEnd('\r', '\n')

    terminal.ttyConnectorAccessor.executeWithTtyConnector { ttyConnector ->
        ttyConnector.write(terminalContent)
    }

    terminal.requestFocus()
}

private fun buildChatContent(
    project: com.intellij.openapi.project.Project?,
    file: VirtualFile,
    editor: com.intellij.openapi.editor.Editor,
): String? {
    val selectionModel = editor.selectionModel
    if (!selectionModel.hasSelection()) return null

    val selectedText = selectionModel.selectedText ?: return null
    val startLine = editor.document.getLineNumber(selectionModel.selectionStart) + 1
    val endLine = editor.document.getLineNumber(selectionModel.selectionEnd) + 1
    val filePath = resolveDisplayPath(project, file)
    val ext = file.extension.orEmpty()

    return buildString {
        appendLine("// File: $filePath (Lines $startLine-$endLine)")
        appendLine("```$ext")
        appendLine(selectedText.trimEnd())
        appendLine("```")
    }
}

private fun buildProjectViewContent(
    project: com.intellij.openapi.project.Project?,
    files: List<VirtualFile>,
): String {
    return buildString {
        if (files.size == 1) {
            appendLine("// Relevant file:")
            appendLine("- ${resolveDisplayPath(project, files.first())}")
        } else {
            appendLine("// Relevant files:")
            files.forEach { file ->
                appendLine("- ${resolveDisplayPath(project, file)}")
            }
        }
    }.trimEnd()
}

private fun resolveDisplayPath(project: com.intellij.openapi.project.Project?, file: VirtualFile): String {
    return project?.let { currentProject ->
        relativePathFromProject(currentProject.basePath, file.path)
            ?: ProjectRootManager.getInstance(currentProject).fileIndex.getContentRootForFile(file)
                ?.let { root -> VfsUtilCore.getRelativePath(file, root, '/') }
    } ?: file.name
}

private fun relativePathFromProject(basePath: String?, filePath: String): String? {
    if (basePath.isNullOrBlank()) return null

    return runCatching {
        val base = Path.of(basePath).normalize()
        val file = Path.of(filePath).normalize()
        if (!file.startsWith(base)) return null
        base.relativize(file).toString().replace('\\', '/')
    }.getOrNull()
}
