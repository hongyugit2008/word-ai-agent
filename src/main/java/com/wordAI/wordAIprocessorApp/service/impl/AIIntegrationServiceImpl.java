package com.wordAI.wordAIprocessorApp.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.wordAI.wordAIprocessorApp.service.AIIntegrationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.multipart.MultipartFile;
import org.apache.poi.openxml4j.util.ZipSecureFile;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import com.wordAI.wordAIprocessorApp.config.AISystemMessageConfig;
import com.wordAI.wordAIprocessorApp.config.AIConfig;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import java.math.BigInteger;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.Base64;
import javax.annotation.PostConstruct;
import org.springframework.web.client.HttpServerErrorException;

@Service
public class AIIntegrationServiceImpl implements AIIntegrationService {

    static {
        ZipSecureFile.setMinInflateRatio(0.0001);
    }

    private static final Logger logger = LoggerFactory.getLogger(AIIntegrationServiceImpl.class);

    @Value("${ai.api.url}")
    private String apiUrl;

    @Value("${ai.api.key}")
    private String apiKey;

    @Value("classpath:ai-system-message_CN.txt")
    private org.springframework.core.io.Resource systemMessageResource;

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;
    private final AISystemMessageConfig aiSystemMessageConfig;
    private final AIConfig aiConfig;
    private String aiRequestTemplate;

    private static final int MAX_RETRIES = 3;
    private static final long RETRY_DELAY_MS = 1000; // 1 second delay between retries
    private static final int MAX_SEGMENT_SIZE = 1000; // 每个片段最大长度，提升分析效率
    private static final int MAX_REQUEST_SIZE = 35000; // 请求内容最大字节数限制
    private static final int SYSTEM_MESSAGE_SIZE = 2000; // 系统消息预估长度

    public AIIntegrationServiceImpl(RestTemplate restTemplate, AISystemMessageConfig aiSystemMessageConfig, AIConfig aiConfig) {
        this.restTemplate = restTemplate;
        this.objectMapper = new ObjectMapper();
        this.aiSystemMessageConfig = aiSystemMessageConfig;
        this.aiConfig = aiConfig;
    }

    @PostConstruct
    public void init() {
        // 读取AI请求模板
        try {
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(systemMessageResource.getInputStream(), StandardCharsets.UTF_8))) {
                StringBuilder content = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) {
                    content.append(line).append("\n");
                }
                this.aiRequestTemplate = content.toString();
                
                // 验证模板是否成功加载
                if (this.aiRequestTemplate == null || this.aiRequestTemplate.trim().isEmpty()) {
                    logger.error("AI请求模板加载失败：模板内容为空");
                    throw new RuntimeException("AI请求模板内容为空");
                }
                
                logger.info("成功加载AI请求模板，内容长度: {}", this.aiRequestTemplate.length());
                logger.debug("AI请求模板内容: {}", this.aiRequestTemplate);
            }
        } catch (IOException e) {
            logger.error("加载AI请求模板失败: {}", e.getMessage(), e);
            throw new RuntimeException("无法加载AI请求模板", e);
        }
    }

    private String validateAndGetToken() {
        if (apiKey == null || apiKey.trim().isEmpty()) {
            throw new IllegalStateException("API密钥未配置");
        }
        
        // 移除所有空白字符和引号
        String token = apiKey.replaceAll("\\s+", "").replace("\"", "").trim();
        
        // 检查token格式
        if (!token.startsWith("Bearer ")) {
            token = "Bearer " + token;
        }
        
        // Base64编码token
        try {
            String encodedToken = Base64.getEncoder().encodeToString(token.getBytes(StandardCharsets.UTF_8));
            logger.info("Token已编码，长度: {}", encodedToken.length());
            return encodedToken;
        } catch (Exception e) {
            logger.error("Token编码失败: {}", e.getMessage());
            throw new IllegalStateException("Token编码失败: " + e.getMessage());
        }
    }

    private ResponseEntity<String> callAIServiceWithRetry(String apiUrl, HttpEntity<Map<String, Object>> requestEntity) {
        int retryCount = 0;
        while (retryCount < MAX_RETRIES) {
            try {
                logger.info("尝试调用AI服务 (第{}次尝试)", retryCount + 1);
                
                // 压缩请求内容
                Map<String, Object> compressedBody = new HashMap<>(requestEntity.getBody());
                List<Map<String, String>> messages = (List<Map<String, String>>) compressedBody.get("messages");
                if (messages != null && messages.size() > 1) {
                    // 压缩系统消息
                    Map<String, String> systemMessage = messages.get(0);
                    if (systemMessage != null && systemMessage.containsKey("content")) {
                        String content = systemMessage.get("content");
                        systemMessage.put("content", content);
                    }
                    
                    // 压缩用户消息
                    for (int i = 1; i < messages.size(); i++) {
                        Map<String, String> message = messages.get(i);
                        if (message != null && message.containsKey("content")) {
                            String content = message.get("content");
                            // 移除多余的空行和空格
                            content = content.replaceAll("(?m)^\\s*$[\n\r]{1,}", "\n")
                                           .replaceAll("\\s+", " ")
                                           .trim();
                            message.put("content", content);
                        }
                    }
                }
                
                // 优化请求参数
                compressedBody.put("messages", messages);
                compressedBody.put("stream", true);
                compressedBody.put("max_tokens", 2048); // 减小最大token数
                compressedBody.put("temperature", 0.1);
                compressedBody.put("n", 1);
                compressedBody.put("presence_penalty", 0.0);
                compressedBody.put("frequency_penalty", 0.0);
                compressedBody.put("top_p", 0.1);
                
                // 验证请求大小
                String requestJson = objectMapper.writeValueAsString(compressedBody);
                int requestSize = requestJson.length();
                logger.info("请求内容大小: {} 字节", requestSize);
                
                if (requestSize > MAX_REQUEST_SIZE) {
                    logger.error("请求内容过大: {} 字节", requestSize);
                    throw new IllegalArgumentException("请求内容超过最大限制");
                }
                
                logger.debug("请求内容: {}", requestJson);
                
                ResponseEntity<String> response = restTemplate.exchange(
                    apiUrl,
                    HttpMethod.POST,
                    new HttpEntity<>(compressedBody, requestEntity.getHeaders()),
                    String.class
                );
                
                // Log response details
                logger.info("AI服务响应状态: {}", response.getStatusCode());
                if (response.getStatusCode() != HttpStatus.OK) {
                    logger.warn("AI服务返回非成功状态: {}", response.getBody());
                }
                
                return response;
            } catch (HttpServerErrorException e) {
                retryCount++;
                logger.error("AI服务调用失败 (尝试 {}/{}): {}", retryCount, MAX_RETRIES, e.getMessage());
                logger.error("错误详情: {}", e.getResponseBodyAsString());
                
                if (retryCount >= MAX_RETRIES) {
                    throw new RuntimeException("AI服务调用失败，已达到最大重试次数: " + e.getMessage(), e);
                }
                
                logger.warn("将在{}ms后重试", RETRY_DELAY_MS);
                try {
                    Thread.sleep(RETRY_DELAY_MS);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    throw new RuntimeException("重试被中断", ie);
                }
            } catch (Exception e) {
                logger.error("调用AI服务时发生未知错误: {}", e.getMessage(), e);
                throw new RuntimeException("调用AI服务失败: " + e.getMessage(), e);
            }
        }
        throw new RuntimeException("调用AI服务失败，已达到最大重试次数");
    }

    @Override
    public Map<String, Object> analyzeDocument(MultipartFile file, String analysisType) throws IOException {
        logger.info("analyzeDocument方法被调用，文件名: {}, 分析类型: {}", file.getOriginalFilename(), analysisType);
        Map<String, Object> result = new HashMap<>();
        try {
            // 1. 准备请求头
            logger.info("正在准备请求头...");
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.set("api-token", apiKey);
            logger.info("请求头准备完成");

            // 2. 准备请求体
            logger.info("正在准备请求体...");
            Map<String, Object> requestBody = new HashMap<>();
            requestBody.put("model", "/models/DeepSeek-V3");
            
            // 提取文档内容
            String fileContent;
            try (XWPFDocument document = new XWPFDocument(file.getInputStream())) {
                StringBuilder contentBuilder = new StringBuilder();
                boolean contentStarted = false;
                int mainContentStartIndex = -1;

                // 处理段落
                List<XWPFParagraph> paragraphs = document.getParagraphs();
                Set<String> skipStyles = aiConfig.getDocumentProcessing().getSkipStyles();

                for (int i = 0; i < paragraphs.size(); i++) {
                    XWPFParagraph paragraph = paragraphs.get(i);
                    String style = paragraph.getStyle();
                    String text = paragraph.getText().trim();

                    logger.info("段落{} 样式:{} 内容:{}", i, style, text);

                    // 跳过空段落
                    if (text.isEmpty()) {
                        continue;
                    }

                    // 跳过目录、封面等不需要检测的相关的样式
                    if (style != null && skipStyles.contains(style)) {
                        continue;
                    }

                    // 正文开始判断
                    if (!contentStarted && "1".equals(style)) {
                        contentStarted = true;
                        mainContentStartIndex = i;
                        logger.info("检测到正文开始，段落{} 样式:{} 内容:{}", i, style, text);
                    }

                    // 跳过正文开始前的内容
                    if (!contentStarted) {
                        logger.debug("段落{}未开始正文处理，跳过", i);
                        continue;
                    }

                    // 避免标签和正文内容重复输出
                    // 如果内容形如 [n级无序列表]xxx[/n级无序列表] 或 [标题n]xxx[/标题n]，只拼接一次
                    if (text.matches("^\\[.*?\\].*?\\[/.*?\\d*\\]$")) {
                        logger.debug("添加标签段落{}: {}", i, text);
                    } else {
                        logger.debug("添加正文段落{}: {}", i, text);
                    }

                    contentBuilder.append(text).append("\n");
                }

                // 处理表格
                for (XWPFTable table : document.getTables()) {
                    table.getRows().forEach(row -> {
                        row.getTableCells().forEach(cell -> {
                            String text = cell.getText().trim();
                            if (!text.isEmpty()) {
                                contentBuilder.append(text).append("\t");
                            }
                        });
                        // 每行结束后添加换行符
                        contentBuilder.append("\n");
                    });
                }

                fileContent = contentBuilder.toString();
                logger.info("文档内容:{}", fileContent);
                logger.info("文档内容提取完成，正文开始位置: {}, 内容长度: {}", mainContentStartIndex, fileContent.length());
            }
            
            // 将内容分段
            List<String> segments = splitContent(fileContent);
            List<Map<String, String>> allSuggestions = new ArrayList<>();
            
            for (int i = 0; i < segments.size(); i++) {
                String segment = segments.get(i);
                logger.info("正在处理第 {}/{} 个片段，长度: {}", i + 1, segments.size(), segment.length());
                
                // 每次都新建消息数组，只包含系统消息和当前片段的 user message
                List<Map<String, String>> messages = new ArrayList<>();
                Map<String, String> systemMessage = new HashMap<>();
                systemMessage.put("role", "system");
                systemMessage.put("content", aiSystemMessageConfig.getSystemMessageContent());
                messages.add(systemMessage);
                
                Map<String, String> userMessage = new HashMap<>();
                userMessage.put("role", "user");
                String askContent = String.format("分析类型：%s\n\n文档内容：\n%s", analysisType, segment);
                userMessage.put("content", askContent);
                messages.add(userMessage);
                
                // 创建新的请求体，避免修改原始请求体
                Map<String, Object> segmentRequestBody = new HashMap<>(requestBody);
                segmentRequestBody.put("messages", messages);
                segmentRequestBody.put("stream", true);
                segmentRequestBody.put("max_tokens", 2048);
                segmentRequestBody.put("temperature", 0.1);
                segmentRequestBody.put("n", 1);
                segmentRequestBody.put("presence_penalty", 0.0);
                segmentRequestBody.put("frequency_penalty", 0.0);
                segmentRequestBody.put("top_p", 0.1);
                
                logger.info("请求体准备完成，消息内容长度: {}", segment.length());

                // 3. 创建请求实体
                HttpEntity<Map<String, Object>> requestEntity = new HttpEntity<>(segmentRequestBody, headers);
                
                // 4. 发送请求（使用重试逻辑）
                logger.info("正在发送请求到AI服务: {}", apiUrl);
                try {
                    ResponseEntity<String> response = callAIServiceWithRetry(apiUrl, requestEntity);
                    
                    if (response.getStatusCode() == HttpStatus.OK && response.getBody() != null) {
                        //logger.info("AI服务原始响应体: {}", response.getBody());
                        String[] events = response.getBody().split("\n\n");
                        logger.info("收到 {} 个SSE事件", events.length);
                        
                        boolean hasError = false;
                        StringBuilder accumulatedContent = new StringBuilder();
                        
                        for (String event : events) {
                            //logger.info("SSE事件内容: {}", event);
                            if (event.startsWith("error:")) {
                                logger.error("收到错误事件: {}", event);
                                hasError = true;
                                break;
                            }
                            
                            if (event.startsWith("data:")) {
                                String jsonData = event.substring(5).trim();
                                if (jsonData.equals("[DONE]")) {
                                    logger.info("收到完成标记 [DONE]");
                                    // 处理累积的内容
                                    if (accumulatedContent.length() > 0) {
                                        String finalContent = accumulatedContent.toString();
                                        logger.info("处理累积的内容: {}", finalContent);
                                        List<Map<String, String>> suggestions = new ArrayList<>();
                                        parseSuggestions(finalContent, suggestions);
                                        allSuggestions.addAll(suggestions);
                                        accumulatedContent = new StringBuilder();
                                    }
                                    continue;
                                }
                                try {
                                    Map<String, Object> eventData = objectMapper.readValue(jsonData, Map.class);
                                    //logger.debug("解析事件数据: {}", eventData);
                                    List<Map<String, Object>> choices = (List<Map<String, Object>>) eventData.get("choices");
                                    if (choices != null && !choices.isEmpty()) {
                                        Map<String, Object> choice = choices.get(0);
                                        Map<String, Object> delta = (Map<String, Object>) choice.get("delta");
                                        if (delta != null && delta.containsKey("content")) {
                                            String content = (String) delta.get("content");
                                            accumulatedContent.append(content);
                                            //logger.debug("累积内容: {}", accumulatedContent.toString());
                                        }
                                    }
                                } catch (Exception e) {
                                    logger.error("解析SSE数据时出错: {}", e.getMessage(), e);
                                }
                            }
                        }
                        
                        if (hasError) {
                            logger.error("AI服务返回了错误事件，跳过当前片段");
                            continue;
                        }
                    } else {
                        logger.error("AI服务返回错误状态码: {}，响应体: {}", response.getStatusCode(), response.getBody());
                    }
                } catch (Exception e) {
                    logger.error("请求处理失败: {}", e.getMessage(), e);
                    continue;
                }
            }
            
            Map<String, Object> aiResult = new HashMap<>();
            aiResult.put("suggestions", allSuggestions);
            aiResult.put("suggestionsCount", allSuggestions.size());
            logger.info("AI服务分析成功，返回 {} 条建议", allSuggestions.size());
            result.putAll(aiResult);
            result.put("success", true);
        } catch (Exception e) {
            logger.error("analyzeDocument捕获到异常", e);
            result.put("success", false);
            result.put("message", "文档分析失败: " + e.getMessage());
        }
        return result;
    }

    @Override
    public Map<String, Object> analyzeDocument(String content, String analysisType) throws IOException {
        logger.info("analyzeDocument(String, String)方法被调用，分析类型: {}", analysisType);
        Map<String, Object> result = new HashMap<>();

        // 1. 准备请求头
        logger.info("正在准备请求头...");
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("api-token", apiKey);
        logger.info("请求头准备完成");

        // 2. 准备请求体
        logger.info("正在准备请求体...");
        Map<String, Object> requestBody = new HashMap<>();
        requestBody.put("model", "/models/DeepSeek-V3");
        String fileContent = content;

        // 将内容分段
        List<String> segments = splitContent(fileContent);
        List<Map<String, String>> allSuggestions = new ArrayList<>();
        for (int i = 0; i < segments.size(); i++) {
            String segment = segments.get(i);
            logger.info("正在处理第 {}/{} 个片段，长度: {}", i + 1, segments.size(), segment.length());
            List<Map<String, String>> messages = new ArrayList<>();
            Map<String, String> systemMessage = new HashMap<>();
            systemMessage.put("role", "system");
            systemMessage.put("content", aiSystemMessageConfig.getSystemMessageContent());
            messages.add(systemMessage);
            Map<String, String> userMessage = new HashMap<>();
            userMessage.put("role", "user");
            String askContent = String.format("分析类型：%s\n\n文档内容：\n%s", analysisType, segment);
            userMessage.put("content", askContent);
            messages.add(userMessage);
            Map<String, Object> segmentRequestBody = new HashMap<>(requestBody);
            segmentRequestBody.put("messages", messages);
            segmentRequestBody.put("stream", true);
            segmentRequestBody.put("max_tokens", 2048);
            segmentRequestBody.put("temperature", 0.1);
            segmentRequestBody.put("n", 1);
            segmentRequestBody.put("presence_penalty", 0.0);
            segmentRequestBody.put("frequency_penalty", 0.0);
            segmentRequestBody.put("top_p", 0.1);
            logger.info("请求体准备完成，消息内容长度: {}", segment.length());
            HttpEntity<Map<String, Object>> requestEntity = new HttpEntity<>(segmentRequestBody, headers);
            logger.info("正在发送请求到AI服务: {}", apiUrl);
            try {
                ResponseEntity<String> response = callAIServiceWithRetry(apiUrl, requestEntity);
                if (response.getStatusCode() == HttpStatus.OK && response.getBody() != null) {
                    String[] events = response.getBody().split("\n\n");
                    logger.info("收到 {} 个SSE事件", events.length);
                    boolean hasError = false;
                    StringBuilder accumulatedContent = new StringBuilder();
                    for (String event : events) {
                        if (event.startsWith("error:")) {
                            logger.error("收到错误事件: {}", event);
                            hasError = true;
                            break;
                        }
                        if (event.startsWith("data:")) {
                            String jsonData = event.substring(5).trim();
                            if (jsonData.equals("[DONE]")) {
                                logger.info("收到完成标记 [DONE]");
                                if (accumulatedContent.length() > 0) {
                                    String finalContent = accumulatedContent.toString();
                                    logger.info("处理累积的内容: {}", finalContent);
                                    List<Map<String, String>> suggestions = new ArrayList<>();
                                    parseSuggestions(finalContent, suggestions);
                                    allSuggestions.addAll(suggestions);
                                    accumulatedContent = new StringBuilder();
                                }
                                continue;
                            }
                            try {
                                Map<String, Object> eventData = objectMapper.readValue(jsonData, Map.class);
                                List<Map<String, Object>> choices = (List<Map<String, Object>>) eventData.get("choices");
                                if (choices != null && !choices.isEmpty()) {
                                    Map<String, Object> choice = choices.get(0);
                                    Map<String, Object> delta = (Map<String, Object>) choice.get("delta");
                                    if (delta != null && delta.containsKey("content")) {
                                        String contentPiece = (String) delta.get("content");
                                        accumulatedContent.append(contentPiece);
                                    }
                                }
                            } catch (Exception e) {
                                logger.error("解析SSE数据时出错: {}", e.getMessage(), e);
                            }
                        }
                    }
                    if (hasError) {
                        logger.error("AI服务返回了错误事件，跳过当前片段");
                        continue;
                    }
                } else {
                    logger.error("AI服务返回错误状态码: {}，响应体: {}", response.getStatusCode(), response.getBody());
                }
            } catch (Exception e) {
                logger.error("请求处理失败: {}", e.getMessage(), e);
                continue;
            }
        }
        result.put("suggestions", allSuggestions);
        return result;
    }

    private List<String> splitContent(String content) {
        List<String> segments = new ArrayList<>();
        int maxLength = MAX_SEGMENT_SIZE;
        
        // 按段落分割
        String[] paragraphs = content.split("\n");
        StringBuilder currentSegment = new StringBuilder();
        
        for (String paragraph : paragraphs) {
            // 如果当前段落加上现有内容超过最大长度，先保存当前片段
            if (currentSegment.length() + paragraph.length() + 1 > maxLength) {
                if (currentSegment.length() > 0) {
                    segments.add(currentSegment.toString());
                    currentSegment = new StringBuilder();
                }
                // 如果单个段落超过最大长度，需要进一步分割
                if (paragraph.length() > maxLength) {
                    int start = 0;
                    while (start < paragraph.length()) {
                        int end = Math.min(start + maxLength, paragraph.length());
                        // 尝试在句子或标点符号处分割
                        if (end < paragraph.length()) {
                            int lastPeriod = paragraph.lastIndexOf("。", end);
                            int lastComma = paragraph.lastIndexOf("，", end);
                            int lastSpace = paragraph.lastIndexOf(" ", end);
                            int splitPoint = Math.max(Math.max(lastPeriod, lastComma), lastSpace);
                            if (splitPoint > start) {
                                end = splitPoint + 1;
                            }
                        }
                        segments.add(paragraph.substring(start, end));
                        start = end;
                    }
                } else {
                    currentSegment.append(paragraph);
                }
            } else {
                if (currentSegment.length() > 0) {
                    currentSegment.append("\n");
                }
                currentSegment.append(paragraph);
            }
        }
        
        if (currentSegment.length() > 0) {
            segments.add(currentSegment.toString());
        }
        
        logger.info("内容已分割为 {} 个片段", segments.size());
        return segments;
    }

    private void parseSuggestions(String content, List<Map<String, String>> suggestions) {
        logger.info("parseSuggestions方法被调用");
        logger.info("AI原始返回内容: {}", content);
        logger.info("开始解析AI返回内容: {}", content);
        try {
            if (content == null || content.trim().isEmpty()) {
                logger.warn("AI返回内容为空");
                return;
            }
            // 用正则分割，兼容"原文："前后可能的空格
            String[] blocks = content.split("\\s*原文[：:]{1}\\s*");
            for (String block : blocks) {
                block = block.trim();
                if (block.isEmpty()) continue;
                logger.info("正在解析建议块: {}", block);
                String[] lines = block.split("\\r?\\n");
                String originalText = "";
                String replacementText = "";
                String comment = "";
                for (String line : lines) {
                    String l = line.trim();
                    if (originalText.isEmpty()) {
                        originalText = l;
                        continue;
                    }
                    // 兼容全角/半角冒号
                    if (l.startsWith("建议：") || l.startsWith("建议:")) {
                        replacementText = l.substring(3).trim();
                    } else if (l.startsWith("原因：") || l.startsWith("原因:")) {
                        comment = l.substring(3).trim();
                    } else if (l.startsWith("位置：") || l.startsWith("位置:")) {
                        // 可选字段
                    }
                }
                logger.info("提取结果：原文='{}', 建议='{}', 原因='{}'", originalText, replacementText, comment);
                // 优化过滤逻辑：只要说明中包含“无需修改”，就跳过该建议
                // 新增过滤逻辑：如果说明内容为“文档内容完整，未发现需要修改的错误。”，也跳过该建议
                if (comment != null && (comment.contains("无需修改") || comment.contains("未发现需要修改") || comment.contains("列表标签错误"))) {
                    logger.info("该建议说明为'无需修改'，已忽略: 原文='{}'", originalText);
                    continue;
                }
                // 新增过滤逻辑：如建议内容仅为结构标记（如标签），则跳过该建议
                String tagPattern = "^\\[.*?\\].*?\\[/.*?\\d*\\]$";
                if (originalText.matches(tagPattern) && (replacementText.isEmpty() || replacementText.matches(tagPattern))) {
                    logger.info("建议内容仅为结构标记，已忽略: 原文='{}', 建议='{}'", originalText, replacementText);
                    continue;
                }
                if (!originalText.isEmpty() && !replacementText.isEmpty()) {
                    Map<String, String> suggestion = new HashMap<>();
                    suggestion.put("originalText", originalText);
                    suggestion.put("replacementText", replacementText);
                    suggestion.put("comment", comment.isEmpty() ? "格式或术语错误" : comment);
                    suggestions.add(suggestion);
                    logger.info("成功采纳建议: {}", suggestion);
                } else {
                    logger.warn("建议块缺少必要字段，已跳过: {}", block);
                }
            }
            logger.info("解析完成，共找到 {} 条建议", suggestions.size());
        } catch (Exception e) {
            logger.error("解析建议内容时发生严重错误: {}", e.getMessage(), e);
        }
        logger.info("parseSuggestions方法结束，最终建议数量: {}", suggestions.size());
    }

    @Override
    public Map<String, Object> learnErrorExample(String originalText, String correctedText, 
                                               String errorType, String explanation) {
        logger.info("开始学习错误示例: 类型={}, 原文={}, 修正={}", errorType, originalText, correctedText);
        
        try {
            // 1. 准备请求头
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.set("Authorization", "Bearer " + apiKey);

            // 2. 准备请求体
            Map<String, Object> requestBody = new HashMap<>();
            requestBody.put("model", "/models/DeepSeek-V3");
            
            List<Map<String, String>> messages = new ArrayList<>();
            
            Map<String, String> systemMessage = new HashMap<>();
            systemMessage.put("role", "system");
            systemMessage.put("content", "你是一个文档检查助手，正在学习新的错误示例。");
            messages.add(systemMessage);
            
            Map<String, String> userMessage = new HashMap<>();
            userMessage.put("role", "user");
            userMessage.put("content", String.format("请学习以下错误示例：\n原文：%s\n修正：%s\n类型：%s\n说明：%s",
                originalText, correctedText, errorType, explanation));
            messages.add(userMessage);
            
            requestBody.put("messages", messages);
            requestBody.put("max_tokens", 1024);
            requestBody.put("temperature", 0.3);
            requestBody.put("n", 1);

            // 3. 创建请求实体
            HttpEntity<Map<String, Object>> requestEntity = new HttpEntity<>(requestBody, headers);

            // 4. 发送请求
            logger.info("正在发送学习请求到AI服务...");
            ResponseEntity<Map> response = restTemplate.exchange(
                apiUrl + "/models/DeepSeek-V3",
                HttpMethod.POST,
                requestEntity,
                Map.class
            );
            logger.info("收到AI服务响应: {}", response.getBody());

            // 5. 处理响应
            Map<String, Object> result = new HashMap<>();
            if (response.getStatusCode() == HttpStatus.OK && response.getBody() != null) {
                result.put("success", true);
                result.put("message", "错误示例学习成功");
                logger.info("错误示例学习成功");
            } else {
                result.put("success", false);
                result.put("message", "AI服务返回错误状态码: " + response.getStatusCode());
                logger.error("AI服务返回错误状态码: {}", response.getStatusCode());
            }
            
            return result;
            
        } catch (Exception e) {
            logger.error("学习错误示例时发生错误", e);
            Map<String, Object> errorResult = new HashMap<>();
            errorResult.put("success", false);
            errorResult.put("message", "学习错误示例时发生错误: " + e.getMessage());
            return errorResult;
        }
    }

    /**
     * 获取段落的编号文本（如：1、I、A、一等）
     */
    private String getNumberingText(int level, String format) {
        try {
            // 根据格式生成编号文本
            switch (format) {
                case "decimal":
                    return String.valueOf(level + 1);
                case "upperRoman":
                    return toRoman(level + 1).toUpperCase();
                case "lowerRoman":
                    return toRoman(level + 1).toLowerCase();
                case "upperLetter":
                    return toLetter(level + 1).toUpperCase();
                case "lowerLetter":
                    return toLetter(level + 1).toLowerCase();
                case "chineseCounting":
                    return toChinese(level + 1);
                default:
                    return String.valueOf(level + 1);
            }
        } catch (Exception e) {
            logger.warn("生成编号文本失败: {}", e.getMessage());
            return "";
        }
    }

    /**
     * 将数字转换为罗马数字（如：I、II、III）
     */
    private String toRoman(int num) {
        if (num < 1 || num > 3999) {
            return String.valueOf(num);
        }

        String[] thousands = {"", "M", "MM", "MMM"};
        String[] hundreds = {"", "C", "CC", "CCC", "CD", "D", "DC", "DCC", "DCCC", "CM"};
        String[] tens = {"", "X", "XX", "XXX", "XL", "L", "LX", "LXX", "LXXX", "XC"};
        String[] ones = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX"};

        return thousands[num / 1000] +
               hundreds[(num % 1000) / 100] +
               tens[(num % 100) / 10] +
               ones[num % 10];
    }

    /**
     * 将数字转换为字母（如：A、B、C）
     */
    private String toLetter(int num) {
        if (num < 1) return String.valueOf(num);
        
        StringBuilder result = new StringBuilder();
        while (num > 0) {
            num--;
            result.insert(0, (char)('a' + (num % 26)));
            num /= 26;
        }
        return result.toString();
    }

    /**
     * 将数字转换为中文数字（如：一、二、三）
     */
    private String toChinese(int num) {
        if (num < 1) return String.valueOf(num);
        
        String[] chinese = {"零", "一", "二", "三", "四", "五", "六", "七", "八", "九", "十"};
        if (num <= 10) return chinese[num];
        if (num < 20) return "十" + chinese[num % 10];
        if (num < 100) return chinese[num / 10] + "十" + (num % 10 == 0 ? "" : chinese[num % 10]);
        if (num < 1000) return chinese[num / 100] + "百" + (num % 100 == 0 ? "" : toChinese(num % 100));
        return String.valueOf(num);
    }

    // 辅助方法：根据格式类型格式化编号文本
    private String formatNumber(BigInteger numVal, String format) {
        if (format == null) return "";
        
        switch (format) {
            case "decimal": // 1, 2, 3...
                return numVal.toString();
            case "upperRoman": // I, II, III...
                return toRoman(numVal.intValue()).toUpperCase();
            case "lowerRoman": // i, ii, iii...
                return toRoman(numVal.intValue()).toLowerCase();
            case "upperLetter": // A, B, C...
                return toLetter(numVal.intValue()).toUpperCase();
            case "lowerLetter": // a, b, c...
                return toLetter(numVal.intValue()).toLowerCase();
            case "chineseCounting": // 一, 二, 三...
                return toChinese(numVal.intValue());
            default:
                return numVal.toString();
        }
    }
}