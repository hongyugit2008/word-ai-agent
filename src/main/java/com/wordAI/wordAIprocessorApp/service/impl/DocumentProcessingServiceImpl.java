package com.wordAI.wordAIprocessorApp.service.impl;

import com.wordAI.wordAIprocessorApp.service.AIIntegrationService;
import com.wordAI.wordAIprocessorApp.service.DocumentProcessingService;
import com.wordAI.wordAIprocessorApp.service.ReportService;
import com.wordAI.wordAIprocessorApp.config.AIConfig;
import org.apache.poi.xwpf.usermodel.*;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.*;
import java.math.BigInteger;
import java.util.*;
import java.util.Base64;
import java.util.concurrent.CompletableFuture;

@Service
public class DocumentProcessingServiceImpl implements DocumentProcessingService {

    private static final Logger logger = LoggerFactory.getLogger(DocumentProcessingServiceImpl.class);
    private final AIIntegrationService aiIntegrationService;
    private final ReportService reportService;
    private final AIConfig aiConfig;

    @Autowired
    public DocumentProcessingServiceImpl(AIIntegrationService aiIntegrationService, ReportService reportService, AIConfig aiConfig) {
        this.aiIntegrationService = aiIntegrationService;
        this.reportService = reportService;
        this.aiConfig = aiConfig;
    }

    @Override
    @Async("taskExecutor")
    public CompletableFuture<Map<String, Object>> processDocument(MultipartFile file) {
        Map<String, Object> result = new HashMap<>();
        try {
            // 1. 提取文本内容
            String content = extractTextFromDocument(file);
            logger.info("文档内容提取完成，开始分析...");
            
            // 2. 调用AI服务进行分析
            Map<String, Object> aiResponse = aiIntegrationService.analyzeDocument(file, "content");
            
            // 3. 处理AI响应
            List<Map<String, String>> suggestions = new ArrayList<>();
            if (aiResponse != null && aiResponse.containsKey("suggestions")) {
                Object suggestionsObj = aiResponse.get("suggestions");
                if (suggestionsObj instanceof List) {
                    suggestions = (List<Map<String, String>>) suggestionsObj;
                }
            }
            
            // 4. 生成报告
            String reportFileName = reportService.generateReport(file.getOriginalFilename(), suggestions);
            
            // 5. 处理文档并保存修改
            byte[] processedDocumentBytes;
            try (XWPFDocument document = new XWPFDocument(file.getInputStream())) {
                // 应用所有建议到文档
                processAIResponse(document, aiResponse);
                
                // 保存修改后的文档到字节数组
                try (ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {
                    document.write(outputStream);
                    processedDocumentBytes = outputStream.toByteArray();
                }
            }
            
            // 6. 设置返回结果
            result.put("suggestions", suggestions);
            result.put("suggestionsCount", suggestions.size());
            result.put("reportFileName", reportFileName);
            result.put("fileName", file.getOriginalFilename());
            result.put("processedDocument", Base64.getEncoder().encodeToString(processedDocumentBytes));
            
            //logger.info("文档处理完成，返回结果: {}", result);
            return CompletableFuture.completedFuture(result);
        } catch (Exception e) {
            logger.error("处理文档时发生错误", e);
            CompletableFuture<Map<String, Object>> future = new CompletableFuture<>();
            future.completeExceptionally(e);
            return future;
        }
    }

    @Override
    public Map<String, Object> importErrorExamples(MultipartFile file) {
        Map<String, Object> result = new HashMap<>();
        try {
            // 实现错误示例导入逻辑
            result.put("success", true);
            result.put("message", "错误示例导入成功");
            return result;
        } catch (Exception e) {
            logger.error("导入错误示例时发生错误", e);
            result.put("success", false);
            result.put("message", "导入错误示例失败: " + e.getMessage());
            return result;
        }
    }

    @Override
    public Map<String, Object> analyzeDocument(MultipartFile file) throws IOException {
        String content = extractTextFromDocument(file);
        return aiIntegrationService.analyzeDocument(content, "content");
    }

    private String extractTextFromDocument(MultipartFile file) throws IOException {
        try (XWPFDocument document = new XWPFDocument(file.getInputStream())) {
            StringBuilder content = new StringBuilder();
            int currentLine = 0;
            boolean contentStarted = false;
            Set<String> skipStyles = aiConfig.getDocumentProcessing().getSkipStyles();
            for (XWPFParagraph paragraph : document.getParagraphs()) {
                currentLine++;
                String text = paragraph.getText().trim();
                if (text.isEmpty()) continue;
                String style = paragraph.getStyle();
                logger.debug("[调试] 段落{} 样式:{} 内容:{}", currentLine, style, text);

                // 跳过指定样式
                if (style != null && skipStyles.contains(style)) {
                    continue;
                }

                // 检查正文开始
                if (!contentStarted && "1".equals(style)) {
                    contentStarted = true;
                }

                // 跳过正文开始前的内容
                if (!contentStarted) {
                    continue;
                }

                // 样式识别和标记逻辑
                if (style != null) {
                    switch (style) {
                        case "a7":
                            content.append("[题注]").append(text).append("[/题注]\n\n");
                            break;
                        case "1":
                            content.append("[标题1]").append(text).append("[/标题1]\n\n");
                            break;
                        case "2":
                            content.append("[标题2]").append(text).append("[/标题2]\n\n");
                            break;
                        case "3":
                            content.append("[标题3]").append(text).append("[/标题3]\n\n");
                            break;
                        case "4":
                            content.append("[标题4]").append(text).append("[/标题4]\n\n");
                            break;
                        case "11asiainfocn":
                            content.append("[一级有序列表]").append(text).append("[/一级有序列表]\n\n");
                            break;
                        case "a2asiainfocn":
                            content.append("[二级有序列表]").append(text).append("[/二级有序列表]\n\n");
                            break;
                        case "1-asiainfocn":
                            content.append("[一级无序列表]").append(text).append("[/一级无序列表]\n\n");
                            break;
                        case "2-asiainfocn":
                            content.append("[二级无序列表]").append(text).append("[/二级无序列表]\n\n");
                            break;
                        case "asiainfocn0":
                            content.append("[表题注]").append(text).append("[/表题注]\n\n");
                            break;
                        case "asiainfocn":
                            content.append("[图题注]").append(text).append("[/图题注]\n\n");
                            break;
                        default:
                            content.append(text).append("\n\n");
                    }
                } else {
                    content.append(text).append("\n\n");
                }
            }

            StringBuilder contentTmp = new StringBuilder();
            // 处理表格
            for (XWPFTable table : document.getTables()) {
                currentLine++;
                content.append("<table>");  // 表格开始标记
                for (XWPFTableRow row : table.getRows()) {
                    currentLine++;
                    content.append("<tr>");  // 行开始标记
                    for (XWPFTableCell cell : row.getTableCells()) {
                        content.append("<td>");  // 单元格开始标记
                        for (XWPFParagraph paragraph : cell.getParagraphs()) {
                            String text = paragraph.getText().trim();
                            if (!text.isEmpty()) {
                                String style = paragraph.getStyle();
                                if (style == null) style = "正文";
                                logger.debug("[调试] 表格段落{} 样式:{} 内容:{}", currentLine, style, text);
                                content.append(text);
                                contentTmp.append(text);
                            } else {
                                content.append("空白单元格");
                                contentTmp.append("空白单元格");
                            }
                        }
                        content.append("</td>");  // 单元格结束标记
                    }
                    content.append("</tr>\n");  // 行结束标记
                }
                content.append("</table>\n\n");  // 表格结束标记
                logger.debug("xxx Cotent:{}", contentTmp);
            }
            logger.debug("文档内容提取完成，总行数: {}", currentLine);
            contentTmp = null;
            return content.toString();
        }
    }

    private List<String> splitContent(String content) {
        List<String> segments = new ArrayList<>();
        String[] paragraphs = content.split("\\n\\n");
        int segIdx = 0;
        for (String paragraph : paragraphs) {
            String para = paragraph.trim();
            if (para.isEmpty()) continue;
            segments.add(para);
            logger.debug("[调试] 分段{}: {}", ++segIdx, para);
        }
        logger.info("内容已分割为 {} 个片段", segments.size());
        return segments;
    }

    private boolean isChapterTitle(XWPFParagraph paragraph) {
        // 检查段落样式
        if (paragraph.getStyle() != null) {
            String styleName = paragraph.getStyle().toLowerCase();
            if (styleName.contains("heading") || styleName.contains("title")) {
                return true;
            }
        }

        // 检查文本格式
        String text = paragraph.getText().trim();
        return text.matches("^第[一二三四五六七八九十百千万]+章.*$") || // 中文章节
               text.matches("^\\d+\\.\\d+.*$") || // 数字子章节（如 1.1）
               text.matches("^\\d+\\..*$") || // 数字章节（如 1.）
               text.matches("^[一二三四五六七八九十百千万]+、.*$") || // 中文编号
               text.matches("^[A-Z]\\..*$"); // 字母编号（如 A.）
    }

    private String extractChapterNumber(XWPFParagraph paragraph) {
        String text = paragraph.getText().trim();
        
        // 从样式名称中提取章节级别
        if (paragraph.getStyle() != null) {
            String styleName = paragraph.getStyle().toLowerCase();
            if (styleName.contains("heading")) {
                if (styleName.contains("1")) return "1";
                if (styleName.contains("2")) return "1.1";
                if (styleName.contains("3")) return "1.1.1";
                if (styleName.contains("4")) return "1.1.1.1";
            }
        }

        // 从文本中提取章节编号
        if (text.matches("^第[一二三四五六七八九十]+章.*$")) {
            return text.replaceAll("^第([一二三四五六七八九十]+)章.*$", "$1");
        } else if (text.matches("^\\d+\\.\\d+.*$")) {
            return text.replaceAll("^(\\d+\\.\\d+).*$", "$1");
        } else if (text.matches("^\\d+\\..*$")) {
            return text.replaceAll("^(\\d+)\\..*$", "$1");
        } else if (text.matches("^[一二三四五六七八九十]+、.*$")) {
            return text.replaceAll("^([一二三四五六七八九十]+)、.*$", "$1");
        } else if (text.matches("^[A-Z]\\..*$")) {
            return text.replaceAll("^([A-Z])\\..*$", "$1");
        }

        return null;
    }

    private void processAIResponse(XWPFDocument document, Map<String, Object> aiResponse) {
        logger.info("开始处理AI响应...");
        if (aiResponse.containsKey("suggestions")) {
            List<Map<String, String>> suggestions = (List<Map<String, String>>) aiResponse.get("suggestions");
            logger.info("收到 {} 条修改建议", suggestions.size());
            
            for (Map<String, String> suggestion : suggestions) {
                String originalText = suggestion.get("originalText");
                String replacementText = suggestion.get("replacementText");
                String comment = suggestion.get("comment");
                String errorType = suggestion.get("errorType");
                
                logger.info("处理建议: 类型={}, 原文={}, 替换为={}, 说明={}", 
                    errorType, originalText, replacementText, comment);
                
                applySuggestionToDocument(document, originalText, replacementText, comment, errorType);
            }
        } else {
            logger.info("AI响应中没有修改建议");
        }
    }

    private void applySuggestionToDocument(XWPFDocument document, String originalText, 
                                         String replacementText, String comment, String errorType) {
        logger.info("正在应用修改建议...");
        // 1. 在段落中查找文本
        for (XWPFParagraph paragraph : document.getParagraphs()) {
            String paraText = paragraph.getText();
            if (paraText.contains(originalText)) {
                // 2. 在段落中定位具体位置
                for (XWPFRun run : paragraph.getRuns()) {
                    String runText = run.getText(0);
                    if (runText != null && runText.contains(originalText)) {
                        // 3. 替换文本
                        String newText = runText.replace(originalText, replacementText);
                        run.setText(newText, 0);
                        
                        // 4. 添加批注
                        addComment(document, paragraph, originalText, 
                                 String.format("错误类型: %s\n建议: %s", errorType, comment));
                        break;
                    }
                }
            }
        }
        
        // 5. 在表格中查找文本
        for (XWPFTable table : document.getTables()) {
            for (XWPFTableRow row : table.getRows()) {
                for (XWPFTableCell cell : row.getTableCells()) {
                    for (XWPFParagraph paragraph : cell.getParagraphs()) {
                        String paraText = paragraph.getText();
                        if (paraText.contains(originalText)) {
                            for (XWPFRun run : paragraph.getRuns()) {
                                String runText = run.getText(0);
                                if (runText != null && runText.contains(originalText)) {
                                    String newText = runText.replace(originalText, replacementText);
                                    run.setText(newText, 0);
                                    
                                    addComment(document, paragraph, originalText,
                                             String.format("错误类型: %s\n建议: %s", errorType, comment));
                                    break;
                                }
                            }
                        }
                    }
                }
            }
        }
        logger.info("修改建议应用完成");
    }

    private void addComment(XWPFDocument document, XWPFParagraph paragraph, 
                          String originalText, String comment) {
        try {
            String author = "AI Checker";
            BigInteger commentId = BigInteger.valueOf(System.currentTimeMillis());

            // 1. 获取或创建批注部件
            XWPFComments comments = document.getDocComments();
            if (comments == null) {
                comments = document.createComments();
            }

            // 2. 创建批注
            CTComment ctComment = comments.getCtComments().addNewComment();
            ctComment.setId(commentId);
            ctComment.setAuthor(author);
            ctComment.setInitials("AI");
            
            // 3. 设置批注内容
            CTP commentP = ctComment.addNewP();
            CTR commentR = commentP.addNewR();
            CTText commentT = commentR.addNewT();
            commentT.setStringValue(comment);

            // 4. 在段落中插入批注引用
            CTP ctp = paragraph.getCTP();
            
            // 开始标记
            CTMarkupRange start = ctp.addNewCommentRangeStart();
            start.setId(commentId);
            
            // 结束标记
            CTMarkupRange end = ctp.addNewCommentRangeEnd();
            end.setId(commentId);
            
            // 批注引用
            CTR commentRef = ctp.addNewR();
            commentRef.addNewCommentReference().setId(commentId);

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    @Override
    public void applySelectedSuggestions(XWPFDocument document, List<Map<String, String>> selectedSuggestions) {
        if (selectedSuggestions == null || selectedSuggestions.isEmpty()) return;
        for (Map<String, String> suggestion : selectedSuggestions) {
            String originalText = suggestion.get("originalText");
            String replacementText = suggestion.get("replacementText");
            String comment = suggestion.get("comment");
            String errorType = suggestion.get("errorType");
            applySuggestionToDocument(document, originalText, replacementText, comment, errorType);
        }
    }
}