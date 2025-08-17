package com.vyibc.autocr.service

import com.vyibc.autocr.model.*
import org.slf4j.LoggerFactory
import java.util.concurrent.ConcurrentHashMap

/**
 * 业务域分析器
 * 负责识别类的业务域和计算节点度量信息
 */
class BusinessDomainAnalyzer {
    
    private val logger = LoggerFactory.getLogger(BusinessDomainAnalyzer::class.java)
    
    // 增强的业务域关键词映射 - 包含更多变体和同义词
    private val businessKeywords = mapOf(
        BusinessDomain.USER to listOf(
            // 英文关键词
            "user", "account", "profile", "member", "customer", "client", "person", "people",
            "employee", "staff", "visitor", "guest", "tenant", "subscriber", "participant",
            "identity", "credential", "session", "login", "signup", "registration",
            // 中文关键词
            "用户", "账户", "会员", "客户", "个人", "身份", "员工", "访客", "租户", "订阅者",
            "参与者", "凭证", "会话", "登录", "注册", "个人资料"
        ),
        BusinessDomain.ORDER to listOf(
            // 英文关键词
            "order", "purchase", "shopping", "cart", "checkout", "trade", "transaction", "deal",
            "buy", "sell", "sale", "booking", "reservation", "appointment", "contract",
            "invoice", "receipt", "billing", "settlement", "fulfillment", "shipment",
            // 中文关键词
            "订单", "购买", "交易", "下单", "结算", "购物车", "买卖", "销售", "预订",
            "预约", "合同", "发票", "收据", "账单", "履约", "发货"
        ),
        BusinessDomain.PRODUCT to listOf(
            // 英文关键词
            "product", "goods", "item", "catalog", "inventory", "stock", "commodity", "merchandise",
            "sku", "category", "brand", "model", "variant", "specification", "attribute",
            "price", "cost", "discount", "promotion", "coupon", "offer", "warehouse",
            // 中文关键词
            "产品", "商品", "物品", "库存", "货物", "商品目录", "品牌", "型号", "规格",
            "属性", "价格", "成本", "折扣", "促销", "优惠券", "仓库"
        ),
        BusinessDomain.PAYMENT to listOf(
            // 英文关键词
            "payment", "pay", "bill", "invoice", "refund", "wallet", "balance", "money", "cash",
            "credit", "debit", "transfer", "withdraw", "deposit", "charge", "fee", "commission",
            "alipay", "wechat", "paypal", "stripe", "bank", "card", "currency", "exchange",
            // 中文关键词
            "支付", "付款", "账单", "退款", "钱包", "余额", "金额", "现金", "信用",
            "借记", "转账", "提现", "充值", "手续费", "佣金", "支付宝", "微信", "银行卡", "货币"
        ),
        BusinessDomain.AUTH to listOf(
            // 英文关键词
            "auth", "authentication", "authorization", "login", "logout", "signin", "signout",
            "register", "permission", "role", "privilege", "access", "token", "jwt", "oauth",
            "security", "encrypt", "decrypt", "password", "captcha", "verify", "validate",
            // 中文关键词
            "认证", "授权", "登录", "注册", "权限", "角色", "特权", "访问", "令牌",
            "安全", "加密", "解密", "密码", "验证码", "验证", "校验"
        ),
        BusinessDomain.SYSTEM to listOf(
            // 英文关键词
            "system", "admin", "administrator", "manage", "management", "config", "configuration",
            "setting", "monitor", "monitoring", "log", "logging", "audit", "trace", "debug",
            "health", "status", "backup", "restore", "maintenance", "schedule", "job", "task",
            // 中文关键词
            "系统", "管理", "管理员", "配置", "设置", "监控", "日志", "审计", "追踪",
            "调试", "健康", "状态", "备份", "恢复", "维护", "调度", "任务"
        ),
        BusinessDomain.REPORT to listOf(
            // 英文关键词
            "report", "analysis", "analytics", "statistic", "statistics", "chart", "graph",
            "dashboard", "metric", "kpi", "indicator", "summary", "export", "excel", "pdf",
            "visualization", "trend", "forecast", "insight", "intelligence", "data", "bi",
            // 中文关键词
            "报表", "分析", "统计", "图表", "仪表板", "指标", "关键指标", "汇总",
            "导出", "可视化", "趋势", "预测", "洞察", "数据", "商业智能"
        ),
        BusinessDomain.MESSAGE to listOf(
            // 英文关键词
            "message", "notification", "notice", "alert", "remind", "mail", "email", "sms",
            "push", "broadcast", "announce", "communicate", "chat", "conversation", "comment",
            "feedback", "newsletter", "campaign", "template", "queue", "kafka", "mq",
            // 中文关键词
            "消息", "通知", "提醒", "邮件", "短信", "推送", "广播", "公告", "沟通",
            "聊天", "对话", "评论", "反馈", "时事通讯", "活动", "模板", "队列"
        ),
        BusinessDomain.FILE to listOf(
            // 英文关键词
            "file", "upload", "download", "document", "attachment", "storage", "media", "image",
            "video", "audio", "photo", "picture", "pdf", "excel", "word", "zip", "folder",
            "directory", "path", "url", "link", "oss", "cdn", "s3", "minio",
            // 中文关键词
            "文件", "上传", "下载", "文档", "附件", "存储", "媒体", "图片", "视频",
            "音频", "照片", "图像", "文件夹", "目录", "路径", "链接", "对象存储"
        ),
        BusinessDomain.CONFIG to listOf(
            // 英文关键词
            "config", "configuration", "property", "properties", "param", "parameter", "setting",
            "constant", "enum", "enumeration", "meta", "metadata", "registry", "profile",
            "environment", "env", "yaml", "json", "xml", "ini", "bootstrap", "application",
            // 中文关键词
            "配置", "属性", "参数", "常量", "枚举", "元数据", "注册表", "环境",
            "配置文件", "应用配置", "启动配置"
        )
    )
    
    // 业务域相关的方法名模式
    private val businessMethodPatterns = mapOf(
        BusinessDomain.USER to listOf(
            "login", "logout", "register", "signup", "signin", "authenticate", "authorize",
            "getUserBy", "findUser", "createUser", "updateUser", "deleteUser", "resetPassword"
        ),
        BusinessDomain.ORDER to listOf(
            "createOrder", "placeOrder", "cancelOrder", "payOrder", "completeOrder",
            "getOrderBy", "findOrder", "updateOrder", "processOrder", "fulfillOrder"
        ),
        BusinessDomain.PRODUCT to listOf(
            "getProductBy", "findProduct", "createProduct", "updateProduct", "deleteProduct",
            "addToCart", "removeFromCart", "checkStock", "updateInventory", "getPrice"
        ),
        BusinessDomain.PAYMENT to listOf(
            "pay", "charge", "refund", "transfer", "withdraw", "deposit", "checkBalance",
            "createPayment", "processPayment", "confirmPayment", "cancelPayment"
        ),
        BusinessDomain.AUTH to listOf(
            "authenticate", "authorize", "checkPermission", "hasRole", "grantAccess",
            "generateToken", "validateToken", "refreshToken", "revokeToken"
        ),
        BusinessDomain.MESSAGE to listOf(
            "sendMessage", "sendNotification", "sendEmail", "sendSms", "pushNotification",
            "broadcast", "notify", "alert", "remind", "communicate"
        ),
        BusinessDomain.FILE to listOf(
            "upload", "download", "store", "retrieve", "save", "load", "delete", "copy",
            "move", "compress", "decompress", "preview", "thumbnail"
        ),
        BusinessDomain.REPORT to listOf(
            "generateReport", "exportReport", "createChart", "analyze", "calculate",
            "aggregate", "summarize", "visualize", "dashboard", "metrics"
        )
    )
    
    // 业务域相关的注解模式
    private val businessAnnotationPatterns = mapOf(
        BusinessDomain.USER to listOf("@UserService", "@AccountService", "@ProfileService"),
        BusinessDomain.ORDER to listOf("@OrderService", "@TradeService", "@TransactionService"),
        BusinessDomain.PRODUCT to listOf("@ProductService", "@InventoryService", "@CatalogService"),
        BusinessDomain.PAYMENT to listOf("@PaymentService", "@BillingService", "@WalletService"),
        BusinessDomain.AUTH to listOf("@AuthService", "@SecurityService", "@PermissionService"),
        BusinessDomain.MESSAGE to listOf("@MessageService", "@NotificationService", "@MailService"),
        BusinessDomain.FILE to listOf("@FileService", "@StorageService", "@MediaService"),
        BusinessDomain.REPORT to listOf("@ReportService", "@AnalyticsService", "@MetricsService"),
        BusinessDomain.SYSTEM to listOf("@SystemService", "@AdminService", "@ManagementService"),
        BusinessDomain.CONFIG to listOf("@ConfigService", "@PropertyService", "@SettingService")
    )
    
    /**
     * 增强分析类的业务域 - 支持更多分析维度
     */
    fun analyzeBusinessDomain(classBlock: ClassBlock): BusinessDomainAnalysis {
        return analyzeBusinessDomainWithMethods(classBlock, emptyList())
    }
    
    /**
     * 基于类和其方法分析业务域
     */
    fun analyzeBusinessDomainWithMethods(classBlock: ClassBlock, methods: List<MethodNode>): BusinessDomainAnalysis {
        val reasons = mutableListOf<String>()
        val scores = mutableMapOf<BusinessDomain, Float>()
        
        // 1. 基于类名分析 (权重：1.0)
        val className = classBlock.name.lowercase()
        val qualifiedName = classBlock.qualifiedName.lowercase()
        
        businessKeywords.forEach { (domain, keywords) ->
            var score = 0f
            keywords.forEach { keyword ->
                if (className.contains(keyword)) {
                    score += 1.0f
                    reasons.add("类名包含关键词: $keyword")
                }
                if (qualifiedName.contains(keyword)) {
                    score += 0.5f
                    reasons.add("全限定名包含关键词: $keyword")
                }
            }
            if (score > 0) {
                scores[domain] = scores.getOrDefault(domain, 0f) + score
            }
        }
        
        // 2. 基于包名分析 (权重：0.8)
        val packageName = classBlock.packageName.lowercase()
        val packageSegments = packageName.split(".")
        
        packageSegments.forEach { segment ->
            businessKeywords.forEach { (domain, keywords) ->
                keywords.forEach { keyword ->
                    if (segment == keyword || segment.contains(keyword)) {
                        scores[domain] = scores.getOrDefault(domain, 0f) + 0.8f
                        reasons.add("包名段包含关键词: $segment")
                    }
                }
            }
        }
        
        // 3. 基于注解分析 (权重：0.6)
        classBlock.annotations.forEach { annotation ->
            val annotationLower = annotation.lowercase()
            
            // 先检查专门的注解模式
            businessAnnotationPatterns.forEach { (domain, patterns) ->
                patterns.forEach { pattern ->
                    if (annotationLower.contains(pattern.lowercase().removePrefix("@"))) {
                        scores[domain] = scores.getOrDefault(domain, 0f) + 1.2f
                        reasons.add("注解匹配业务域模式: $annotation -> ${domain.displayName}")
                    }
                }
            }
            
            // 再检查关键词匹配
            businessKeywords.forEach { (domain, keywords) ->
                keywords.forEach { keyword ->
                    if (annotationLower.contains(keyword)) {
                        scores[domain] = scores.getOrDefault(domain, 0f) + 0.6f
                        reasons.add("注解包含关键词: $annotation")
                    }
                }
            }
        }
        
        // 4. 基于方法名分析 (权重：0.4)
        if (methods.isNotEmpty()) {
            val methodNames = methods.map { it.name.lowercase() }
            
            businessMethodPatterns.forEach { (domain, patterns) ->
                var methodScore = 0f
                patterns.forEach { pattern ->
                    val matchingMethods = methodNames.filter { it.contains(pattern.lowercase()) }
                    if (matchingMethods.isNotEmpty()) {
                        methodScore += matchingMethods.size * 0.4f
                        reasons.add("方法名匹配业务模式: ${matchingMethods.joinToString()} -> ${domain.displayName}")
                    }
                }
                if (methodScore > 0) {
                    scores[domain] = scores.getOrDefault(domain, 0f) + methodScore
                }
            }
        }
        
        // 5. 基于层级类型的业务域倾向性 (权重：0.3)
        val layerBias = when (classBlock.layer) {
            LayerType.CONTROLLER -> mapOf(
                BusinessDomain.USER to 0.3f,
                BusinessDomain.ORDER to 0.3f,
                BusinessDomain.PRODUCT to 0.3f,
                BusinessDomain.PAYMENT to 0.2f
            )
            LayerType.SERVICE -> mapOf(
                BusinessDomain.AUTH to 0.4f,
                BusinessDomain.PAYMENT to 0.4f,
                BusinessDomain.SYSTEM to 0.3f,
                BusinessDomain.MESSAGE to 0.2f
            )
            LayerType.REPOSITORY, LayerType.MAPPER -> mapOf(
                BusinessDomain.USER to 0.2f,
                BusinessDomain.ORDER to 0.2f,
                BusinessDomain.PRODUCT to 0.2f,
                BusinessDomain.PAYMENT to 0.1f
            )
            LayerType.CONFIG -> mapOf(
                BusinessDomain.CONFIG to 0.8f,
                BusinessDomain.SYSTEM to 0.4f
            )
            LayerType.UTIL -> mapOf(
                BusinessDomain.SYSTEM to 0.2f,
                BusinessDomain.CONFIG to 0.1f
            )
            LayerType.ENTITY -> mapOf(
                BusinessDomain.USER to 0.1f,
                BusinessDomain.ORDER to 0.1f,
                BusinessDomain.PRODUCT to 0.1f
            )
            else -> emptyMap()
        }
        
        layerBias.forEach { (domain, bias) ->
            scores[domain] = scores.getOrDefault(domain, 0f) + bias
        }
        
        // 6. 基于文件路径分析 (权重：0.2)
        val filePath = classBlock.filePath.lowercase()
        businessKeywords.forEach { (domain, keywords) ->
            keywords.forEach { keyword ->
                if (filePath.contains(keyword)) {
                    scores[domain] = scores.getOrDefault(domain, 0f) + 0.2f
                    reasons.add("文件路径包含关键词: $keyword")
                }
            }
        }
        
        // 7. 基于接口实现分析 (权重：0.5)
        classBlock.interfaces.forEach { interfaceName ->
            val interfaceNameLower = interfaceName.lowercase()
            businessKeywords.forEach { (domain, keywords) ->
                keywords.forEach { keyword ->
                    if (interfaceNameLower.contains(keyword)) {
                        scores[domain] = scores.getOrDefault(domain, 0f) + 0.5f
                        reasons.add("实现接口包含关键词: $interfaceName")
                    }
                }
            }
        }
        
        // 8. 基于父类分析 (权重：0.3)
        classBlock.superClass?.let { superClass ->
            val superClassLower = superClass.lowercase()
            businessKeywords.forEach { (domain, keywords) ->
                keywords.forEach { keyword ->
                    if (superClassLower.contains(keyword)) {
                        scores[domain] = scores.getOrDefault(domain, 0f) + 0.3f
                        reasons.add("父类包含关键词: $superClass")
                    }
                }
            }
        }
        
        // 9. 确定最终业务域
        val finalDomain = if (scores.isEmpty()) {
            BusinessDomain.UNKNOWN
        } else {
            scores.maxByOrNull { it.value }?.key ?: BusinessDomain.UNKNOWN
        }
        
        // 10. 计算置信度 (改进的算法)
        val confidence = if (scores.isEmpty()) {
            0.1f
        } else {
            val maxScore = scores.values.maxOrNull() ?: 0f
            val totalScore = scores.values.sum()
            val dominance = maxScore / totalScore  // 主导性
            val strength = (maxScore / 5.0f).coerceAtMost(1.0f)  // 绝对强度
            
            // 综合考虑主导性和绝对强度
            ((dominance * 0.7f + strength * 0.3f)).coerceAtMost(1.0f)
        }
        
        if (finalDomain == BusinessDomain.UNKNOWN) {
            reasons.add("未找到明确的业务域特征")
        } else {
            reasons.add("最终分类为: ${finalDomain.displayName} (评分: ${"%.2f".format(scores[finalDomain])})")
        }
        
        logger.debug("分析类 ${classBlock.name} 的业务域: $finalDomain (置信度: ${"%.2f".format(confidence)})")
        
        return BusinessDomainAnalysis(
            domain = finalDomain,
            confidence = confidence,
            reasons = reasons.take(8) // 增加原因数量限制
        )
    }
    
    /**
     * 计算方法节点的度量信息
     */
    fun calculateNodeMetrics(
        methodNode: MethodNode,
        incomingEdges: List<CallEdge>,
        outgoingEdges: List<CallEdge>,
        allMethods: List<MethodNode>
    ): NodeMetrics {
        val inDegree = incomingEdges.size
        val outDegree = outgoingEdges.size
        
        // 确定节点类型
        val nodeType = when {
            inDegree == 0 && outDegree > 0 -> NodeType.ROOT
            inDegree > 0 && outDegree == 0 -> NodeType.LEAF
            inDegree > 0 && outDegree > 0 -> NodeType.INTERMEDIATE
            else -> NodeType.LEAF // 孤立节点视为叶节点
        }
        
        // 计算业务重要性评分
        val businessImportance = calculateBusinessImportance(methodNode, incomingEdges, outgoingEdges)
        
        // 计算中心性评分 (简化的度中心性)
        val centralityScore = calculateCentralityScore(inDegree, outDegree, allMethods.size)
        
        return NodeMetrics(
            inDegree = inDegree,
            outDegree = outDegree,
            nodeType = nodeType,
            businessImportance = businessImportance,
            centralityScore = centralityScore
        )
    }
    
    /**
     * 计算业务重要性评分
     */
    private fun calculateBusinessImportance(
        methodNode: MethodNode,
        incomingEdges: List<CallEdge>,
        outgoingEdges: List<CallEdge>
    ): Float {
        var importance = 0f
        
        // 1. 基于可见性的重要性
        importance += when {
            methodNode.isPublic -> 1.0f
            methodNode.modifiers.contains("protected") -> 0.7f
            methodNode.isPrivate -> 0.3f
            else -> 0.5f // package-private
        }
        
        // 2. 基于方法类型的重要性
        if (methodNode.isConstructor) importance += 0.8f
        if (methodNode.isStatic) importance += 0.6f
        if (methodNode.isAbstract) importance += 0.7f
        
        // 3. 基于调用频率的重要性 (被调用越多越重要)
        val incomingWeight = incomingEdges.size * 0.1f
        val outgoingWeight = outgoingEdges.size * 0.05f
        importance += (incomingWeight + outgoingWeight).coerceAtMost(2.0f)
        
        // 4. 基于方法名的业务重要性
        val methodNameLower = methodNode.name.lowercase()
        val importantMethods = listOf(
            "save", "create", "insert", "add", "new",
            "update", "modify", "edit", "change",
            "delete", "remove", "drop",
            "find", "get", "query", "search", "list",
            "login", "logout", "auth", "verify",
            "pay", "charge", "refund",
            "send", "notify", "push"
        )
        
        importantMethods.forEach { keyword ->
            if (methodNameLower.contains(keyword)) {
                importance += 0.5f
            }
        }
        
        return (importance / 5.0f).coerceAtMost(1.0f) // 标准化到 [0, 1]
    }
    
    /**
     * 计算中心性评分 (简化的度中心性)
     */
    private fun calculateCentralityScore(inDegree: Int, outDegree: Int, totalMethods: Int): Float {
        if (totalMethods <= 1) return 0f
        
        val totalDegree = inDegree + outDegree
        val maxPossibleDegree = totalMethods - 1
        
        return (totalDegree.toFloat() / maxPossibleDegree).coerceAtMost(1.0f)
    }
    
    /**
     * 批量分析业务域
     */
    fun batchAnalyzeBusinessDomains(classes: List<ClassBlock>): Map<String, BusinessDomainAnalysis> {
        val results = ConcurrentHashMap<String, BusinessDomainAnalysis>()
        
        classes.parallelStream().forEach { classBlock ->
            val analysis = analyzeBusinessDomain(classBlock)
            results[classBlock.id] = analysis
        }
        
        logger.info("批量分析了 ${classes.size} 个类的业务域")
        logDomainDistribution(results.values.toList())
        
        return results
    }
    
    /**
     * 批量计算节点度量
     */
    fun batchCalculateNodeMetrics(
        methods: List<MethodNode>,
        edges: List<CallEdge>
    ): Map<String, NodeMetrics> {
        val results = ConcurrentHashMap<String, NodeMetrics>()
        
        // 构建调用关系索引
        val incomingEdgesMap = edges.groupBy { it.toMethodId }
        val outgoingEdgesMap = edges.groupBy { it.fromMethodId }
        
        methods.parallelStream().forEach { method ->
            val incomingEdges = incomingEdgesMap[method.id] ?: emptyList()
            val outgoingEdges = outgoingEdgesMap[method.id] ?: emptyList()
            
            val metrics = calculateNodeMetrics(method, incomingEdges, outgoingEdges, methods)
            results[method.id] = metrics
        }
        
        logger.info("批量计算了 ${methods.size} 个方法的节点度量")
        logNodeTypeDistribution(results.values.toList())
        
        return results
    }
    
    /**
     * 记录业务域分布
     */
    private fun logDomainDistribution(analyses: List<BusinessDomainAnalysis>) {
        val distribution = analyses.groupBy { it.domain }
            .mapValues { it.value.size }
            .toList()
            .sortedByDescending { it.second }
        
        logger.info("业务域分布：")
        distribution.forEach { (domain, count) ->
            logger.info("  ${domain.emoji} ${domain.displayName}: $count 个类")
        }
    }
    
    /**
     * 记录节点类型分布
     */
    private fun logNodeTypeDistribution(metrics: List<NodeMetrics>) {
        val distribution = metrics.groupBy { it.nodeType }
            .mapValues { it.value.size }
            .toList()
            .sortedByDescending { it.second }
        
        logger.info("节点类型分布：")
        distribution.forEach { (nodeType, count) ->
            logger.info("  ${nodeType.emoji} ${nodeType.displayName}: $count 个方法")
        }
        
        // 统计度量信息
        val avgInDegree = metrics.map { it.inDegree }.average()
        val avgOutDegree = metrics.map { it.outDegree }.average()
        val avgImportance = metrics.map { it.businessImportance }.average()
        val avgCentrality = metrics.map { it.centralityScore }.average()
        
        logger.info("平均度量：入度 ${"%.1f".format(avgInDegree)}, 出度 ${"%.1f".format(avgOutDegree)}, " +
                   "重要性 ${"%.2f".format(avgImportance)}, 中心性 ${"%.2f".format(avgCentrality)}")
    }
}