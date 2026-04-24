package com.wordAI.wordAIprocessorApp.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import java.util.HashSet;
import java.util.Set;

@Configuration
@ConfigurationProperties(prefix = "ai")
public class AIConfig {
    private System system = new System();
    private DocumentProcessing documentProcessing = new DocumentProcessing();

    public System getSystem() {
        return system;
    }

    public void setSystem(System system) {
        this.system = system;
    }

    public DocumentProcessing getDocumentProcessing() {
        return documentProcessing;
    }

    public void setDocumentProcessing(DocumentProcessing documentProcessing) {
        this.documentProcessing = documentProcessing;
    }

    public static class System {
        private String message;

        public String getMessage() {
            return message;
        }

        public void setMessage(String message) {
            this.message = message;
        }
    }

    public static class DocumentProcessing {
        private Set<String> skipStyles = new HashSet<>();

        public DocumentProcessing() {
            // 初始化默认的跳过的样式列表
            skipStyles.add("asiainfocn3");    // Word样式名：封面标题
            skipStyles.add("asiainfocn5");    // Word样式名：修订记录标题、表/图目录标题
            skipStyles.add("a5");             // Word样式名：主目录标题
            skipStyles.add("TOC1");           // Word样式名：目录一级
            skipStyles.add("TOC2");           // Word样式名：目录二级
            skipStyles.add("TOC3");           // Word样式名：目录三级
            skipStyles.add("1asiainfocn");    // Word样式名：目录内容
            skipStyles.add("1asiainfocn1");   // Word样式名：代码1级缩进
            skipStyles.add("asiainfocn1");    // Word样式名：代码缩进
        }

        public Set<String> getSkipStyles() {
            return skipStyles;
        }

        public void setSkipStyles(Set<String> skipStyles) {
            this.skipStyles = skipStyles;
        }
        
        public void setSkipStyles(String skipStyles) {
            // 支持从配置文件字符串设置样式列表（逗号分隔）
            if (skipStyles != null && !skipStyles.trim().isEmpty()) {
                this.skipStyles = new HashSet<>();
                String[] styles = skipStyles.split(",");
                for (String style : styles) {
                    this.skipStyles.add(style.trim());
                }
            }
        }
    }
}
