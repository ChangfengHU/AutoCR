# AutoCR - AI智能代码评审插件

AutoCR是一个功能强大的IntelliJ IDEA插件，提供AI驱动的代码评审、知识图谱分析和业务域识别功能。

## 🚀 快速开始

### 安装
1. 构建插件: `./gradlew build`
2. 在IntelliJ IDEA中: File → Settings → Plugins → Install Plugin from Disk
3. 选择 `build/distributions/AutoCR-1.0-SNAPSHOT.zip`
4. 重启IDE

### 主要功能
- 🤖 **AI代码评审**: 支持7个主流AI供应商
- 📊 **知识图谱**: Neo4j集成的代码结构分析
- 🏢 **业务域识别**: 自动识别代码的业务归属
- 🔗 **调用关系分析**: 跨域、跨层调用检测
- 📈 **性能监控**: 实时统计和智能建议

### 快捷键
- `Ctrl+Alt+R` - 启动AI代码评审
- `Ctrl+Alt+I` - 导入知识图谱到Neo4j
- `Ctrl+Alt+K` - 生成知识图谱报告
- `Ctrl+Alt+Q` - Neo4j查询生成器

## 📚 文档

详细文档请查看 **[docs/](./docs/)** 目录：

- **[开发日志](./docs/开发日志/)** - 功能开发的详细记录
- **[使用指南](./docs/使用指南/)** - 功能使用说明和示例
- **[功能总结](./docs/功能总结/)** - 各版本功能总结

## 🔧 技术栈

- **语言**: Kotlin + Java
- **平台**: IntelliJ Platform SDK
- **图数据库**: Neo4j + Apache TinkerPop
- **缓存**: Caffeine三级缓存
- **AI集成**: OpenAI、Anthropic、Google、阿里通义、DeepSeek等

## 📈 最新版本 v1.1

### 🆕 新功能
- ✅ **业务域识别**: 11个业务域，智能分类算法
- ✅ **节点分类**: 根节点、中间节点、叶节点自动识别  
- ✅ **增强分析**: 跨域调用、架构合规检测
- ✅ **性能监控**: 准确性统计、智能优化建议

### 💡 核心价值
当你修改代码时，AutoCR现在可以：
- 🎯 **立即识别**: 影响了哪些业务域
- 📍 **快速定位**: 关键的入口点和终端点
- 🔍 **深度分析**: 跨域调用和架构问题
- ⚡ **影响评估**: 变更的业务重要程度

## 🤝 贡献

欢迎提交Issue和Pull Request来帮助改进AutoCR！

## 📄 许可证

[待添加许可证信息]

---

**最后更新**: 2025-01-17  
**版本**: v1.1