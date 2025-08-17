package com.vyibc.autocr.action

import com.intellij.notification.NotificationGroupManager
import com.intellij.notification.NotificationType
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.actionSystem.CommonDataKeys
import com.intellij.openapi.progress.ProgressIndicator
import com.intellij.openapi.progress.ProgressManager
import com.intellij.openapi.progress.Task
import com.intellij.openapi.project.Project
import com.vyibc.autocr.service.EnhancedKnowledgeGraphBuilder
import com.vyibc.autocr.export.EnhancedNeo4jCypherGenerator
import com.vyibc.autocr.settings.AutoCRSettingsState
import org.neo4j.driver.AuthTokens
import org.neo4j.driver.GraphDatabase
import org.slf4j.LoggerFactory
import java.io.File

/**
 * 导入知识图谱到Neo4j数据库的Action
 */
class ImportToNeo4jAction : AnAction() {
    
    private val logger = LoggerFactory.getLogger(ImportToNeo4jAction::class.java)

    override fun actionPerformed(e: AnActionEvent) {
        val project = e.project ?: return
        val settings = AutoCRSettingsState.getInstance(project)
        
        logger.info("开始导入知识图谱到Neo4j，项目：${project.name}")
        
        // 检查Neo4j配置
        if (!settings.neo4jConfig.enabled) {
            val msg = "Neo4j未启用，请先在设置中启用并配置Neo4j连接"
            logger.warn(msg)
            showNotification(project, "Neo4j未启用", msg, NotificationType.WARNING)
            return
        }
        
        if (settings.neo4jConfig.uri.isBlank() || settings.neo4jConfig.username.isBlank()) {
            val msg = "Neo4j配置不完整，请先在设置中完成Neo4j配置"
            logger.warn(msg)
            showNotification(project, "Neo4j配置不完整", msg, NotificationType.WARNING)
            return
        }
        
        logger.info("Neo4j配置检查通过：${settings.neo4jConfig.uri}")

        // 在后台任务中执行导入
        ProgressManager.getInstance().run(object : Task.Backgroundable(project, "导入知识图谱到Neo4j", true) {
            override fun run(indicator: ProgressIndicator) {
                try {
                    importToNeo4j(project, settings, indicator)
                } catch (e: Exception) {
                    logger.error("导入知识图谱失败", e)
                    showNotification(project, "导入失败", "导入过程中发生错误: ${e.message}", NotificationType.ERROR)
                }
            }
        })
    }

    private fun importToNeo4j(project: Project, settings: AutoCRSettingsState, indicator: ProgressIndicator) {
        logger.info("开始构建增强知识图谱...")
        indicator.text = "正在构建增强知识图谱..."
        indicator.fraction = 0.1
        
        // 构建增强知识图谱
        val enhancedBuilder = EnhancedKnowledgeGraphBuilder(project)
        val enhancedGraph = enhancedBuilder.buildEnhancedGraph(indicator)
        
        logger.info("增强图谱构建完成: ${enhancedGraph.enhancedClasses.size} 类, ${enhancedGraph.enhancedMethods.size} 方法, ${enhancedGraph.enhancedEdges.size} 调用关系")
        
        // 获取统计信息
        val stats = enhancedGraph.getEnhancedStatistics()
        logger.info("业务域分布: ${stats.businessDomainDistribution}")
        logger.info("节点类型分布: ${stats.nodeTypeDistribution}")
        logger.info("跨域调用: ${stats.crossDomainCallsCount} 个")
        logger.info("跨层调用: ${stats.crossLayerCallsCount} 个")
        
        if (enhancedGraph.enhancedClasses.isEmpty()) {
            val msg = "项目中没有找到Java类，请确保项目包含Java源代码"
            logger.warn(msg)
            showNotification(project, "没有找到数据", msg, NotificationType.WARNING)
            return
        }
        
        indicator.text = "正在生成增强Cypher脚本..."
        indicator.fraction = 0.3
        
        // 生成增强Cypher脚本
        val enhancedCypherGenerator = EnhancedNeo4jCypherGenerator()
        val cypherScript = enhancedCypherGenerator.generateEnhancedCypherScript(enhancedGraph)
        
        logger.info("增强Cypher脚本生成完成，长度：${cypherScript.length} 字符")
        
        // 保存脚本到文件以便调试
        val scriptFile = saveCypherScript(project, cypherScript)
        logger.info("增强Cypher脚本已保存到：$scriptFile")
        
        indicator.text = "正在连接Neo4j数据库..."
        indicator.fraction = 0.5
        
        // 连接Neo4j并执行导入
        val driver = GraphDatabase.driver(
            settings.neo4jConfig.uri,
            AuthTokens.basic(settings.neo4jConfig.username, settings.neo4jConfig.password)
        )
        
        try {
            driver.use { driverInstance ->
                indicator.text = "正在验证数据库连接..."
                driverInstance.verifyConnectivity()
                logger.info("Neo4j连接验证成功")
                
                indicator.text = "正在执行增强数据导入..."
                indicator.fraction = 0.6
                
                // 使用指定的数据库
                val sessionConfig = if (settings.neo4jConfig.database.isNotBlank()) {
                    org.neo4j.driver.SessionConfig.forDatabase(settings.neo4jConfig.database)
                } else {
                    org.neo4j.driver.SessionConfig.defaultConfig()
                }
                
                logger.info("使用数据库：${settings.neo4jConfig.database.ifBlank { "默认数据库" }}")
                
                driverInstance.session(sessionConfig).use { session ->
                    // 清理现有数据
                    logger.info("开始清理现有数据...")
                    val deleteResult = session.run("MATCH (n) DETACH DELETE n")
                    logger.info("清理结果：${deleteResult.consume().counters()}")
                    
                    // 创建业务域节点
                    logger.info("开始创建业务域节点...")
                    indicator.text = "正在创建业务域节点..."
                    indicator.fraction = 0.62
                    
                    val domainQuery = """
                        UNWIND ${'$'}domains AS domain
                        CREATE (:BusinessDomain {
                            name: domain.name,
                            displayName: domain.displayName,
                            emoji: domain.emoji
                        })
                    """.trimIndent()
                    
                    val domainData = com.vyibc.autocr.model.BusinessDomain.values().map { domain ->
                        mapOf(
                            "name" to domain.name,
                            "displayName" to domain.displayName,
                            "emoji" to domain.emoji
                        )
                    }
                    
                    val domainResult = session.run(domainQuery, mapOf("domains" to domainData))
                    val domainCounters = domainResult.consume().counters()
                    logger.info("创建了 ${domainCounters.nodesCreated()} 个业务域节点")
                    
                    // 创建增强的类节点
                    logger.info("开始创建增强类节点...")
                    indicator.text = "正在创建增强类节点..."
                    indicator.fraction = 0.65
                    
                    enhancedGraph.enhancedClasses.chunked(25).forEachIndexed { chunkIndex, chunk ->
                        logger.info("处理增强类节点批次 ${chunkIndex + 1}/${(enhancedGraph.enhancedClasses.size + 24) / 25}，包含 ${chunk.size} 个类")
                        
                        val query = """
                            UNWIND ${'$'}classes AS class
                            CREATE (:Class {
                                id: class.id,
                                name: class.name,
                                qualifiedName: class.qualifiedName,
                                package: class.package,
                                layer: class.layer,
                                layerDisplay: class.layerDisplay,
                                layerEmoji: class.layerEmoji,
                                annotations: class.annotations,
                                superClass: class.superClass,
                                interfaces: class.interfaces,
                                isAbstract: class.isAbstract,
                                isInterface: class.isInterface,
                                methodCount: class.methodCount,
                                filePath: class.filePath,
                                businessDomain: class.businessDomain,
                                businessDomainDisplay: class.businessDomainDisplay,
                                businessDomainEmoji: class.businessDomainEmoji,
                                domainConfidence: class.domainConfidence,
                                domainReasons: class.domainReasons
                            })
                        """.trimIndent()
                        
                        val classData = chunk.map { classBlock ->
                            mapOf(
                                "id" to classBlock.id,
                                "name" to classBlock.name,
                                "qualifiedName" to classBlock.qualifiedName,
                                "package" to classBlock.packageName,
                                "layer" to classBlock.layer.name,
                                "layerDisplay" to classBlock.layer.displayName,
                                "layerEmoji" to classBlock.layer.emoji,
                                "annotations" to classBlock.annotations,
                                "superClass" to (classBlock.superClass ?: ""),
                                "interfaces" to classBlock.interfaces,
                                "isAbstract" to classBlock.isAbstract,
                                "isInterface" to classBlock.isInterface,
                                "methodCount" to classBlock.methodCount,
                                "filePath" to classBlock.filePath,
                                "businessDomain" to classBlock.businessDomain.name,
                                "businessDomainDisplay" to classBlock.businessDomain.displayName,
                                "businessDomainEmoji" to classBlock.businessDomain.emoji,
                                "domainConfidence" to classBlock.domainConfidence,
                                "domainReasons" to classBlock.domainReasons
                            )
                        }
                        
                        val result = session.run(query, mapOf("classes" to classData))
                        val counters = result.consume().counters()
                        logger.info("增强类节点批次 ${chunkIndex + 1} 创建了 ${counters.nodesCreated()} 个节点")
                    }
                    
                    // 创建增强的方法节点
                    logger.info("开始创建增强方法节点...")
                    indicator.text = "正在创建增强方法节点..."
                    indicator.fraction = 0.75
                    
                    enhancedGraph.enhancedMethods.chunked(25).forEachIndexed { chunkIndex, chunk ->
                        val query = """
                            UNWIND ${'$'}methods AS method
                            CREATE (:Method {
                                id: method.id,
                                name: method.name,
                                signature: method.signature,
                                classId: method.classId,
                                returnType: method.returnType,
                                parameterTypes: method.parameterTypes,
                                parameterNames: method.parameterNames,
                                modifiers: method.modifiers,
                                lineNumber: method.lineNumber,
                                isConstructor: method.isConstructor,
                                isStatic: method.isStatic,
                                isPrivate: method.isPrivate,
                                isPublic: method.isPublic,
                                isAbstract: method.isAbstract,
                                visibility: method.visibility,
                                inDegree: method.inDegree,
                                outDegree: method.outDegree,
                                nodeType: method.nodeType,
                                nodeTypeDisplay: method.nodeTypeDisplay,
                                nodeTypeEmoji: method.nodeTypeEmoji,
                                businessImportance: method.businessImportance,
                                centralityScore: method.centralityScore
                            })
                        """.trimIndent()
                        
                        val methodData = chunk.map { method ->
                            mapOf(
                                "id" to method.id,
                                "name" to method.name,
                                "signature" to method.signature,
                                "classId" to method.classId,
                                "returnType" to method.returnType,
                                "parameterTypes" to method.parameters.map { it.type },
                                "parameterNames" to method.parameters.map { it.name },
                                "modifiers" to method.modifiers.toList(),
                                "lineNumber" to method.lineNumber,
                                "isConstructor" to method.isConstructor,
                                "isStatic" to method.isStatic,
                                "isPrivate" to method.isPrivate,
                                "isPublic" to method.isPublic,
                                "isAbstract" to method.isAbstract,
                                "visibility" to method.getVisibility(),
                                "inDegree" to method.metrics.inDegree,
                                "outDegree" to method.metrics.outDegree,
                                "nodeType" to method.metrics.nodeType.name,
                                "nodeTypeDisplay" to method.metrics.nodeType.displayName,
                                "nodeTypeEmoji" to method.metrics.nodeType.emoji,
                                "businessImportance" to method.metrics.businessImportance,
                                "centralityScore" to method.metrics.centralityScore
                            )
                        }
                        
                        val result = session.run(query, mapOf("methods" to methodData))
                        val counters = result.consume().counters()
                        logger.info("增强方法节点批次 ${chunkIndex + 1} 创建了 ${counters.nodesCreated()} 个节点")
                    }
                    
                    // 创建包含关系
                    logger.info("开始创建包含关系...")
                    indicator.text = "正在创建包含关系..."
                    indicator.fraction = 0.85
                    
                    val containsQuery = """
                        MATCH (c:Class), (m:Method)
                        WHERE c.id = m.classId
                        CREATE (c)-[:CONTAINS]->(m)
                    """.trimIndent()
                    val containsResult = session.run(containsQuery)
                    val containsCounters = containsResult.consume().counters()
                    logger.info("创建了 ${containsCounters.relationshipsCreated()} 个包含关系")
                    
                    // 创建业务域关系
                    logger.info("开始创建业务域关系...")
                    indicator.text = "正在创建业务域关系..."
                    indicator.fraction = 0.87
                    
                    val domainRelQuery = """
                        MATCH (c:Class), (bd:BusinessDomain)
                        WHERE c.businessDomain = bd.name
                        CREATE (c)-[:BELONGS_TO {confidence: c.domainConfidence}]->(bd)
                    """.trimIndent()
                    val domainRelResult = session.run(domainRelQuery)
                    val domainRelCounters = domainRelResult.consume().counters()
                    logger.info("创建了 ${domainRelCounters.relationshipsCreated()} 个业务域关系")
                    
                    // 创建继承关系
                    logger.info("开始创建继承关系...")
                    indicator.text = "正在创建继承关系..."
                    indicator.fraction = 0.88
                    
                    val extendsQuery = """
                        MATCH (child:Class), (parent:Class)
                        WHERE child.superClass = parent.qualifiedName 
                        AND child.superClass <> "java.lang.Object"
                        CREATE (child)-[:EXTENDS]->(parent)
                    """.trimIndent()
                    val extendsResult = session.run(extendsQuery)
                    val extendsCounters = extendsResult.consume().counters()
                    logger.info("创建了 ${extendsCounters.relationshipsCreated()} 个继承关系")
                    
                    // 创建接口实现关系
                    val implementsQuery = """
                        MATCH (impl:Class), (interface:Class)
                        WHERE interface.qualifiedName IN impl.interfaces
                        CREATE (impl)-[:IMPLEMENTS]->(interface)
                    """.trimIndent()
                    val implementsResult = session.run(implementsQuery)
                    val implementsCounters = implementsResult.consume().counters()
                    logger.info("创建了 ${implementsCounters.relationshipsCreated()} 个实现关系")
                    
                    // 创建增强的调用关系
                    if (enhancedGraph.enhancedEdges.isNotEmpty()) {
                        logger.info("开始创建增强调用关系...")
                        indicator.text = "正在创建增强调用关系..."
                        indicator.fraction = 0.9
                        
                        enhancedGraph.enhancedEdges.chunked(50).forEachIndexed { chunkIndex, chunk ->
                            val query = """
                                UNWIND ${'$'}calls AS call
                                MATCH (from:Method {id: call.fromId})
                                MATCH (to:Method {id: call.toId})
                                CREATE (from)-[:CALLS {
                                    fromClass: call.fromClass,
                                    toClass: call.toClass,
                                    callType: call.callType,
                                    callTypeDisplay: call.callTypeDisplay,
                                    lineNumber: call.lineNumber,
                                    confidence: call.confidence,
                                    isCrossDomain: call.isCrossDomain,
                                    fromDomain: call.fromDomain,
                                    toDomain: call.toDomain,
                                    fromDomainDisplay: call.fromDomainDisplay,
                                    toDomainDisplay: call.toDomainDisplay,
                                    isCrossLayer: call.isCrossLayer,
                                    fromLayer: call.fromLayer,
                                    toLayer: call.toLayer,
                                    fromLayerDisplay: call.fromLayerDisplay,
                                    toLayerDisplay: call.toLayerDisplay,
                                    businessWeight: call.businessWeight
                                }]->(to)
                            """.trimIndent()
                            
                            val callData = chunk.map { edge ->
                                mapOf(
                                    "fromId" to edge.fromMethodId,
                                    "toId" to edge.toMethodId,
                                    "fromClass" to edge.fromClassId,
                                    "toClass" to edge.toClassId,
                                    "callType" to edge.callType.name,
                                    "callTypeDisplay" to edge.callType.displayName,
                                    "lineNumber" to edge.lineNumber,
                                    "confidence" to edge.confidence,
                                    "isCrossDomain" to edge.isCrossDomain,
                                    "fromDomain" to edge.fromDomain.name,
                                    "toDomain" to edge.toDomain.name,
                                    "fromDomainDisplay" to edge.fromDomain.displayName,
                                    "toDomainDisplay" to edge.toDomain.displayName,
                                    "isCrossLayer" to edge.isCrossLayer,
                                    "fromLayer" to edge.fromLayer.name,
                                    "toLayer" to edge.toLayer.name,
                                    "fromLayerDisplay" to edge.fromLayer.displayName,
                                    "toLayerDisplay" to edge.toLayer.displayName,
                                    "businessWeight" to edge.businessWeight
                                )
                            }
                            
                            val result = session.run(query, mapOf("calls" to callData))
                            val counters = result.consume().counters()
                            logger.info("增强调用关系批次 ${chunkIndex + 1} 创建了 ${counters.relationshipsCreated()} 个关系")
                        }
                    }
                    
                    logger.info("增强数据导入完成")
                    
                    // 验证导入结果
                    indicator.text = "正在验证导入结果..."
                    indicator.fraction = 0.95
                    
                    val classCount = session.run("MATCH (c:Class) RETURN count(c) as count").single().get("count").asInt()
                    val methodCount = session.run("MATCH (m:Method) RETURN count(m) as count").single().get("count").asInt()
                    val callsCount = session.run("MATCH ()-[r:CALLS]->() RETURN count(r) as count").single().get("count").asInt()
                    val containsCount = session.run("MATCH ()-[r:CONTAINS]->() RETURN count(r) as count").single().get("count").asInt()
                    val implementsCount = session.run("MATCH ()-[r:IMPLEMENTS]->() RETURN count(r) as count").single().get("count").asInt()
                    val extendsCount = session.run("MATCH ()-[r:EXTENDS]->() RETURN count(r) as count").single().get("count").asInt()
                    val domainCount = session.run("MATCH (bd:BusinessDomain) RETURN count(bd) as count").single().get("count").asInt()
                    val belongsToCount = session.run("MATCH ()-[r:BELONGS_TO]->() RETURN count(r) as count").single().get("count").asInt()
                    val crossDomainCallsCount = session.run("MATCH ()-[r:CALLS]->() WHERE r.isCrossDomain = true RETURN count(r) as count").single().get("count").asInt()
                    val crossLayerCallsCount = session.run("MATCH ()-[r:CALLS]->() WHERE r.isCrossLayer = true RETURN count(r) as count").single().get("count").asInt()
                    
                    logger.info("增强导入验证完成：")
                    logger.info("  类: $classCount 个")
                    logger.info("  方法: $methodCount 个")
                    logger.info("  调用关系: $callsCount 个")
                    logger.info("  包含关系: $containsCount 个")
                    logger.info("  实现关系: $implementsCount 个")
                    logger.info("  继承关系: $extendsCount 个")
                    logger.info("  业务域: $domainCount 个")
                    logger.info("  业务域归属: $belongsToCount 个")
                    logger.info("  跨域调用: $crossDomainCallsCount 个")
                    logger.info("  跨层调用: $crossLayerCallsCount 个")
                    
                    indicator.text = "增强导入完成"
                    indicator.fraction = 1.0
                    
                    val successMsg = "已成功导入增强知识图谱到Neo4j:\n" +
                            "• 类: $classCount 个\n" +
                            "• 方法: $methodCount 个 (含节点度量)\n" +
                            "• 调用关系: $callsCount 个 (含业务权重)\n" +
                            "• 业务域: $domainCount 个\n" +
                            "• 跨域调用: $crossDomainCallsCount 个\n" +
                            "• 跨层调用: $crossLayerCallsCount 个\n" +
                            "• 数据库: ${settings.neo4jConfig.database.ifBlank { "默认" }}\n" +
                            "• 脚本已保存: $scriptFile"
                    
                    showNotification(
                        project,
                        "增强导入成功 🎉",
                        successMsg,
                        NotificationType.INFORMATION
                    )
                }
            }
        } catch (e: Exception) {
            logger.error("Neo4j增强导入失败", e)
            throw RuntimeException("Neo4j增强导入失败: ${e.message}", e)
        }
    }
    
    private fun saveCypherScript(project: Project, cypherScript: String): String {
        return try {
            val timestamp = java.text.SimpleDateFormat("yyyyMMdd_HHmmss").format(java.util.Date())
            val fileName = "AutoCR_Neo4j_Import_$timestamp.cypher"
            val file = File(project.basePath, fileName)
            
            file.writeText(cypherScript)
            logger.info("Cypher脚本已保存到：${file.absolutePath}")
            
            fileName
        } catch (e: Exception) {
            logger.error("保存Cypher脚本失败", e)
            "保存失败"
        }
    }

    private fun showNotification(project: Project, title: String, content: String, type: NotificationType) {
        try {
            NotificationGroupManager.getInstance()
                .getNotificationGroup("AutoCR.Notifications")
                .createNotification(title, content, type)
                .notify(project)
        } catch (e: Exception) {
            logger.error("显示通知失败", e)
        }
    }

    override fun update(e: AnActionEvent) {
        val project = e.getData(CommonDataKeys.PROJECT)
        e.presentation.isEnabledAndVisible = project != null
    }
}