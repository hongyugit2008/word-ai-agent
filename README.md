NEW_FILE_CODE
================================================================================
                    Word AI 文档智能检查系统 - 使用说明
================================================================================

一、项目概述
--------------------------------------------------------------------------------
Word AI 文档智能检查系统是一个基于 Spring Boot 和 AI 技术的智能文档处理平台。
该系统能够自动分析 Word 文档的格式、内容、术语规范性，并提供智能化的修改
建议。系统支持用户注册登录、文档上传、AI 分析、建议应用、报告生成等完整
的工作流程。

二、技术架构
--------------------------------------------------------------------------------

1. 后端技术栈
   - Java 8
   - Spring Boot 2.7.15
   - Spring Security（安全认证）
   - Spring Data JPA（数据持久化）
   - Apache POI 5.2.3（Word 文档处理）
   - H2 Database（内存数据库）
   - Thymeleaf（模板引擎）
   - Lombok（代码简化）

2. AI 集成
   - DeepSeek-V3 大语言模型
   - RESTful API 调用
   - 流式响应处理（SSE）
   - 智能文档分片策略

3. 核心依赖
   - poi-ooxml / poi-scratchpad：Word 文档读写
   - jackson-databind：JSON 处理
   - openhtmltopdf：PDF 报告生成
   - commons-fileupload：文件上传处理

三、项目结构
--------------------------------------------------------------------------------

word-ai-agent\
├── src/main/java/com/wordAI/
│   ├── wordAIprocessorApp/           # 主应用包
│   │   ├── config/                   # 配置类
│   │   │   ├── AIConfig.java        # AI 配置
│   │   │   ├── AISystemMessageConfig.java  # AI 系统消息配置
│   │   │   ├── ApplicationConfig.java      # 应用配置
│   │   │   ├── SecurityConfig.java         # 安全配置
│   │   │   └── ThreadPoolConfig.java       # 线程池配置
│   │   ├── controller/               # 控制器层
│   │   │   ├── DocumentController.java     # 文档处理控制器
│   │   │   ├── ReportController.java       # 报告管理控制器
│   │   │   └── UserController.java         # 用户管理控制器
│   │   ├── service/                  # 服务层接口
│   │   │   ├── AIIntegrationService.java       # AI 集成服务
│   │   │   ├── DocumentProcessingService.java  # 文档处理服务
│   │   │   └── ReportService.java              # 报告服务
│   │   ├── service/impl/             # 服务层实现
│   │   │   ├── AIIntegrationServiceImpl.java
│   │   │   ├── DocumentProcessingServiceImpl.java
│   │   │   └── ReportServiceImpl.java
│   │   ├── entity/                   # 实体类
│   │   │   ├── User.java            # 用户实体
│   │   │   ├── Role.java            # 角色实体
│   │   │   └── ErrorExample.java    # 错误示例实体
│   │   ├── repository/               # 数据访问层
│   │   │   ├── UserRepository.java
│   │   │   ├── RoleRepository.java
│   │   │   └── ErrorExampleRepository.java
│   │   ├── dto/                      # 数据传输对象
│   │   │   └── ApplySuggestionsRequest.java
│   │   ├── task/                     # 定时任务
│   │   │   └── TempFileCleanupTask.java  # 临时文件清理
│   │   └── WordAIprocessorAppApplication.java  # 启动类
│   └── service/
│       └── WordService.java          # Word 文档基础服务
├── src/main/resources/
│   ├── templates/                    # Thymeleaf 模板
│   │   ├── document/                # 文档相关页面
│   │   │   ├── upload.html         # 上传页面
│   │   │   └── result.html         # 结果页面
│   │   ├── report/                  # 报告相关页面
│   │   │   └── list.html           # 报告列表
│   │   ├── user/                    # 用户相关页面
│   │   │   ├── login.html          # 登录页面
│   │   │   └── register.html       # 注册页面
│   │   └── index.html               # 首页
│   ├── application.properties       # 应用配置文件
│   └── ai-system-message_CN.txt     # AI 系统提示词
├── config/
│   └── ai.properties                # AI API 配置
├── reports/                         # 生成的报告存储目录
├── pom.xml                          # Maven 配置文件
└── start-wordai.bat                 # Windows 启动脚本

四、核心功能
--------------------------------------------------------------------------------

1. 用户管理
   - 用户注册：支持用户名、密码、邮箱注册
   - 用户登录：基于 Spring Security 的认证机制
   - 角色管理：支持 USER 和 ADMIN 两种角色
   - 会话管理：安全的登录状态维护

2. 文档上传与处理
   - 支持 .docx 格式文档上传
   - 文件大小限制：最大 10MB
   - 自动提取文档内容（段落、表格、样式）
   - 智能识别文档结构（标题、列表、题注等）
   - 跳过指定样式（目录、封面等非正文内容）

3. AI 智能分析
   - 文档分片处理：将长文档分割为多个片段（每段约 1000 字符）
   - 并行分析：逐个片段发送给 AI 进行独立分析
   - 重试机制：失败自动重试（最多 3 次）
   - 流式响应：实时接收 AI 返回结果

4. 检查规则
   AI 系统会检查以下类型的错误：
   
   a) 文本内容
      - 错别字检测与纠正
      - 专业术语规范性（如 Docker、IP、VLAN）
      - 句子通顺度检查
   
   b) 格式规范
      - 中文标点符号规范化（全角标点）
      - 标点冗余检测（删除重复标点）
      - 列举分隔符规范（使用中文顿号）
   
   c) 排版与结构
      - 标题序号连续性检查
      - 标题层级合理性（不超过四级）
      - 相邻标题间必须有描述性内容
      - 表格单元格非空检查
      - 交叉引用有效性检查
      - 路径指引符号规范化（统一为 →）
      - 有序列表序号连续性

5. 建议管理
   - 查看 AI 返回的所有修改建议
   - 每条建议包含：原文、建议修改、原因说明、错误类型
   - 选择性应用：用户可勾选需要应用的建议
   - 过滤机制：自动过滤"无需修改"的建议

6. 文档修改
   - 在原文档基础上应用选中的建议
   - 保留原始格式和样式
   - 添加批注标记修改位置
   - 生成处理后的新文档

7. 报告生成
   - PDF 格式报告（基于 OpenHTMLtoPDF）
   - DOCX 格式报告（基于 Apache POI）
   - 报告内容包括：
     * 文档基本信息
     * 检测时间范围
     * 问题统计
     * 详细的问题列表（原文、建议、原因）
   - 报告存储与管理
   - 支持在线查看和下载

8. 错误示例学习
   - 导入错误示例库
   - AI 学习新的错误模式
   - 持续优化检查准确性

五、配置说明
--------------------------------------------------------------------------------

1. AI API 配置（config/ai.properties）
   
   ai.api.url=https://chatgpt-copilot.asiainfo.com.cn/proxy/deepSeekV3_Asiainfo
   ai.api.key=您的API密钥
   
   注意：请前往 https://chatgpt-copilot.asiainfo.com.cn/token 申请 token

2. 应用配置（src/main/resources/application.properties）
   
   # 服务器端口
   server.port=8090
   server.servlet.context-path=/api
   
   # 数据库配置（H2 内存数据库）
   spring.datasource.url=jdbc:h2:mem:wordprocessor
   spring.h2.console.enabled=true
   spring.h2.console.path=/h2-console
   
   # 文件上传限制
   spring.servlet.multipart.max-file-size=10MB
   spring.servlet.multipart.max-request-size=10MB
   
   # 报告存储目录
   app.report.upload-dir=${user.home}/word-ai-reports
   
   # 日志级别
   logging.level.com.wordAI=DEBUG

3. 文档处理配置
   
   可在 ai.properties 中配置跳过的样式：
   #ai.document-processing.skip-styles=asiainfocn3,asiainfocn5,a5,TOC1,TOC2,TOC3

六、快速开始
--------------------------------------------------------------------------------

1. 环境要求
   - JDK 1.8 或更高版本
   - Maven 3.6+
   - 现代浏览器（Chrome、Firefox、Edge）

2. 安装步骤

   a) 克隆或下载项目
      确保项目在 E:\word-ai-client2 目录

   b) 配置 AI API
      编辑 config/ai.properties，填入有效的 API Key

   c) 编译项目
      mvn clean package

   d) 运行项目
      
      方式1：使用启动脚本
      双击 start-wordai.bat
      
      方式2：使用 Maven
      mvn spring-boot:run
      
      方式3：运行 JAR 包
      java -jar target/wordAIClient-0.0.1-SNAPSHOT.jar

   e) 访问应用
      浏览器打开：http://localhost:8090/api/

3. 首次使用

   a) 注册用户
      - 访问 http://localhost:8090/api/user/register
      - 填写用户名、密码、邮箱
      - 点击注册

   b) 登录系统
      - 访问 http://localhost:8090/api/user/login
      - 输入用户名和密码
      - 登录成功进入主页

   c) 上传文档
      - 点击"上传文档"按钮
      - 选择 .docx 格式文件
      - 等待 AI 分析完成

   d) 查看建议
      - 系统显示所有检测到的问题
      - 每条建议包含原文、修改建议、原因
      - 勾选需要应用的建议

   e) 应用修改
      - 点击"应用选中建议"
      - 系统生成修改后的文档
      - 下载处理后的文档

   f) 下载报告
      - 查看报告列表
      - 下载 PDF 或 DOCX 格式报告
      - 在线预览报告内容

七、API 接口说明
--------------------------------------------------------------------------------

1. 文档处理接口

   POST /api/document/process
   - 功能：上传并分析文档
   - 参数：file (MultipartFile)
   - 返回：{ fileId, suggestions, reportFileName }

   POST /api/document/apply-suggestions
   - 功能：应用选中的建议
   - 参数：{ fileId, selectedSuggestions }
   - 返回：{ downloadUrl }

   GET /api/document/download
   - 功能：下载处理后的文档
   - 参数：fileName
   - 返回：文件流

2. 报告管理接口

   GET /api/report/list
   - 功能：获取报告列表
   - 返回：报告列表

   GET /api/report/view/{fileName}
   - 功能：在线查看报告
   - 返回：文件流（inline）

   GET /api/report/download/{fileName}
   - 功能：下载报告
   - 返回：文件流（attachment）

   POST /api/report/delete/{fileName}
   - 功能：删除报告
   - 返回：{ success, message }

3. 用户管理接口

   GET /api/user/register
   - 功能：显示注册页面

   POST /api/user/register
   - 功能：用户注册
   - 参数：{ username, password, email }
   - 返回：重定向到登录页

   GET /api/user/login
   - 功能：显示登录页面

八、高级功能
--------------------------------------------------------------------------------

1. 文档样式识别
   
   系统支持识别以下样式标记：
   - [标题1]、[标题2]、[标题3]、[标题4]
   - [一级有序列表]、[二级有序列表]
   - [一级无序列表]、[二级无序列表]
   - [题注]、[图题注]、[表题注]

2. 表格处理
   
   - 自动提取表格内容
   - 转换为 HTML 标签格式
   - 检查单元格是否为空
   - 保持表格结构完整性

3. 异步处理
   
   - 使用 @Async 注解实现异步文档处理
   - 线程池配置优化并发性能
   - 避免长时间请求阻塞

4. 临时文件管理
   
   - 自动清理过期的临时文件
   - 定时任务执行清理（TempFileCleanupTask）
   - 防止磁盘空间占用过多

九、常见问题
--------------------------------------------------------------------------------

1. AI API 调用失败
   
   问题：提示 "API密钥未配置" 或调用超时
   解决：
   - 检查 config/ai.properties 中的 api.key 是否正确
   - 确认网络连接正常
   - 验证 API Token 是否有效

2. 文档上传失败
   
   问题：提示 "文件大小超过限制"
   解决：
   - 确保文档小于 10MB
   - 如需调整，修改 application.properties 中的 max-file-size

3. 分析结果为空
   
   问题：AI 返回的建议数量为 0
   解决：
   - 检查文档是否包含正文内容（需要有样式为"1"的段落）
   - 查看日志了解详细的分析过程
   - 确认 AI 系统提示词配置正确

4. 数据库连接问题
   
   问题：H2 数据库连接失败
   解决：
   - 检查 application.properties 中的数据源配置
   - 确认没有其他进程占用数据库
   - 重启应用重新创建内存数据库

5. 报告生成失败
   
   问题：PDF 或 DOCX 报告生成出错
   解决：
   - 检查 reports 目录是否有写权限
   - 确认中文字体文件存在（PDF 生成需要）
   - 查看日志中的具体错误信息

十、开发指南
--------------------------------------------------------------------------------

1. 添加新的检查规则
   
   - 编辑 src/main/resources/ai-system-message_CN.txt
   - 在系统提示词中添加新的检查规则
   - 重启应用使配置生效

2. 自定义跳过样式
   
   - 编辑 config/ai.properties
   - 取消注释 skip-styles 配置项
   - 添加需要跳过的样式名称

3. 扩展 AI 模型
   
   - 修改 AIIntegrationServiceImpl 中的 model 参数
   - 调整 API URL 和认证方式
   - 更新请求参数配置

4. 数据库迁移
   
   如需使用 MySQL/PostgreSQL：
   - 添加对应的 JDBC 驱动依赖
   - 修改 application.properties 中的数据源配置
   - 运行 Flyway 迁移脚本

十一、性能优化建议
--------------------------------------------------------------------------------

1. 文档分片大小
   - 当前设置：1000 字符/片段
   - 可根据实际情况调整 MAX_SEGMENT_SIZE
   - 较大的分片减少请求次数但增加单次处理时间

2. 并发控制
   - 线程池大小根据服务器配置调整
   - 避免同时处理过多大文档
   - 监控内存使用情况

3. 缓存策略
   - 可考虑缓存常用的 AI 响应
   - 对相同内容的文档避免重复分析
   - 使用 Redis 等外部缓存

4. 数据库优化
   - 定期清理旧的报告文件
   - 归档历史数据
   - 使用索引优化查询性能

十二、安全注意事项
--------------------------------------------------------------------------------

1. 生产环境部署
   - 修改默认的 SECRET_KEY
   - 启用 HTTPS
   - 配置强密码策略
   - 定期更新依赖包版本

2. 文件上传安全
   - 验证文件类型（仅允许 .docx）
   - 限制文件大小
   - 扫描上传文件中的恶意代码
   - 隔离存储用户上传的文件

3. API 安全
   - 使用 CSRF 保护
   - 实施速率限制
   - 记录所有 API 调用日志
   - 定期审计访问权限

4. 数据安全
   - 加密存储敏感信息
   - 定期备份数据库
   - 实施数据脱敏
   - 遵守隐私保护法规

十三、技术支持
--------------------------------------------------------------------------------

1. 日志查看
   - 应用日志输出到控制台
   - 日志级别可在 application.properties 中配置
   - 重点关注 com.wordAI 包的 DEBUG 日志

2. H2 数据库控制台
   - 访问：http://localhost:8090/api/h2-console
   - JDBC URL：jdbc:h2:mem:wordprocessor
   - 用户名：sa
   - 密码：password

3. 健康检查
   - Actuator 端点：/api/actuator/health
   - 监控系统运行状态
   - 查看应用指标

十四、版本信息
--------------------------------------------------------------------------------

当前版本：0.0.1-SNAPSHOT
构建工具：Maven
Java 版本：1.8
Spring Boot 版本：2.7.15

主要依赖版本：
- Apache POI：5.2.3
- Lombok：1.18.28
- Jackson：Spring Boot 管理版本
- OpenHTMLtoPDF：1.0.10

================================================================================
                              更新日志
================================================================================

v0.0.1-SNAPSHOT (2026-04-24)
- 初始版本发布
- 实现文档上传和分析功能
- 集成 DeepSeek-V3 AI 模型
- 支持 PDF 和 DOCX 报告生成
- 实现用户注册和登录
- 添加文档样式识别
- 支持选择性应用建议
- 实现临时文件自动清理

================================================================================
                           联系与支持
================================================================================

如有问题或建议，请通过以下方式联系：
- 查看项目文档
- 检查日志文件
- 提交 Issue

================================================================================
                        Copyright © 2026 Word AI Team
================================================================================
