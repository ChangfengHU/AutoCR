package com.vyibc.autocr.service

import com.vyibc.autocr.model.*
import org.slf4j.LoggerFactory
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.ConcurrentHashMap

/**
 * 性能监控和统计服务
 * 收集和分析业务域识别、节点分析等操作的性能数据
 */
class PerformanceMonitoringService {
    
    private val logger = LoggerFactory.getLogger(PerformanceMonitoringService::class.java)
    
    // 性能计数器
    private val domainAnalysisCount = AtomicLong(0)
    private val nodeMetricsCount = AtomicLong(0)
    private val graphBuildCount = AtomicLong(0)
    
    // 性能时间统计
    private val domainAnalysisTime = ConcurrentHashMap<String, Long>()
    private val nodeMetricsTime = ConcurrentHashMap<String, Long>()
    private val graphBuildTime = ConcurrentHashMap<String, Long>()
    
    // 准确性统计
    private val domainAccuracyStats = ConcurrentHashMap<BusinessDomain, AccuracyStats>()
    private val confidenceDistribution = ConcurrentHashMap<String, AtomicLong>()
    
    data class AccuracyStats(
        var totalAnalyzed: Long = 0,
        var highConfidenceCount: Long = 0,  // 置信度 > 0.8
        var mediumConfidenceCount: Long = 0, // 置信度 0.5-0.8
        var lowConfidenceCount: Long = 0,    // 置信度 < 0.5
        var averageConfidence: Double = 0.0
    )
    
    data class PerformanceReport(
        val timestamp: String,
        val domainAnalysisStats: DomainAnalysisStats,
        val nodeMetricsStats: NodeMetricsStats,
        val graphBuildStats: GraphBuildStats,
        val accuracyReport: AccuracyReport,
        val recommendations: List<String>
    )
    
    data class DomainAnalysisStats(
        val totalAnalyzed: Long,
        val averageTimeMs: Double,
        val throughputPerSecond: Double,
        val fastestTimeMs: Long,
        val slowestTimeMs: Long
    )
    
    data class NodeMetricsStats(
        val totalAnalyzed: Long,
        val averageTimeMs: Double,
        val throughputPerSecond: Double,
        val nodeTypeDistribution: Map<NodeType, Long>
    )
    
    data class GraphBuildStats(
        val totalBuilds: Long,
        val averageTimeMs: Double,
        val averageClassesPerBuild: Double,
        val averageMethodsPerBuild: Double,
        val averageEdgesPerBuild: Double
    )
    
    data class AccuracyReport(
        val domainAccuracy: Map<BusinessDomain, AccuracyStats>,
        val overallAccuracy: Double,
        val confidenceDistribution: Map<String, Long>,
        val improvementSuggestions: List<String>
    )
    
    /**
     * 记录业务域分析性能
     */
    fun recordDomainAnalysis(className: String, timeMs: Long, result: BusinessDomainAnalysis) {
        domainAnalysisCount.incrementAndGet()
        domainAnalysisTime[className] = timeMs
        
        // 更新准确性统计
        val stats = domainAccuracyStats.getOrPut(result.domain) { AccuracyStats() }
        synchronized(stats) {
            stats.totalAnalyzed++
            when {
                result.confidence > 0.8f -> stats.highConfidenceCount++
                result.confidence >= 0.5f -> stats.mediumConfidenceCount++
                else -> stats.lowConfidenceCount++
            }
            // 更新平均置信度
            stats.averageConfidence = (stats.averageConfidence * (stats.totalAnalyzed - 1) + result.confidence) / stats.totalAnalyzed
        }
        
        // 置信度分布统计
        val confidenceRange = when {
            result.confidence >= 0.9f -> "0.9-1.0"
            result.confidence >= 0.8f -> "0.8-0.9"
            result.confidence >= 0.7f -> "0.7-0.8"
            result.confidence >= 0.6f -> "0.6-0.7"
            result.confidence >= 0.5f -> "0.5-0.6"
            result.confidence >= 0.4f -> "0.4-0.5"
            result.confidence >= 0.3f -> "0.3-0.4"
            result.confidence >= 0.2f -> "0.2-0.3"
            result.confidence >= 0.1f -> "0.1-0.2"
            else -> "0.0-0.1"
        }
        confidenceDistribution.getOrPut(confidenceRange) { AtomicLong(0) }.incrementAndGet()
        
        logger.debug("记录业务域分析: $className -> ${result.domain} (${timeMs}ms, 置信度: ${result.confidence})")
    }
    
    /**
     * 记录节点度量计算性能
     */
    fun recordNodeMetricsCalculation(methodId: String, timeMs: Long, result: NodeMetrics) {
        nodeMetricsCount.incrementAndGet()
        nodeMetricsTime[methodId] = timeMs
        
        logger.debug("记录节点度量计算: $methodId -> ${result.nodeType} (${timeMs}ms)")
    }
    
    /**
     * 记录图谱构建性能
     */
    fun recordGraphBuild(projectName: String, timeMs: Long, classCount: Int, methodCount: Int, edgeCount: Int) {
        graphBuildCount.incrementAndGet()
        graphBuildTime[projectName] = timeMs
        
        logger.info("记录图谱构建: $projectName (${timeMs}ms, $classCount 类, $methodCount 方法, $edgeCount 边)")
    }
    
    /**
     * 生成性能报告
     */
    fun generatePerformanceReport(): PerformanceReport {
        val timestamp = LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)
        
        // 业务域分析统计
        val domainAnalysisStats = if (domainAnalysisTime.isNotEmpty()) {
            val times = domainAnalysisTime.values
            DomainAnalysisStats(
                totalAnalyzed = domainAnalysisCount.get(),
                averageTimeMs = times.average(),
                throughputPerSecond = if (times.average() > 0) 1000.0 / times.average() else 0.0,
                fastestTimeMs = times.minOrNull() ?: 0,
                slowestTimeMs = times.maxOrNull() ?: 0
            )
        } else {
            DomainAnalysisStats(0, 0.0, 0.0, 0, 0)
        }
        
        // 节点度量统计
        val nodeMetricsStats = if (nodeMetricsTime.isNotEmpty()) {
            val times = nodeMetricsTime.values
            NodeMetricsStats(
                totalAnalyzed = nodeMetricsCount.get(),
                averageTimeMs = times.average(),
                throughputPerSecond = if (times.average() > 0) 1000.0 / times.average() else 0.0,
                nodeTypeDistribution = emptyMap() // 这里可以添加具体的节点类型分布统计
            )
        } else {
            NodeMetricsStats(0, 0.0, 0.0, emptyMap())
        }
        
        // 图谱构建统计
        val graphBuildStats = if (graphBuildTime.isNotEmpty()) {
            val times = graphBuildTime.values
            GraphBuildStats(
                totalBuilds = graphBuildCount.get(),
                averageTimeMs = times.average(),
                averageClassesPerBuild = 0.0, // 这里可以添加具体统计
                averageMethodsPerBuild = 0.0,
                averageEdgesPerBuild = 0.0
            )
        } else {
            GraphBuildStats(0, 0.0, 0.0, 0.0, 0.0)
        }
        
        // 准确性报告
        val overallAccuracy = if (domainAccuracyStats.isNotEmpty()) {
            val totalHigh = domainAccuracyStats.values.sumOf { it.highConfidenceCount.toInt() }
            val totalMedium = domainAccuracyStats.values.sumOf { it.mediumConfidenceCount.toInt() }
            val totalLow = domainAccuracyStats.values.sumOf { it.lowConfidenceCount.toInt() }
            val total = totalHigh + totalMedium + totalLow
            
            if (total > 0) {
                (totalHigh * 1.0 + totalMedium * 0.7 + totalLow * 0.3) / total
            } else 0.0
        } else 0.0
        
        val improvementSuggestions = generateImprovementSuggestions()
        
        val accuracyReport = AccuracyReport(
            domainAccuracy = domainAccuracyStats.toMap(),
            overallAccuracy = overallAccuracy,
            confidenceDistribution = confidenceDistribution.mapValues { it.value.get() },
            improvementSuggestions = improvementSuggestions
        )
        
        val recommendations = generateRecommendations(domainAnalysisStats, nodeMetricsStats, graphBuildStats)
        
        return PerformanceReport(
            timestamp = timestamp,
            domainAnalysisStats = domainAnalysisStats,
            nodeMetricsStats = nodeMetricsStats,
            graphBuildStats = graphBuildStats,
            accuracyReport = accuracyReport,
            recommendations = recommendations
        )
    }
    
    /**
     * 生成改进建议
     */
    private fun generateImprovementSuggestions(): List<String> {
        val suggestions = mutableListOf<String>()
        
        // 检查低置信度的业务域
        domainAccuracyStats.forEach { (domain, stats) ->
            if (stats.averageConfidence < 0.6) {
                suggestions.add("${domain.displayName} 业务域的平均置信度较低 (${String.format("%.2f", stats.averageConfidence)})，建议增加更多关键词或优化识别规则")
            }
            
            val lowConfidenceRatio = stats.lowConfidenceCount.toDouble() / stats.totalAnalyzed
            if (lowConfidenceRatio > 0.3) {
                suggestions.add("${domain.displayName} 业务域有 ${String.format("%.1f", lowConfidenceRatio * 100)}% 的类置信度较低，需要改进识别算法")
            }
        }
        
        // 检查置信度分布
        val lowConfidenceTotal = confidenceDistribution.entries
            .filter { it.key < "0.5" }
            .sumOf { it.value.get().toInt() }
        
        val totalAnalysis = confidenceDistribution.values.sumOf { it.get().toInt() }
        if (totalAnalysis > 0 && lowConfidenceTotal.toDouble() / totalAnalysis > 0.2) {
            suggestions.add("总体有 ${String.format("%.1f", lowConfidenceTotal.toDouble() / totalAnalysis * 100)}% 的分析置信度较低，建议扩展关键词库")
        }
        
        return suggestions
    }
    
    /**
     * 生成性能建议
     */
    private fun generateRecommendations(
        domainStats: DomainAnalysisStats,
        nodeStats: NodeMetricsStats,
        graphStats: GraphBuildStats
    ): List<String> {
        val recommendations = mutableListOf<String>()
        
        // 业务域分析性能建议
        if (domainStats.averageTimeMs > 100) {
            recommendations.add("业务域分析平均耗时 ${String.format("%.1f", domainStats.averageTimeMs)}ms，建议优化关键词匹配算法")
        }
        
        if (domainStats.throughputPerSecond < 50) {
            recommendations.add("业务域分析吞吐量较低 (${String.format("%.1f", domainStats.throughputPerSecond)} 次/秒)，可考虑并行优化")
        }
        
        // 节点度量性能建议
        if (nodeStats.averageTimeMs > 50) {
            recommendations.add("节点度量计算平均耗时 ${String.format("%.1f", nodeStats.averageTimeMs)}ms，建议优化度量算法")
        }
        
        // 图谱构建性能建议
        if (graphStats.averageTimeMs > 60000) { // 1分钟
            recommendations.add("图谱构建平均耗时 ${String.format("%.1f", graphStats.averageTimeMs / 1000)}秒，建议优化构建流程")
        }
        
        // 通用建议
        if (domainStats.totalAnalyzed > 1000 && recommendations.isEmpty()) {
            recommendations.add("系统运行良好，所有性能指标都在正常范围内")
        }
        
        return recommendations
    }
    
    /**
     * 打印性能报告
     */
    fun printPerformanceReport() {
        val report = generatePerformanceReport()
        
        logger.info("=== AutoCR 性能监控报告 ===")
        logger.info("生成时间: ${report.timestamp}")
        logger.info("")
        
        logger.info("业务域分析统计:")
        logger.info("  总分析次数: ${report.domainAnalysisStats.totalAnalyzed}")
        logger.info("  平均耗时: ${String.format("%.2f", report.domainAnalysisStats.averageTimeMs)}ms")
        logger.info("  吞吐量: ${String.format("%.1f", report.domainAnalysisStats.throughputPerSecond)} 次/秒")
        logger.info("")
        
        logger.info("节点度量统计:")
        logger.info("  总计算次数: ${report.nodeMetricsStats.totalAnalyzed}")
        logger.info("  平均耗时: ${String.format("%.2f", report.nodeMetricsStats.averageTimeMs)}ms")
        logger.info("")
        
        logger.info("图谱构建统计:")
        logger.info("  总构建次数: ${report.graphBuildStats.totalBuilds}")
        logger.info("  平均耗时: ${String.format("%.2f", report.graphBuildStats.averageTimeMs / 1000)}秒")
        logger.info("")
        
        logger.info("准确性统计:")
        logger.info("  总体准确性: ${String.format("%.2f", report.accuracyReport.overallAccuracy * 100)}%")
        logger.info("  置信度分布:")
        report.accuracyReport.confidenceDistribution.entries
            .sortedByDescending { it.key }
            .forEach { (range, count) ->
                logger.info("    $range: $count 次")
            }
        logger.info("")
        
        if (report.accuracyReport.improvementSuggestions.isNotEmpty()) {
            logger.info("改进建议:")
            report.accuracyReport.improvementSuggestions.forEach { suggestion ->
                logger.info("  • $suggestion")
            }
            logger.info("")
        }
        
        if (report.recommendations.isNotEmpty()) {
            logger.info("性能建议:")
            report.recommendations.forEach { recommendation ->
                logger.info("  • $recommendation")
            }
        }
        
        logger.info("========================")
    }
    
    /**
     * 重置所有统计数据
     */
    fun resetStats() {
        domainAnalysisCount.set(0)
        nodeMetricsCount.set(0)
        graphBuildCount.set(0)
        
        domainAnalysisTime.clear()
        nodeMetricsTime.clear()
        graphBuildTime.clear()
        
        domainAccuracyStats.clear()
        confidenceDistribution.clear()
        
        logger.info("性能统计数据已重置")
    }
}