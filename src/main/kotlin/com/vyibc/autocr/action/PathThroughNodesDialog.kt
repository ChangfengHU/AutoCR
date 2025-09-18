package com.vyibc.autocr.action

import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.DialogWrapper
import com.intellij.ui.components.*
import com.intellij.util.ui.JBUI
import java.awt.BorderLayout
import java.awt.Dimension
import java.awt.FlowLayout
import java.awt.Font
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import java.awt.GridBagLayout
import javax.swing.*
import javax.swing.border.TitledBorder

/**
 * 经过指定方法节点的路径查询生成器
 * - 支持按顺序经过给定方法ID
 * - 或者仅要求包含这些方法ID（任意顺序）
 * - 可选来源/目标方法ID，限制路径端点
 */
class PathThroughNodesDialog(private val project: Project) : DialogWrapper(project) {

    // 输入区域
    private val nodesArea = JBTextArea().apply {
        lineWrap = true
        wrapStyleWord = true
        toolTipText = "每行一个方法ID（Method.id），例如：com.example.UserService#getUser(java.lang.Long)"
        font = Font(Font.MONOSPACED, Font.PLAIN, 12)
        preferredSize = Dimension(680, 160)
    }
    private val sourceField = JBTextField().apply { toolTipText = "可选：起点方法ID" }
    private val targetField = JBTextField().apply { toolTipText = "可选：终点方法ID" }

    // 选项
    private val orderedCheck = JBCheckBox("按顺序经过这些方法（分段查找）", true)
    private val depthSpinner = JSpinner(SpinnerNumberModel(5, 1, 10, 1))

    // 输出
    private val outputArea = JBTextArea().apply {
        isEditable = false
        lineWrap = true
        wrapStyleWord = true
        font = Font(Font.MONOSPACED, Font.PLAIN, 12)
        preferredSize = Dimension(680, 220)
    }

    private val generateButton = JButton("生成查询")
    private val copyButton = JButton("复制到剪贴板").apply { isEnabled = false }

    init {
        title = "生成经过指定方法ID的路径查询"
        init()
    }

    override fun createCenterPanel(): JComponent {
        val main = JPanel(BorderLayout())

        // 输入面板
        val inputPanel = JPanel()
        inputPanel.layout = BoxLayout(inputPanel, BoxLayout.Y_AXIS)
        inputPanel.border = TitledBorder("输入参数")

        val idsPanel = JPanel(BorderLayout())
        idsPanel.border = JBUI.Borders.empty(4, 4, 8, 4)
        idsPanel.add(JBLabel("方法ID列表（每行一个）："), BorderLayout.NORTH)
        idsPanel.add(JScrollPane(nodesArea), BorderLayout.CENTER)
        inputPanel.add(idsPanel)

        val stPanel = JPanel(GridBagLayout())
        stPanel.border = JBUI.Borders.empty(0, 8, 8, 8)
        val gbc = java.awt.GridBagConstraints()
        gbc.insets = JBUI.insets(4)
        gbc.anchor = java.awt.GridBagConstraints.WEST
        gbc.fill = java.awt.GridBagConstraints.HORIZONTAL

        gbc.gridx = 0; gbc.gridy = 0; gbc.weightx = 0.0
        stPanel.add(JBLabel("起点方法ID（可选）："), gbc)
        gbc.gridx = 1; gbc.weightx = 1.0
        stPanel.add(sourceField, gbc)

        gbc.gridx = 0; gbc.gridy = 1; gbc.weightx = 0.0
        stPanel.add(JBLabel("终点方法ID（可选）："), gbc)
        gbc.gridx = 1; gbc.weightx = 1.0
        stPanel.add(targetField, gbc)

        gbc.gridx = 0; gbc.gridy = 2; gbc.weightx = 0.0
        stPanel.add(JBLabel("最大分段深度："), gbc)
        gbc.gridx = 1; gbc.weightx = 1.0
        stPanel.add(depthSpinner, gbc)

        gbc.gridx = 0; gbc.gridy = 3; gbc.gridwidth = 2
        stPanel.add(orderedCheck, gbc)

        inputPanel.add(stPanel)

        // 输出面板
        val outPanel = JPanel(BorderLayout())
        outPanel.border = TitledBorder("生成的 Cypher 查询")
        outPanel.add(JScrollPane(outputArea), BorderLayout.CENTER)

        // 按钮面板
        val btnPanel = JPanel(FlowLayout(FlowLayout.RIGHT))
        btnPanel.add(generateButton)
        btnPanel.add(copyButton)

        // 事件
        generateButton.addActionListener { generateQuery() }
        copyButton.addActionListener { copyQuery() }

        main.add(inputPanel, BorderLayout.NORTH)
        main.add(outPanel, BorderLayout.CENTER)
        main.add(btnPanel, BorderLayout.SOUTH)
        main.preferredSize = Dimension(760, 560)
        return main
    }

    private fun parseIds(raw: String): List<String> {
        return raw.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
    }

    private fun generateQuery() {
        try {
            val ids = parseIds(nodesArea.text)
            val source = sourceField.text.trim().ifEmpty { null }
            val target = targetField.text.trim().ifEmpty { null }
            val depth = (depthSpinner.value as Int).coerceIn(1, 10)

            if (ids.isEmpty() && source == null && target == null) {
                outputArea.text = "请至少输入方法ID列表、或设置起点/终点。"
                copyButton.isEnabled = false
                return
            }

            val cypher = if (orderedCheck.isSelected && ids.size >= 2) {
                buildOrderedPathQuery(ids, source, target, depth)
            } else {
                buildUnorderedContainsQuery(ids, source, target, depth)
            }

            outputArea.text = cypher
            copyButton.isEnabled = true
        } catch (e: Exception) {
            outputArea.text = "生成查询失败：${e.message}"
            copyButton.isEnabled = false
        }
    }

    /**
     * 有序经过：按给定顺序，将节点用分段可变长度路径拼接。
     * MATCH p = (n0:Method {id:'A'})-[:CALLS*1..d]->(n1:Method {id:'B'})-[:CALLS*1..d]->...->(nK:Method {id:'Z'}) RETURN p
     */
    private fun buildOrderedPathQuery(
        ids: List<String>,
        source: String?,
        target: String?,
        depth: Int
    ): String {
        // 有序：更直接地拼接完整 MATCH 模式
        val effectiveIds = ids.toMutableList()
        if (source != null && (effectiveIds.isEmpty() || effectiveIds.first() != source)) {
            effectiveIds.add(0, source)
        }
        if (target != null && (effectiveIds.isEmpty() || effectiveIds.last() != target)) {
            effectiveIds.add(target)
        }

        val sb = StringBuilder()
        sb.append("MATCH p = ")
        sb.append("(n0:Method {id: \"").append(effectiveIds.first()).append("\"})")
        for (i in 0 until effectiveIds.size - 1) {
            val nextId = effectiveIds[i + 1]
            sb.append("-[:CALLS*1..$").append(depth).append("]->")
            sb.append("(n").append(i + 1).append(":Method {id: \"").append(nextId).append("\"})")
        }
        sb.append("\nRETURN p\nLIMIT 10")

        return "// 🔗 经过指定方法（按顺序） - 最多每段 $depth 跳\n" + sb.toString()
    }

    /**
     * 无序包含：路径包含给定集合（任意顺序），可选限定起点/终点。
     */
    private fun buildUnorderedContainsQuery(
        ids: List<String>,
        source: String?,
        target: String?,
        depth: Int
    ): String {
        val idsLiteral = ids.joinToString(",") { "\"$it\"" }

        val start = if (source != null) "(start:Method {id: \"$source\"})" else "(start:Method)"
        val end = if (target != null) "(end:Method {id: \"$target\"})" else "(end:Method)"

        val containsClause = if (ids.isNotEmpty()) {
            "WHERE ALL(id IN [$idsLiteral] WHERE ANY(n IN nodes(p) WHERE n.id = id))"
        } else ""

        return """
            // 🌐 路径包含指定方法（任意顺序），最大深度 $depth
            MATCH p = $start-[:CALLS*1..$depth]->$end
            $containsClause
            RETURN p
            LIMIT 10
        """.trimIndent()
    }

    private fun copyQuery() {
        val text = outputArea.text
        if (text.isBlank()) return
        Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(text), null)
        JOptionPane.showMessageDialog(
            this.contentPane,
            "已复制到剪贴板",
            "复制成功",
            JOptionPane.INFORMATION_MESSAGE
        )
    }

    override fun createActions(): Array<Action> {
        return arrayOf(cancelAction)
    }
}
