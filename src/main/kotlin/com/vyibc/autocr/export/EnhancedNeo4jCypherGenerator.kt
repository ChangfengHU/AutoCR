package com.vyibc.autocr.export

import com.vyibc.autocr.model.*
import com.vyibc.autocr.service.EnhancedKnowledgeGraph
import java.text.SimpleDateFormat
import java.util.*

/**
 * 增强的 Neo4j Cypher 语句生成器
 * 支持业务域和节点度量信息
 */
class EnhancedNeo4jCypherGenerator {
    
    fun generateEnhancedCypherScript(graph: EnhancedKnowledgeGraph): String {
        val script = StringBuilder()
        
        // 添加脚本头部
        addEnhancedHeader(script, graph)
        
        // 清理现有数据
        addCleanupCommands(script)
        
        // 创建索引和约束
        addEnhancedIndexes(script)
        addEnhancedConstraints(script)
        
        // 创建业务域节点
        addBusinessDomainNodes(script)
        
        // 创建增强的类节点
        addEnhancedClassNodes(script, graph.enhancedClasses)
        
        // 创建增强的方法节点
        addEnhancedMethodNodes(script, graph.enhancedMethods)
        
        // 创建关系
        addContainsRelationships(script)
        addEnhancedCallRelationships(script, graph.enhancedEdges)
        addInheritanceRelationships(script, graph.enhancedClasses)
        addBusinessDomainRelationships(script)
        
        // 添加增强的统计查询
        addEnhancedStatisticsQueries(script)
        
        return script.toString()
    }
    
    private fun addEnhancedHeader(script: StringBuilder, graph: EnhancedKnowledgeGraph) {
        val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(Date())
        val stats = graph.getEnhancedStatistics()
        
        script.appendLine("// ===============================")
        script.appendLine("// AutoCR Enhanced Knowledge Graph - Neo4j Import Script")
        script.appendLine("// Generated at: $timestamp")
        script.appendLine("// Project: ${graph.metadata.projectName}")
        script.appendLine("// Classes: ${graph.enhancedClasses.size}")
        script.appendLine("// Methods: ${graph.enhancedMethods.size}")
        script.appendLine("// Call Relations: ${graph.enhancedEdges.size}")
        script.appendLine("// Business Domains: ${stats.businessDomainDistribution.size}")
        script.appendLine("// Cross Domain Calls: ${stats.crossDomainCallsCount}")
        script.appendLine("// Cross Layer Calls: ${stats.crossLayerCallsCount}")
        script.appendLine("// ===============================")
        script.appendLine()
    }
    
    private fun addCleanupCommands(script: StringBuilder) {
        script.appendLine("// 清理现有数据")
        script.appendLine("MATCH (n) DETACH DELETE n;")
        script.appendLine()
    }
    
    private fun addEnhancedIndexes(script: StringBuilder) {
        script.appendLine("// 创建增强索引以提高查询性能")
        script.appendLine("CREATE INDEX class_id_index IF NOT EXISTS FOR (c:Class) ON (c.id);")
        script.appendLine("CREATE INDEX method_id_index IF NOT EXISTS FOR (m:Method) ON (m.id);")
        script.appendLine("CREATE INDEX class_name_index IF NOT EXISTS FOR (c:Class) ON (c.name);")
        script.appendLine("CREATE INDEX method_name_index IF NOT EXISTS FOR (m:Method) ON (m.name);")
        script.appendLine("CREATE INDEX layer_index IF NOT EXISTS FOR (c:Class) ON (c.layer);")
        script.appendLine("CREATE INDEX package_index IF NOT EXISTS FOR (c:Class) ON (c.package);")
        script.appendLine()
        script.appendLine("// 业务域相关索引")
        script.appendLine("CREATE INDEX business_domain_index IF NOT EXISTS FOR (c:Class) ON (c.businessDomain);")
        script.appendLine("CREATE INDEX domain_confidence_index IF NOT EXISTS FOR (c:Class) ON (c.domainConfidence);")
        script.appendLine("CREATE INDEX business_domain_name_index IF NOT EXISTS FOR (bd:BusinessDomain) ON (bd.name);")
        script.appendLine()
        script.appendLine("// 节点度量索引")
        script.appendLine("CREATE INDEX node_type_index IF NOT EXISTS FOR (m:Method) ON (m.nodeType);")
        script.appendLine("CREATE INDEX in_degree_index IF NOT EXISTS FOR (m:Method) ON (m.inDegree);")
        script.appendLine("CREATE INDEX out_degree_index IF NOT EXISTS FOR (m:Method) ON (m.outDegree);")
        script.appendLine("CREATE INDEX business_importance_index IF NOT EXISTS FOR (m:Method) ON (m.businessImportance);")
        script.appendLine("CREATE INDEX centrality_score_index IF NOT EXISTS FOR (m:Method) ON (m.centralityScore);")
        script.appendLine()
        script.appendLine("// 调用关系索引")
        script.appendLine("CREATE INDEX cross_domain_index IF NOT EXISTS FOR ()-[r:CALLS]-() ON (r.isCrossDomain);")
        script.appendLine("CREATE INDEX cross_layer_index IF NOT EXISTS FOR ()-[r:CALLS]-() ON (r.isCrossLayer);")
        script.appendLine("CREATE INDEX business_weight_index IF NOT EXISTS FOR ()-[r:CALLS]-() ON (r.businessWeight);")
        script.appendLine()
    }
    
    private fun addEnhancedConstraints(script: StringBuilder) {
        script.appendLine("// 创建唯一性约束")
        script.appendLine("CREATE CONSTRAINT class_id_unique IF NOT EXISTS FOR (c:Class) REQUIRE c.id IS UNIQUE;")
        script.appendLine("CREATE CONSTRAINT method_id_unique IF NOT EXISTS FOR (m:Method) REQUIRE m.id IS UNIQUE;")
        script.appendLine("CREATE CONSTRAINT business_domain_name_unique IF NOT EXISTS FOR (bd:BusinessDomain) REQUIRE bd.name IS UNIQUE;")
        script.appendLine()
    }
    
    private fun addBusinessDomainNodes(script: StringBuilder) {
        script.appendLine("// 创建业务域节点")
        script.appendLine("WITH [")
        
        BusinessDomain.values().forEachIndexed { index, domain ->
            val comma = if (index < BusinessDomain.values().size - 1) "," else ""
            script.appendLine("  {")
            script.appendLine("    name: ${escapeString(domain.name)},")
            script.appendLine("    displayName: ${escapeString(domain.displayName)},")
            script.appendLine("    emoji: ${escapeString(domain.emoji)}")
            script.appendLine("  }$comma")
        }
        
        script.appendLine("] AS domains")
        script.appendLine("UNWIND domains AS domain")
        script.appendLine("CREATE (:BusinessDomain {")
        script.appendLine("  name: domain.name,")
        script.appendLine("  displayName: domain.displayName,")
        script.appendLine("  emoji: domain.emoji")
        script.appendLine("});")
        script.appendLine()
    }
    
    private fun addEnhancedClassNodes(script: StringBuilder, classes: List<EnhancedClassBlock>) {
        script.appendLine("// 创建增强的类节点")
        
        classes.chunked(50).forEachIndexed { chunkIndex, chunk ->
            script.appendLine("// 类批次 ${chunkIndex + 1}")
            script.appendLine("WITH [")
            
            chunk.forEachIndexed { index, classBlock ->
                val comma = if (index < chunk.size - 1) "," else ""
                script.appendLine("  {")
                script.appendLine("    id: ${escapeString(classBlock.id)},")
                script.appendLine("    name: ${escapeString(classBlock.name)},")
                script.appendLine("    qualifiedName: ${escapeString(classBlock.qualifiedName)},")
                script.appendLine("    package: ${escapeString(classBlock.packageName)},")
                script.appendLine("    layer: ${escapeString(classBlock.layer.name)},")
                script.appendLine("    layerDisplay: ${escapeString(classBlock.layer.displayName)},")
                script.appendLine("    layerEmoji: ${escapeString(classBlock.layer.emoji)},")
                script.appendLine("    annotations: ${escapeStringArray(classBlock.annotations)},")
                script.appendLine("    superClass: ${escapeString(classBlock.superClass ?: "")},")
                script.appendLine("    interfaces: ${escapeStringArray(classBlock.interfaces)},")
                script.appendLine("    isAbstract: ${classBlock.isAbstract},")
                script.appendLine("    isInterface: ${classBlock.isInterface},")
                script.appendLine("    methodCount: ${classBlock.methodCount},")
                script.appendLine("    filePath: ${escapeString(classBlock.filePath)},")
                script.appendLine("    businessDomain: ${escapeString(classBlock.businessDomain.name)},")
                script.appendLine("    businessDomainDisplay: ${escapeString(classBlock.businessDomain.displayName)},")
                script.appendLine("    businessDomainEmoji: ${escapeString(classBlock.businessDomain.emoji)},")
                script.appendLine("    domainConfidence: ${classBlock.domainConfidence},")
                script.appendLine("    domainReasons: ${escapeStringArray(classBlock.domainReasons)}")
                script.appendLine("  }$comma")
            }
            
            script.appendLine("] AS classes")
            script.appendLine("UNWIND classes AS class")
            script.appendLine("CREATE (:Class {")
            script.appendLine("  id: class.id,")
            script.appendLine("  name: class.name,")
            script.appendLine("  qualifiedName: class.qualifiedName,")
            script.appendLine("  package: class.package,")
            script.appendLine("  layer: class.layer,")
            script.appendLine("  layerDisplay: class.layerDisplay,")
            script.appendLine("  layerEmoji: class.layerEmoji,")
            script.appendLine("  annotations: class.annotations,")
            script.appendLine("  superClass: class.superClass,")
            script.appendLine("  interfaces: class.interfaces,")
            script.appendLine("  isAbstract: class.isAbstract,")
            script.appendLine("  isInterface: class.isInterface,")
            script.appendLine("  methodCount: class.methodCount,")
            script.appendLine("  filePath: class.filePath,")
            script.appendLine("  businessDomain: class.businessDomain,")
            script.appendLine("  businessDomainDisplay: class.businessDomainDisplay,")
            script.appendLine("  businessDomainEmoji: class.businessDomainEmoji,")
            script.appendLine("  domainConfidence: class.domainConfidence,")
            script.appendLine("  domainReasons: class.domainReasons")
            script.appendLine("});")
            script.appendLine()
        }
    }
    
    private fun addEnhancedMethodNodes(script: StringBuilder, methods: List<EnhancedMethodNode>) {
        script.appendLine("// 创建增强的方法节点")
        
        methods.chunked(50).forEachIndexed { chunkIndex, chunk ->
            script.appendLine("// 方法批次 ${chunkIndex + 1}")
            script.appendLine("WITH [")
            
            chunk.forEachIndexed { index, method ->
                val comma = if (index < chunk.size - 1) "," else ""
                val paramTypes = method.parameters.map { it.type }
                val paramNames = method.parameters.map { it.name }
                
                script.appendLine("  {")
                script.appendLine("    id: ${escapeString(method.id)},")
                script.appendLine("    name: ${escapeString(method.name)},")
                script.appendLine("    signature: ${escapeString(method.signature)},")
                script.appendLine("    classId: ${escapeString(method.classId)},")
                script.appendLine("    returnType: ${escapeString(method.returnType)},")
                script.appendLine("    parameterTypes: ${escapeStringArray(paramTypes)},")
                script.appendLine("    parameterNames: ${escapeStringArray(paramNames)},")
                script.appendLine("    modifiers: ${escapeStringArray(method.modifiers.toList())},")
                script.appendLine("    lineNumber: ${method.lineNumber},")
                script.appendLine("    isConstructor: ${method.isConstructor},")
                script.appendLine("    isStatic: ${method.isStatic},")
                script.appendLine("    isPrivate: ${method.isPrivate},")
                script.appendLine("    isPublic: ${method.isPublic},")
                script.appendLine("    isAbstract: ${method.isAbstract},")
                script.appendLine("    visibility: ${escapeString(method.getVisibility())},")
                script.appendLine("    inDegree: ${method.metrics.inDegree},")
                script.appendLine("    outDegree: ${method.metrics.outDegree},")
                script.appendLine("    nodeType: ${escapeString(method.metrics.nodeType.name)},")
                script.appendLine("    nodeTypeDisplay: ${escapeString(method.metrics.nodeType.displayName)},")
                script.appendLine("    nodeTypeEmoji: ${escapeString(method.metrics.nodeType.emoji)},")
                script.appendLine("    businessImportance: ${method.metrics.businessImportance},")
                script.appendLine("    centralityScore: ${method.metrics.centralityScore}")
                script.appendLine("  }$comma")
            }
            
            script.appendLine("] AS methods")
            script.appendLine("UNWIND methods AS method")
            script.appendLine("CREATE (:Method {")
            script.appendLine("  id: method.id,")
            script.appendLine("  name: method.name,")
            script.appendLine("  signature: method.signature,")
            script.appendLine("  classId: method.classId,")
            script.appendLine("  returnType: method.returnType,")
            script.appendLine("  parameterTypes: method.parameterTypes,")
            script.appendLine("  parameterNames: method.parameterNames,")
            script.appendLine("  modifiers: method.modifiers,")
            script.appendLine("  lineNumber: method.lineNumber,")
            script.appendLine("  isConstructor: method.isConstructor,")
            script.appendLine("  isStatic: method.isStatic,")
            script.appendLine("  isPrivate: method.isPrivate,")
            script.appendLine("  isPublic: method.isPublic,")
            script.appendLine("  isAbstract: method.isAbstract,")
            script.appendLine("  visibility: method.visibility,")
            script.appendLine("  inDegree: method.inDegree,")
            script.appendLine("  outDegree: method.outDegree,")
            script.appendLine("  nodeType: method.nodeType,")
            script.appendLine("  nodeTypeDisplay: method.nodeTypeDisplay,")
            script.appendLine("  nodeTypeEmoji: method.nodeTypeEmoji,")
            script.appendLine("  businessImportance: method.businessImportance,")
            script.appendLine("  centralityScore: method.centralityScore")
            script.appendLine("});")
            script.appendLine()
        }
    }
    
    private fun addContainsRelationships(script: StringBuilder) {
        script.appendLine("// 创建包含关系 (Class)-[:CONTAINS]->(Method)")
        script.appendLine("MATCH (c:Class), (m:Method)")
        script.appendLine("WHERE c.id = m.classId")
        script.appendLine("CREATE (c)-[:CONTAINS]->(m);")
        script.appendLine()
    }
    
    private fun addEnhancedCallRelationships(script: StringBuilder, edges: List<EnhancedCallEdge>) {
        if (edges.isEmpty()) return
        
        script.appendLine("// 创建增强的调用关系 (Method)-[:CALLS]->(Method)")
        
        edges.chunked(100).forEachIndexed { chunkIndex, chunk ->
            script.appendLine("// 调用关系批次 ${chunkIndex + 1}")
            script.appendLine("WITH [")
            
            chunk.forEachIndexed { index, edge ->
                val comma = if (index < chunk.size - 1) "," else ""
                script.appendLine("  {")
                script.appendLine("    fromId: ${escapeString(edge.fromMethodId)},")
                script.appendLine("    toId: ${escapeString(edge.toMethodId)},")
                script.appendLine("    fromClass: ${escapeString(edge.fromClassId)},")
                script.appendLine("    toClass: ${escapeString(edge.toClassId)},")
                script.appendLine("    callType: ${escapeString(edge.callType.name)},")
                script.appendLine("    callTypeDisplay: ${escapeString(edge.callType.displayName)},")
                script.appendLine("    lineNumber: ${edge.lineNumber},")
                script.appendLine("    confidence: ${edge.confidence},")
                script.appendLine("    isCrossDomain: ${edge.isCrossDomain},")
                script.appendLine("    fromDomain: ${escapeString(edge.fromDomain.name)},")
                script.appendLine("    toDomain: ${escapeString(edge.toDomain.name)},")
                script.appendLine("    fromDomainDisplay: ${escapeString(edge.fromDomain.displayName)},")
                script.appendLine("    toDomainDisplay: ${escapeString(edge.toDomain.displayName)},")
                script.appendLine("    isCrossLayer: ${edge.isCrossLayer},")
                script.appendLine("    fromLayer: ${escapeString(edge.fromLayer.name)},")
                script.appendLine("    toLayer: ${escapeString(edge.toLayer.name)},")
                script.appendLine("    fromLayerDisplay: ${escapeString(edge.fromLayer.displayName)},")
                script.appendLine("    toLayerDisplay: ${escapeString(edge.toLayer.displayName)},")
                script.appendLine("    businessWeight: ${edge.businessWeight}")
                script.appendLine("  }$comma")
            }
            
            script.appendLine("] AS calls")
            script.appendLine("UNWIND calls AS call")
            script.appendLine("MATCH (from:Method {id: call.fromId})")
            script.appendLine("MATCH (to:Method {id: call.toId})")
            script.appendLine("CREATE (from)-[:CALLS {")
            script.appendLine("  fromClass: call.fromClass,")
            script.appendLine("  toClass: call.toClass,")
            script.appendLine("  callType: call.callType,")
            script.appendLine("  callTypeDisplay: call.callTypeDisplay,")
            script.appendLine("  lineNumber: call.lineNumber,")
            script.appendLine("  confidence: call.confidence,")
            script.appendLine("  isCrossDomain: call.isCrossDomain,")
            script.appendLine("  fromDomain: call.fromDomain,")
            script.appendLine("  toDomain: call.toDomain,")
            script.appendLine("  fromDomainDisplay: call.fromDomainDisplay,")
            script.appendLine("  toDomainDisplay: call.toDomainDisplay,")
            script.appendLine("  isCrossLayer: call.isCrossLayer,")
            script.appendLine("  fromLayer: call.fromLayer,")
            script.appendLine("  toLayer: call.toLayer,")
            script.appendLine("  fromLayerDisplay: call.fromLayerDisplay,")
            script.appendLine("  toLayerDisplay: call.toLayerDisplay,")
            script.appendLine("  businessWeight: call.businessWeight")
            script.appendLine("}]->(to);")
            script.appendLine()
        }
    }
    
    private fun addInheritanceRelationships(script: StringBuilder, classes: List<EnhancedClassBlock>) {
        script.appendLine("// 创建继承关系")
        
        val inheritanceRelations = classes.filter { !it.superClass.isNullOrEmpty() }
        if (inheritanceRelations.isNotEmpty()) {
            script.appendLine("WITH [")
            inheritanceRelations.forEachIndexed { index, classBlock ->
                val comma = if (index < inheritanceRelations.size - 1) "," else ""
                script.appendLine("  {child: ${escapeString(classBlock.id)}, parent: ${escapeString(classBlock.superClass!!)}}$comma")
            }
            script.appendLine("] AS inheritances")
            script.appendLine("UNWIND inheritances AS inheritance")
            script.appendLine("MATCH (child:Class {id: inheritance.child})")
            script.appendLine("MATCH (parent:Class {id: inheritance.parent})")
            script.appendLine("CREATE (child)-[:EXTENDS]->(parent);")
            script.appendLine()
        }
        
        // 接口实现关系
        val implementationRelations = classes.filter { it.interfaces.isNotEmpty() }
        if (implementationRelations.isNotEmpty()) {
            script.appendLine("// 创建接口实现关系")
            implementationRelations.forEach { classBlock ->
                classBlock.interfaces.forEach { interfaceName ->
                    script.appendLine("MATCH (impl:Class {id: ${escapeString(classBlock.id)}})")
                    script.appendLine("MATCH (iface:Class {id: ${escapeString(interfaceName)}})")
                    script.appendLine("CREATE (impl)-[:IMPLEMENTS]->(iface);")
                }
            }
            script.appendLine()
        }
    }
    
    private fun addBusinessDomainRelationships(script: StringBuilder) {
        script.appendLine("// 创建类与业务域的关系")
        script.appendLine("MATCH (c:Class), (bd:BusinessDomain)")
        script.appendLine("WHERE c.businessDomain = bd.name")
        script.appendLine("CREATE (c)-[:BELONGS_TO {confidence: c.domainConfidence}]->(bd);")
        script.appendLine()
    }
    
    private fun addEnhancedStatisticsQueries(script: StringBuilder) {
        script.appendLine("// ===============================")
        script.appendLine("// 增强统计查询（可选执行）")
        script.appendLine("// ===============================")
        script.appendLine()
        
        script.appendLine("// 1. 总体统计")
        script.appendLine("// MATCH (c:Class) RETURN 'Classes' as Type, count(c) as Count")
        script.appendLine("// UNION")
        script.appendLine("// MATCH (m:Method) RETURN 'Methods' as Type, count(m) as Count")
        script.appendLine("// UNION") 
        script.appendLine("// MATCH ()-[r:CALLS]->() RETURN 'Calls' as Type, count(r) as Count")
        script.appendLine("// UNION")
        script.appendLine("// MATCH (bd:BusinessDomain) RETURN 'Business Domains' as Type, count(bd) as Count;")
        script.appendLine()
        
        script.appendLine("// 2. 业务域分布")
        script.appendLine("// MATCH (c:Class)-[:BELONGS_TO]->(bd:BusinessDomain)")
        script.appendLine("// RETURN bd.emoji + ' ' + bd.displayName as BusinessDomain, count(c) as ClassCount")
        script.appendLine("// ORDER BY ClassCount DESC;")
        script.appendLine()
        
        script.appendLine("// 3. 节点类型分布")
        script.appendLine("// MATCH (m:Method)")
        script.appendLine("// RETURN m.nodeTypeEmoji + ' ' + m.nodeTypeDisplay as NodeType, count(m) as MethodCount")
        script.appendLine("// ORDER BY MethodCount DESC;")
        script.appendLine()
        
        script.appendLine("// 4. 跨域调用分析")
        script.appendLine("// MATCH ()-[r:CALLS]->() WHERE r.isCrossDomain = true")
        script.appendLine("// RETURN r.fromDomainDisplay + ' → ' + r.toDomainDisplay as CrossDomainCall, count(r) as CallCount")
        script.appendLine("// ORDER BY CallCount DESC")
        script.appendLine("// LIMIT 10;")
        script.appendLine()
        
        script.appendLine("// 5. 跨层调用分析")
        script.appendLine("// MATCH ()-[r:CALLS]->() WHERE r.isCrossLayer = true")
        script.appendLine("// RETURN r.fromLayerDisplay + ' → ' + r.toLayerDisplay as CrossLayerCall, count(r) as CallCount")
        script.appendLine("// ORDER BY CallCount DESC")
        script.appendLine("// LIMIT 10;")
        script.appendLine()
        
        script.appendLine("// 6. 最重要的方法（业务重要性排序）")
        script.appendLine("// MATCH (m:Method)")
        script.appendLine("// RETURN m.name, m.signature, m.businessImportance, m.centralityScore, m.nodeTypeDisplay")
        script.appendLine("// ORDER BY m.businessImportance DESC, m.centralityScore DESC")
        script.appendLine("// LIMIT 20;")
        script.appendLine()
        
        script.appendLine("// 7. 根节点分析（入口点）")
        script.appendLine("// MATCH (m:Method) WHERE m.nodeType = 'ROOT'")
        script.appendLine("// MATCH (c:Class)-[:CONTAINS]->(m)")
        script.appendLine("// RETURN c.businessDomainDisplay, c.layerDisplay, m.name, m.outDegree")
        script.appendLine("// ORDER BY m.outDegree DESC")
        script.appendLine("// LIMIT 15;")
        script.appendLine()
        
        script.appendLine("// 8. 叶节点分析（终端点）")
        script.appendLine("// MATCH (m:Method) WHERE m.nodeType = 'LEAF'")
        script.appendLine("// MATCH (c:Class)-[:CONTAINS]->(m)")
        script.appendLine("// RETURN c.businessDomainDisplay, c.layerDisplay, m.name, m.inDegree")
        script.appendLine("// ORDER BY m.inDegree DESC")
        script.appendLine("// LIMIT 15;")
        script.appendLine()
        
        script.appendLine("// 9. 业务域置信度分析")
        script.appendLine("// MATCH (c:Class)-[r:BELONGS_TO]->(bd:BusinessDomain)")
        script.appendLine("// RETURN bd.displayName, avg(r.confidence) as AvgConfidence, min(r.confidence) as MinConfidence, max(r.confidence) as MaxConfidence")
        script.appendLine("// ORDER BY AvgConfidence DESC;")
        script.appendLine()
        
        script.appendLine("// 10. 高权重调用关系分析")
        script.appendLine("// MATCH (from:Method)-[r:CALLS]->(to:Method)")
        script.appendLine("// WHERE r.businessWeight > 2.0")
        script.appendLine("// MATCH (fromClass:Class)-[:CONTAINS]->(from)")
        script.appendLine("// MATCH (toClass:Class)-[:CONTAINS]->(to)")
        script.appendLine("// RETURN fromClass.name + '.' + from.name as FromMethod,")
        script.appendLine("//        toClass.name + '.' + to.name as ToMethod,")
        script.appendLine("//        r.businessWeight, r.isCrossDomain, r.isCrossLayer")
        script.appendLine("// ORDER BY r.businessWeight DESC")
        script.appendLine("// LIMIT 20;")
        script.appendLine()
    }
    
    private fun escapeString(value: String?): String {
        if (value == null) return "''"
        return "'" + value.replace("\\", "\\\\").replace("'", "\\'") + "'"
    }
    
    private fun escapeStringArray(list: List<String>): String {
        val escaped = list.map { escapeString(it) }
        return "[" + escaped.joinToString(", ") + "]"
    }
}