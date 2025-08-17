package com.vyibc.autocr.model

/**
 * 层级类型枚举
 */
enum class LayerType(val displayName: String, val emoji: String) {
    CONTROLLER("Controller层", "🎮"),
    SERVICE("Service层", "⚙️"),
    MAPPER("Mapper/DAO层", "🗄️"),
    REPOSITORY("Repository层", "💾"),
    UTIL("工具类", "🔧"),
    ENTITY("实体类", "📦"),
    CONFIG("配置类", "⚙️"),
    COMPONENT("组件", "🔗"),
    UNKNOWN("未分类", "❓")
}

/**
 * 调用类型
 */
enum class CallType(val displayName: String) {
    DIRECT("直接调用"),
    INTERFACE("接口调用"),
    INHERITANCE("继承调用"),
    STATIC("静态调用"),
    REFLECTION("反射调用"),
    ASYNC("异步调用"),
    LAMBDA("Lambda表达式"),
    METHOD_REFERENCE("方法引用")
}

/**
 * 类区块
 */
data class ClassBlock(
    val id: String,
    val name: String,
    val qualifiedName: String,
    val packageName: String,
    val layer: LayerType,
    val annotations: List<String>,
    val superClass: String?,
    val interfaces: List<String>,
    val isAbstract: Boolean,
    val isInterface: Boolean,
    val methodCount: Int,
    val filePath: String
) {
    fun toNeo4jId(): String = "class_${id.replace(".", "_").replace("$", "_")}"
}

/**
 * 方法节点
 */
data class MethodNode(
    val id: String,
    val name: String,
    val signature: String,
    val classId: String,
    val returnType: String,
    val parameters: List<Parameter>,
    val modifiers: Set<String>,
    val lineNumber: Int,
    val isConstructor: Boolean,
    val isStatic: Boolean,
    val isPrivate: Boolean,
    val isPublic: Boolean,
    val isAbstract: Boolean
) {
    fun toNeo4jId(): String = "method_${id.replace(".", "_").replace("$", "_").replace("(", "_").replace(")", "_").replace(",", "_").replace(" ", "_")}"
    
    fun getVisibility(): String = when {
        isPublic -> "public"
        isPrivate -> "private"
        modifiers.contains("protected") -> "protected"
        else -> "package"
    }
}

/**
 * 方法参数
 */
data class Parameter(
    val name: String,
    val type: String,
    val isVarArgs: Boolean = false
)

/**
 * 调用边
 */
data class CallEdge(
    val id: String,
    val fromMethodId: String,
    val toMethodId: String,
    val fromClassId: String,
    val toClassId: String,
    val callType: CallType,
    val lineNumber: Int,
    val confidence: Float = 1.0f
) {
    fun toNeo4jId(): String = "call_${id.replace(".", "_").replace("$", "_")}"
}

/**
 * 知识图谱
 */
data class KnowledgeGraph(
    val classes: MutableList<ClassBlock> = mutableListOf(),
    val methods: MutableList<MethodNode> = mutableListOf(),
    val edges: MutableList<CallEdge> = mutableListOf(),
    val metadata: GraphMetadata = GraphMetadata()
) {
    fun addClass(classBlock: ClassBlock) {
        classes.removeIf { it.id == classBlock.id }
        classes.add(classBlock)
    }
    
    fun addMethod(method: MethodNode) {
        methods.removeIf { it.id == method.id }
        methods.add(method)
    }
    
    fun addEdge(edge: CallEdge) {
        edges.removeIf { it.id == edge.id }
        edges.add(edge)
    }
    
    fun getClassById(id: String): ClassBlock? = classes.find { it.id == id }
    fun getMethodById(id: String): MethodNode? = methods.find { it.id == id }
    
    fun getMethodsByClass(classId: String): List<MethodNode> = 
        methods.filter { it.classId == classId }
    
    fun getOutgoingEdges(methodId: String): List<CallEdge> = 
        edges.filter { it.fromMethodId == methodId }
    
    fun getIncomingEdges(methodId: String): List<CallEdge> = 
        edges.filter { it.toMethodId == methodId }
        
    fun getClassesByLayer(layer: LayerType): List<ClassBlock> =
        classes.filter { it.layer == layer }
        
    fun getStatistics(): GraphStatistics {
        val layerStats = LayerType.values().associateWith { layer ->
            classes.count { it.layer == layer }
        }
        
        val callTypeStats = CallType.values().associateWith { type ->
            edges.count { it.callType == type }
        }
        
        return GraphStatistics(
            totalClasses = classes.size,
            totalMethods = methods.size,
            totalEdges = edges.size,
            layerDistribution = layerStats,
            callTypeDistribution = callTypeStats,
            avgMethodsPerClass = if (classes.isNotEmpty()) methods.size.toDouble() / classes.size else 0.0
        )
    }
}

/**
 * 图谱元数据
 */
data class GraphMetadata(
    val projectName: String = "",
    val buildTime: Long = System.currentTimeMillis(),
    val version: String = "1.0.0",
    val description: String = "AutoCR Knowledge Graph"
)

/**
 * 业务域类型
 */
enum class BusinessDomain(val displayName: String, val emoji: String) {
    USER("用户业务", "👤"),
    ORDER("订单业务", "📋"),
    PRODUCT("产品业务", "📦"),
    PAYMENT("支付业务", "💰"),
    AUTH("认证授权", "🔐"),
    SYSTEM("系统管理", "⚙️"),
    REPORT("报表分析", "📊"),
    MESSAGE("消息通知", "📬"),
    FILE("文件管理", "📁"),
    CONFIG("配置管理", "🔧"),
    UNKNOWN("未分类", "❓")
}

/**
 * 节点类型（基于调用关系）
 */
enum class NodeType(val displayName: String, val emoji: String) {
    ROOT("根节点", "🌱"),      // 只调用别人，不被调用（叶子节点/起始节点）
    INTERMEDIATE("中间节点", "🔗"), // 既调用别人也被别人调用
    LEAF("叶节点", "🍃")       // 只被调用，不调用别人（终端节点）
}

/**
 * 业务域分析结果
 */
data class BusinessDomainAnalysis(
    val domain: BusinessDomain,
    val confidence: Float,
    val reasons: List<String>
)

/**
 * 节点度量信息
 */
data class NodeMetrics(
    val inDegree: Int,    // 入度：被调用次数
    val outDegree: Int,   // 出度：调用别人次数
    val nodeType: NodeType,
    val businessImportance: Float, // 业务重要性评分
    val centralityScore: Float     // 中心性评分
)

/**
 * 增强的类区块（添加业务域信息）
 */
data class EnhancedClassBlock(
    val id: String,
    val name: String,
    val qualifiedName: String,
    val packageName: String,
    val layer: LayerType,
    val annotations: List<String>,
    val superClass: String?,
    val interfaces: List<String>,
    val isAbstract: Boolean,
    val isInterface: Boolean,
    val methodCount: Int,
    val filePath: String,
    val businessDomain: BusinessDomain,
    val domainConfidence: Float,
    val domainReasons: List<String>
) {
    fun toNeo4jId(): String = "class_${id.replace(".", "_").replace("$", "_")}"
    
    companion object {
        fun fromClassBlock(classBlock: ClassBlock, businessAnalysis: BusinessDomainAnalysis): EnhancedClassBlock {
            return EnhancedClassBlock(
                id = classBlock.id,
                name = classBlock.name,
                qualifiedName = classBlock.qualifiedName,
                packageName = classBlock.packageName,
                layer = classBlock.layer,
                annotations = classBlock.annotations,
                superClass = classBlock.superClass,
                interfaces = classBlock.interfaces,
                isAbstract = classBlock.isAbstract,
                isInterface = classBlock.isInterface,
                methodCount = classBlock.methodCount,
                filePath = classBlock.filePath,
                businessDomain = businessAnalysis.domain,
                domainConfidence = businessAnalysis.confidence,
                domainReasons = businessAnalysis.reasons
            )
        }
    }
}

/**
 * 增强的方法节点（添加度量信息）
 */
data class EnhancedMethodNode(
    val id: String,
    val name: String,
    val signature: String,
    val classId: String,
    val returnType: String,
    val parameters: List<Parameter>,
    val modifiers: Set<String>,
    val lineNumber: Int,
    val isConstructor: Boolean,
    val isStatic: Boolean,
    val isPrivate: Boolean,
    val isPublic: Boolean,
    val isAbstract: Boolean,
    val metrics: NodeMetrics
) {
    fun toNeo4jId(): String = "method_${id.replace(".", "_").replace("$", "_").replace("(", "_").replace(")", "_").replace(",", "_").replace(" ", "_")}"
    
    fun getVisibility(): String = when {
        isPublic -> "public"
        isPrivate -> "private"
        modifiers.contains("protected") -> "protected"
        else -> "package"
    }
    
    companion object {
        fun fromMethodNode(methodNode: MethodNode, metrics: NodeMetrics): EnhancedMethodNode {
            return EnhancedMethodNode(
                id = methodNode.id,
                name = methodNode.name,
                signature = methodNode.signature,
                classId = methodNode.classId,
                returnType = methodNode.returnType,
                parameters = methodNode.parameters,
                modifiers = methodNode.modifiers,
                lineNumber = methodNode.lineNumber,
                isConstructor = methodNode.isConstructor,
                isStatic = methodNode.isStatic,
                isPrivate = methodNode.isPrivate,
                isPublic = methodNode.isPublic,
                isAbstract = methodNode.isAbstract,
                metrics = metrics
            )
        }
    }
}

/**
 * 增强的调用边（添加业务域跨越信息）
 */
data class EnhancedCallEdge(
    val id: String,
    val fromMethodId: String,
    val toMethodId: String,
    val fromClassId: String,
    val toClassId: String,
    val callType: CallType,
    val lineNumber: Int,
    val confidence: Float = 1.0f,
    val isCrossDomain: Boolean,        // 是否跨业务域调用
    val fromDomain: BusinessDomain,
    val toDomain: BusinessDomain,
    val isCrossLayer: Boolean,         // 是否跨层调用
    val fromLayer: LayerType,
    val toLayer: LayerType,
    val businessWeight: Float          // 业务权重
) {
    fun toNeo4jId(): String = "call_${id.replace(".", "_").replace("$", "_")}"
    
    companion object {
        fun fromCallEdge(
            callEdge: CallEdge, 
            fromClass: EnhancedClassBlock,
            toClass: EnhancedClassBlock,
            businessWeight: Float
        ): EnhancedCallEdge {
            return EnhancedCallEdge(
                id = callEdge.id,
                fromMethodId = callEdge.fromMethodId,
                toMethodId = callEdge.toMethodId,
                fromClassId = callEdge.fromClassId,
                toClassId = callEdge.toClassId,
                callType = callEdge.callType,
                lineNumber = callEdge.lineNumber,
                confidence = callEdge.confidence,
                isCrossDomain = fromClass.businessDomain != toClass.businessDomain,
                fromDomain = fromClass.businessDomain,
                toDomain = toClass.businessDomain,
                isCrossLayer = fromClass.layer != toClass.layer,
                fromLayer = fromClass.layer,
                toLayer = toClass.layer,
                businessWeight = businessWeight
            )
        }
    }
}

/**
 * 图谱统计信息
 */
data class GraphStatistics(
    val totalClasses: Int,
    val totalMethods: Int,
    val totalEdges: Int,
    val layerDistribution: Map<LayerType, Int>,
    val callTypeDistribution: Map<CallType, Int>,
    val avgMethodsPerClass: Double,
    val businessDomainDistribution: Map<BusinessDomain, Int> = emptyMap(),
    val nodeTypeDistribution: Map<NodeType, Int> = emptyMap(),
    val crossDomainCallsCount: Int = 0,
    val crossLayerCallsCount: Int = 0
)