package com.vyibc.autocr.action

import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent

/**
 * 打开“经过指定节点的路径查询”对话框
 */
class GeneratePathThroughNodesAction : AnAction(
    "路径包含指定方法ID",
    "生成经过指定方法ID集合的调用路径查询（Cypher）",
    null
) {
    override fun actionPerformed(e: AnActionEvent) {
        val project = e.project ?: return
        PathThroughNodesDialog(project).show()
    }
}

