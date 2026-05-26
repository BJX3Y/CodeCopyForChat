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

class CopySelectionForChatAction : AnAction() {
    override fun actionPerformed(e: AnActionEvent) {
        val editor = e.getData(CommonDataKeys.EDITOR) ?: return
        val file = e.getData(CommonDataKeys.VIRTUAL_FILE) ?: return
        val project = e.project
        val selectionModel = editor.selectionModel

        if (!selectionModel.hasSelection()) return

        val selectedText = selectionModel.selectedText ?: return
        val startLine = editor.document.getLineNumber(selectionModel.selectionStart) + 1
        val endLine = editor.document.getLineNumber(selectionModel.selectionEnd) + 1
        val filePath = resolveDisplayPath(project, file)
        val ext = file.extension.orEmpty()

        val result = buildString {
            appendLine("// File: $filePath (Lines $startLine-$endLine)")
            appendLine("```$ext")
            appendLine(selectedText.trimEnd())
            appendLine("```")
        }

        CopyPasteManager.getInstance().setContents(StringSelection(result))
    }

    override fun update(e: AnActionEvent) {
        val editor = e.getData(CommonDataKeys.EDITOR)
        e.presentation.isEnabledAndVisible = editor?.selectionModel?.hasSelection() == true
    }

}

class CopyFilePathFromProjectViewAction : AnAction() {
    override fun getActionUpdateThread(): ActionUpdateThread = ActionUpdateThread.BGT

    override fun actionPerformed(e: AnActionEvent) {
        val project = e.project
        val files = extractSelectedFiles(e)
            ?: return

        val content = buildString {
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

        CopyPasteManager.getInstance().setContents(StringSelection(content))
    }

    override fun update(e: AnActionEvent) {
        e.presentation.isVisible = true
        e.presentation.isEnabled = true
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
