package com.vyibc.autocr.service

import com.intellij.openapi.progress.ProgressIndicator
import com.intellij.openapi.project.Project
import com.vyibc.autocr.analysis.KnowledgeGraphBuilder
import com.vyibc.autocr.model.*
import org.slf4j.LoggerFactory

/**
 * 增强的知识图谱构建器
 * 在原有功能基础上添加业务域分析和节点度量
 */
class EnhancedKnowledgeGraphBuilder(
    private val project: Project,
    private val businessDomainAnalyzer: BusinessDomainAnalyzer = BusinessDomainAnalyzer()
) {
    
    private val logger = LoggerFactory.getLogger(EnhancedKnowledgeGraphBuilder::class.java)
    private val originalBuilder = KnowledgeGraphBuilder(project)
    
    /**
     * 构建增强的知识图谱
     */
    fun buildEnhancedGraph(indicator: ProgressIndicator): EnhancedKnowledgeGraph {
        logger.info("开始构建增强知识图谱...")
        
        // 1. 使用原有构建器获取基础图谱
        indicator.text = "构建基础知识图谱..."
        indicator.fraction = 0.1
        val baseGraph = originalBuilder.buildGraph(indicator)
        
        logger.info("基础图谱构建完成: ${baseGraph.classes.size} 类, ${baseGraph.methods.size} 方法, ${baseGraph.edges.size} 调用关系")
        
        // 2. 批量分析业务域
        indicator.text = "分析业务域..."
        indicator.fraction = 0.4
        val domainAnalyses = businessDomainAnalyzer.batchAnalyzeBusinessDomains(baseGraph.classes)
        
        // 3. 创建增强的类区块
        indicator.text = "创建增强类区块..."
        indicator.fraction = 0.5
        val enhancedClasses = baseGraph.classes.map { classBlock ->
            val analysis = domainAnalyses[classBlock.id] ?: BusinessDomainAnalysis(
                BusinessDomain.UNKNOWN, 0.1f, listOf("分析失败")
            )
            EnhancedClassBlock.fromClassBlock(classBlock, analysis)
        }
        
        // 4. 批量计算节点度量
        indicator.text = "计算节点度量..."
        indicator.fraction = 0.6
        val nodeMetrics = businessDomainAnalyzer.batchCalculateNodeMetrics(baseGraph.methods, baseGraph.edges)
        
        // 5. 创建增强的方法节点
        indicator.text = "创建增强方法节点..."
        indicator.fraction = 0.7
        val enhancedMethods = baseGraph.methods.map { methodNode ->
            val metrics = nodeMetrics[methodNode.id] ?: NodeMetrics(
                inDegree = 0,
                outDegree = 0,
                nodeType = NodeType.LEAF,
                businessImportance = 0.1f,
                centralityScore = 0.0f
            )
            EnhancedMethodNode.fromMethodNode(methodNode, metrics)
        }
        
        // 6. 创建增强的调用边
        indicator.text = "创建增强调用边..."
        indicator.fraction = 0.8
        val enhancedClassMap = enhancedClasses.associateBy { it.id }
        val enhancedEdges = baseGraph.edges.mapNotNull { callEdge ->
            val fromClass = enhancedClassMap[callEdge.fromClassId]
            val toClass = enhancedClassMap[callEdge.toClassId]
            
            if (fromClass != null && toClass != null) {
                val businessWeight = calculateBusinessWeight(fromClass, toClass, callEdge)
                EnhancedCallEdge.fromCallEdge(callEdge, fromClass, toClass, businessWeight)
            } else {
                logger.warn("无法找到调用边的类信息: ${callEdge.fromClassId} -> ${callEdge.toClassId}")
                null
            }
        }
        
        // 7. 创建增强图谱
        indicator.text = "组装增强图谱..."
        indicator.fraction = 0.9
        val enhancedGraph = EnhancedKnowledgeGraph(
            enhancedClasses = enhancedClasses.toMutableList(),
            enhancedMethods = enhancedMethods.toMutableList(),
            enhancedEdges = enhancedEdges.toMutableList(),
            metadata = baseGraph.metadata.copy(
                description = "Enhanced AutoCR Knowledge Graph with Business Domains"
            )
        )
        
        // 8. 生成统计信息
        indicator.text = "生成统计信息..."
        indicator.fraction = 0.95
        val statistics = enhancedGraph.getEnhancedStatistics()
        
        indicator.text = "增强图谱构建完成"
        indicator.fraction = 1.0
        
        logger.info("增强图谱构建完成:")
        logger.info("  - 业务域分布: ${statistics.businessDomainDistribution}")
        logger.info("  - 节点类型分布: ${statistics.nodeTypeDistribution}")
        logger.info("  - 跨域调用: ${statistics.crossDomainCallsCount} 个")
        logger.info("  - 跨层调用: ${statistics.crossLayerCallsCount} 个")
        
        return enhancedGraph
    }
    
    /**
     * 计算业务权重
     */
    private fun calculateBusinessWeight(
        fromClass: EnhancedClassBlock,
        toClass: EnhancedClassBlock,
        callEdge: CallEdge
    ): Float {
        var weight = 1.0f
        
        // 1. 基于业务域关系的权重
        when {
            fromClass.businessDomain == toClass.businessDomain -> {
                // 同域调用，权重较高
                weight += 0.5f
            }
            isRelatedDomain(fromClass.businessDomain, toClass.businessDomain) -> {
                // 相关域调用，权重中等
                weight += 0.3f
            }
            else -> {
                // 跨域调用，权重较低但很重要
                weight += 0.8f // 跨域调用通常是重要的业务联系
            }
        }
        
        // 2. 基于层级关系的权重
        val layerWeight = when {
            fromClass.layer == toClass.layer -> 0.2f // 同层调用
            isValidLayerCall(fromClass.layer, toClass.layer) -> 0.4f // 符合架构的调用
            else -> 0.1f // 不符合架构的调用（需要关注）
        }
        weight += layerWeight
        
        // 3. 基于调用类型的权重
        val callTypeWeight = when (callEdge.callType) {
            CallType.DIRECT -> 0.3f
            CallType.INTERFACE -> 0.4f
            CallType.STATIC -> 0.2f
            CallType.ASYNC -> 0.5f
            CallType.REFLECTION -> 0.1f
            else -> 0.25f
        }
        weight += callTypeWeight
        
        // 4. 基于置信度的权重
        weight *= callEdge.confidence
        
        return weight.coerceAtMost(3.0f) // 限制最大权重
    }
    
    /**
     * 判断是否为相关业务域
     */
    private fun isRelatedDomain(domain1: BusinessDomain, domain2: BusinessDomain): Boolean {
        val relatedPairs = setOf(
            setOf(BusinessDomain.USER, BusinessDomain.AUTH),
            setOf(BusinessDomain.ORDER, BusinessDomain.PAYMENT),
            setOf(BusinessDomain.ORDER, BusinessDomain.PRODUCT),
            setOf(BusinessDomain.USER, BusinessDomain.ORDER),
            setOf(BusinessDomain.SYSTEM, BusinessDomain.CONFIG),
            setOf(BusinessDomain.MESSAGE, BusinessDomain.USER),
            setOf(BusinessDomain.REPORT, BusinessDomain.SYSTEM)
        )
        
        return relatedPairs.any { it.contains(domain1) && it.contains(domain2) }
    }
    
    /**
     * 判断是否为有效的层级调用
     */
    private fun isValidLayerCall(fromLayer: LayerType, toLayer: LayerType): Boolean {
        val validCalls = mapOf(
            LayerType.CONTROLLER to setOf(LayerType.SERVICE, LayerType.COMPONENT),
            LayerType.SERVICE to setOf(LayerType.REPOSITORY, LayerType.MAPPER, LayerType.COMPONENT, LayerType.UTIL),
            LayerType.REPOSITORY to setOf(LayerType.ENTITY, LayerType.UTIL),
            LayerType.MAPPER to setOf(LayerType.ENTITY, LayerType.UTIL),
            LayerType.COMPONENT to setOf(LayerType.SERVICE, LayerType.UTIL, LayerType.CONFIG),
            LayerType.CONFIG to setOf(LayerType.UTIL),
            LayerType.UTIL to setOf(LayerType.ENTITY)
        )
        
        return validCalls[fromLayer]?.contains(toLayer) == true
    }
}

/**
 * 增强的知识图谱数据结构
 */
data class EnhancedKnowledgeGraph(
    val enhancedClasses: MutableList<EnhancedClassBlock> = mutableListOf(),
    val enhancedMethods: MutableList<EnhancedMethodNode> = mutableListOf(),
    val enhancedEdges: MutableList<EnhancedCallEdge> = mutableListOf(),
    val metadata: GraphMetadata = GraphMetadata()
) {
    
    fun getEnhancedStatistics(): GraphStatistics {
        val businessDomainDistribution = enhancedClasses
            .groupBy { it.businessDomain }
            .mapValues { it.value.size }
        
        val nodeTypeDistribution = enhancedMethods
            .groupBy { it.metrics.nodeType }
            .mapValues { it.value.size }
        
        val layerDistribution = enhancedClasses
            .groupBy { it.layer }
            .mapValues { it.value.size }
        
        val callTypeDistribution = enhancedEdges
            .groupBy { it.callType }
            .mapValues { it.value.size }
        
        val crossDomainCallsCount = enhancedEdges.count { it.isCrossDomain }
        val crossLayerCallsCount = enhancedEdges.count { it.isCrossLayer }
        
        val avgMethodsPerClass = if (enhancedClasses.isNotEmpty()) {
            enhancedMethods.size.toDouble() / enhancedClasses.size
        } else 0.0
        
        return GraphStatistics(
            totalClasses = enhancedClasses.size,
            totalMethods = enhancedMethods.size,
            totalEdges = enhancedEdges.size,
            layerDistribution = layerDistribution,
            callTypeDistribution = callTypeDistribution,
            avgMethodsPerClass = avgMethodsPerClass,
            businessDomainDistribution = businessDomainDistribution,
            nodeTypeDistribution = nodeTypeDistribution,
            crossDomainCallsCount = crossDomainCallsCount,
            crossLayerCallsCount = crossLayerCallsCount
        )
    }
    
    fun getClassById(id: String): EnhancedClassBlock? = enhancedClasses.find { it.id == id }
    fun getMethodById(id: String): EnhancedMethodNode? = enhancedMethods.find { it.id == id }
    
    fun getMethodsByClass(classId: String): List<EnhancedMethodNode> = 
        enhancedMethods.filter { it.classId == classId }
    
    fun getOutgoingEdges(methodId: String): List<EnhancedCallEdge> = 
        enhancedEdges.filter { it.fromMethodId == methodId }
    
    fun getIncomingEdges(methodId: String): List<EnhancedCallEdge> = 
        enhancedEdges.filter { it.toMethodId == methodId }
        
    fun getClassesByDomain(domain: BusinessDomain): List<EnhancedClassBlock> =
        enhancedClasses.filter { it.businessDomain == domain }
        
    fun getMethodsByNodeType(nodeType: NodeType): List<EnhancedMethodNode> =
        enhancedMethods.filter { it.metrics.nodeType == nodeType }
        
    fun getCrossDomainEdges(): List<EnhancedCallEdge> =
        enhancedEdges.filter { it.isCrossDomain }
        
    fun getCrossLayerEdges(): List<EnhancedCallEdge> =
        enhancedEdges.filter { it.isCrossLayer }
}