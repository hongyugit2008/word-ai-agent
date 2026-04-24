package com.wordAI.wordAIprocessorApp.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.util.FileCopyUtils;

import javax.annotation.PostConstruct;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

@Configuration
public class AISystemMessageConfig {
    private static final Logger logger = LoggerFactory.getLogger(AISystemMessageConfig.class);
    
    @Value("classpath:ai-system-message_CN.txt")
    private Resource systemMessageResource;
    
    private String systemMessageContent;
    
    // 特殊字符转义模式
    private static final Pattern SPECIAL_CHARS = Pattern.compile("[\\\\\"\n\r\t]");
    
    @PostConstruct
    public void init() {
        try {
            // 读取文件内容
            try (Reader reader = new InputStreamReader(systemMessageResource.getInputStream(), StandardCharsets.UTF_8)) {
                String content = FileCopyUtils.copyToString(reader);
                
                // 处理特殊字符
                content = escapeSpecialChars(content);
                
                // 移除BOM标记（如果存在）
                content = removeBOM(content);
                
                // 规范化换行符
                content = normalizeLineEndings(content);
                
                this.systemMessageContent = content;
                logger.info("成功加载AI系统消息配置，内容长度: {}", content.length());
                logger.debug("AI系统消息内容: {}", content);
            }
        } catch (IOException e) {
            logger.error("加载AI系统消息配置文件失败: {}", e.getMessage(), e);
            throw new RuntimeException("无法加载AI系统消息配置", e);
        }
    }
    
    private String escapeSpecialChars(String content) {
        StringBuilder result = new StringBuilder();
        for (char c : content.toCharArray()) {
            switch (c) {
                case '\\': result.append("\\\\"); break;
                case '\"': result.append("\\\""); break;
                case '\n': result.append("\\n"); break;
                case '\r': result.append("\\r"); break;
                case '\t': result.append("\\t"); break;
                default: result.append(c);
            }
        }
        return result.toString();
    }
    
    private String removeBOM(String content) {
        if (content.startsWith("\uFEFF")) {
            return content.substring(1);
        }
        return content;
    }
    
    private String normalizeLineEndings(String content) {
        return content.replaceAll("\\r\\n|\\r", "\n");
    }
    
    public String getSystemMessageContent() {
        return systemMessageContent;
    }
} 