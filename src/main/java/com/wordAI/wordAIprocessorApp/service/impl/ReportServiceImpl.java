package com.wordAI.wordAIprocessorApp.service.impl;

import com.wordAI.wordAIprocessorApp.service.ReportService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import javax.annotation.PostConstruct;
import java.io.File;
import java.io.IOException;
import java.net.MalformedURLException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class ReportServiceImpl implements ReportService {
    private static final Logger logger = LoggerFactory.getLogger(ReportServiceImpl.class);

    @Value("${app.report.upload-dir}")
    private String uploadDir;

    @PostConstruct
    public void init() {
        try {
            Path uploadPath = Paths.get(uploadDir);
            logger.info("正在初始化报告目录: {}", uploadPath.toAbsolutePath());

            if (!Files.exists(uploadPath)) {
                logger.info("报告目录不存在，正在创建...");
                Files.createDirectories(uploadPath);
                logger.info("报告目录创建成功: {}", uploadPath.toAbsolutePath());
            } else {
                logger.info("报告目录已存在: {}", uploadPath.toAbsolutePath());
            }

            // 检查目录权限
            if (!Files.isWritable(uploadPath)) {
                String error = String.format("报告目录没有写入权限: %s", uploadPath.toAbsolutePath());
                logger.error(error);
                throw new IOException(error);
            }

            // 检查目录是否为空
            if (Files.isDirectory(uploadPath) && Files.list(uploadPath).findAny().isPresent()) {
                logger.warn("报告目录不为空，可能包含旧文件: {}", uploadPath.toAbsolutePath());
            }

            logger.info("报告目录初始化完成: {}", uploadPath.toAbsolutePath());
        } catch (IOException e) {
            String error = String.format("创建或检查报告目录失败: %s", uploadDir);
            logger.error(error, e);
            throw new RuntimeException(error, e);
        }
    }

    private String repeat(String str, int count) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < count; i++) {
            sb.append(str);
        }
        return sb.toString();
    }

    /**
     * 生成 PDF 格式报告
     */
    public String generatePdfReport(String fileName, List<Map<String, String>> suggestions) {
        try {
            // 创建报告文件名
            String reportFileName = String.format("report_%s.pdf", UUID.randomUUID().toString());

            // 创建报告目录
            Path reportPath = Paths.get(uploadDir);
            if (!Files.exists(reportPath)) {
                Files.createDirectories(reportPath);
            }

            // 构造 HTML 内容（可根据 upload.html 样式调整）
            StringBuilder html = new StringBuilder();
            html.append("<html><head>");
            html.append("<style>");
            html.append(".suggestion-card{margin-bottom:15px;border-left:4px solid #0d6efd;padding-left:8px;}");
            html.append(".original-text{color:#6c757d;}");
            html.append(".replacement-text{color:#198754;}");
            html.append(".comment{font-style:italic;color:#0dcaf0;}");
            html.append(".diff{color:red;background:rgba(255,0,0,0.08);}");
            html.append("</style>");
            html.append("</head><body>");
            html.append("<h2>文档分析报告</h2>");
            html.append("<hr/>");

            if (suggestions != null && !suggestions.isEmpty()) {
                int count = 1;
                for (Map<String, String> suggestion : suggestions) {
                    if (suggestion.get("comment").contains("无错误")) {
                        continue;
                    }
                    html.append("<div class='suggestion-card'>");
                    html.append("<div><b>建议 ").append(count++).append("</b></div>");
                    html.append("<div class='original-text'>原文：").append(highlightDiff(suggestion.get("originalText"), suggestion.get("replacementText"))).append("</div>");
                    html.append("<div class='replacement-text'>建议：").append(highlightDiff(suggestion.get("replacementText"), suggestion.get("originalText"))).append("</div>");
                    if (suggestion.containsKey("comment")) {
                        html.append("<div class='comment'>说明：").append(suggestion.get("comment")).append("</div>");
                    }
                    html.append("</div>");
                }
            } else {
                html.append("<div>文档分析完成，未发现需要修改的内容。</div>");
            }
            html.append("</body></html>");

            // PDF 生成
            Path filePath = reportPath.resolve(reportFileName);
            try (java.io.OutputStream os = Files.newOutputStream(filePath)) {
                com.openhtmltopdf.pdfboxout.PdfRendererBuilder builder = new com.openhtmltopdf.pdfboxout.PdfRendererBuilder();
                builder.withHtmlContent(html.toString(), null);
                builder.toStream(os);
                builder.run();
            }

            logger.info("PDF报告生成成功: {}", reportFileName);
            return reportFileName;
        } catch (Exception e) {
            logger.error("生成PDF报告时发生错误", e);
            throw new RuntimeException("生成PDF报告失败: " + e.getMessage(), e);
        }
    }

    /**
     * 高亮差异字符（简单字符级diff，红色显示不同字符）
     */
    private String highlightDiff(String a, String b) {
        StringBuilder sb = new StringBuilder();
        int maxLen = Math.max(a != null ? a.length() : 0, b != null ? b.length() : 0);
        for (int i = 0; i < maxLen; i++) {
            char charA = (a != null && i < a.length()) ? a.charAt(i) : 0;
            char charB = (b != null && i < b.length()) ? b.charAt(i) : 0;
            if (charA != charB) {
                if (charA != 0) {
                    sb.append("<span class='diff'>").append(charA).append("</span>");
                }
            } else {
                if (charA != 0) {
                    sb.append(charA);
                }
            }
        }
        return sb.toString();
    }

    /**
     * 生成 docx 格式报告
     */
    public String generateDocxReport(String fileName, List<Map<String, String>> suggestions,
                                     java.time.LocalDateTime detectStartTime, java.time.LocalDateTime detectEndTime) {
        try {
            String reportFileName = String.format("report_%s.docx", UUID.randomUUID().toString());
            Path reportPath = Paths.get(uploadDir);
            if (!Files.exists(reportPath)) {
                Files.createDirectories(reportPath);
            }
            Path filePath = reportPath.resolve(reportFileName);

            org.apache.poi.xwpf.usermodel.XWPFDocument doc = new org.apache.poi.xwpf.usermodel.XWPFDocument();

            java.time.format.DateTimeFormatter formatter = java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

            // 标题
            org.apache.poi.xwpf.usermodel.XWPFParagraph title = doc.createParagraph();
            title.setAlignment(org.apache.poi.xwpf.usermodel.ParagraphAlignment.CENTER);
            org.apache.poi.xwpf.usermodel.XWPFRun runTitle = title.createRun();
            runTitle.setText("文档分析报告");
            runTitle.setBold(true);
            runTitle.setFontSize(16);

            // 分隔线+文件名称
            org.apache.poi.xwpf.usermodel.XWPFParagraph line = doc.createParagraph();
            org.apache.poi.xwpf.usermodel.XWPFRun runLine = line.createRun();
            runLine.setText("-----------------------------------------------------");

            line = doc.createParagraph();
            runLine = line.createRun();
            runLine.setText(fileName.substring(0,fileName.length()-5));

            line = doc.createParagraph();
            runLine = line.createRun();
            runLine.setText("-----------------------------------------------------");

            if (suggestions != null && !suggestions.isEmpty()) {
                int count = 1;
                for (Map<String, String> suggestion : suggestions) {
                    if (suggestion.get("comment").contains("无错误")) {
                        continue;
                    }
                    org.apache.poi.xwpf.usermodel.XWPFParagraph p = doc.createParagraph();
                    org.apache.poi.xwpf.usermodel.XWPFRun r = p.createRun();
                    r.setText(String.format("建议 %d", count++));
                    r.setBold(true);

                    // 原文（差异标红）
                    org.apache.poi.xwpf.usermodel.XWPFParagraph p2 = doc.createParagraph();
                    p2.createRun().setText("原文: ");
                    highlightDiffDocx(p2, suggestion.get("originalText"), suggestion.get("replacementText"));

                    // 建议（差异标红）
                    org.apache.poi.xwpf.usermodel.XWPFParagraph p3 = doc.createParagraph();
                    p3.createRun().setText("建议修改: ");
                    highlightDiffDocx(p3, suggestion.get("replacementText"), suggestion.get("originalText"));

                    if (suggestion.containsKey("comment")) {
                        org.apache.poi.xwpf.usermodel.XWPFParagraph p4 = doc.createParagraph();
                        org.apache.poi.xwpf.usermodel.XWPFRun r4 = p4.createRun();
                        r4.setText("说明: " + suggestion.get("comment"));
                        r4.setItalic(true);
                    }

                    // 空行
                    doc.createParagraph();
                }
            } else {
                org.apache.poi.xwpf.usermodel.XWPFParagraph p = doc.createParagraph();
                org.apache.poi.xwpf.usermodel.XWPFRun r = p.createRun();
                r.setText("文档分析完成，未发现需要修改的内容。");
            }

            // 检测时间信息写在结尾，每个时间单独段落
            org.apache.poi.xwpf.usermodel.XWPFParagraph startPara = doc.createParagraph();
            org.apache.poi.xwpf.usermodel.XWPFRun startRun = startPara.createRun();
            startRun.setText("检测开始时间: " + (detectStartTime != null ? detectStartTime.format(formatter) : ""));

            org.apache.poi.xwpf.usermodel.XWPFParagraph endPara = doc.createParagraph();
            org.apache.poi.xwpf.usermodel.XWPFRun endRun = endPara.createRun();
            endRun.setText("检测结束时间: " + (detectEndTime != null ? detectEndTime.format(formatter) : ""));

            try (java.io.OutputStream os = Files.newOutputStream(filePath)) {
                doc.write(os);
            }

            logger.info("DOCX报告生成成功: {}", reportFileName);
            return reportFileName;
        } catch (Exception e) {
            logger.error("生成DOCX报告时发生错误", e);
            throw new RuntimeException("生成DOCX报告失败: " + e.getMessage(), e);
        }
    }

    /**
     * 在 docx 段落中高亮差异字符（红色）
     */
    private void highlightDiffDocx(org.apache.poi.xwpf.usermodel.XWPFParagraph paragraph, String a, String b) {
        int maxLen = Math.max(a != null ? a.length() : 0, b != null ? b.length() : 0);
        for (int i = 0; i < maxLen; i++) {
            char charA = (a != null && i < a.length()) ? a.charAt(i) : 0;
            char charB = (b != null && i < b.length()) ? b.charAt(i) : 0;
            org.apache.poi.xwpf.usermodel.XWPFRun run = paragraph.createRun();
            if (charA != charB) {
                if (charA != 0) {
                    run.setText(String.valueOf(charA));
                    run.setColor("FF0000"); // 红色
                }
            } else {
                if (charA != 0) {
                    run.setText(String.valueOf(charA));
                }
            }
        }
    }

    @Override
    public String generateReport(String fileName, List<Map<String, String>> suggestions) {
        try {
            // 创建报告文件名
            String reportFileName = String.format("report_%s_%s.txt",
                UUID.randomUUID().toString(),
                StringUtils.getFilenameExtension(fileName));

            // 创建报告目录
            Path reportPath = Paths.get(uploadDir);
            if (!Files.exists(reportPath)) {
                Files.createDirectories(reportPath);
            }

            // 创建文本文件
            Path filePath = reportPath.resolve(reportFileName);
            List<String> lines = new ArrayList<>();

            // 添加标题
            lines.add("文档分析报告");
            lines.add("==========================================================");
            lines.add("");

            // 添加建议列表
            if (suggestions != null && !suggestions.isEmpty()) {
                int count = 1;
                for (Map<String, String> suggestion : suggestions) {
                    if (suggestion.get("comment").contains("无错误")) {
                        continue; // 跳过“无错误”的建议
                    }
                    lines.add(String.format("建议 %d", count++));
                    lines.add("---------------------------------");
                    lines.add("原始文本: " + suggestion.get("originalText"));
                    lines.add("建议修改: " + suggestion.get("replacementText"));
                    if (suggestion.containsKey("comment")) {
                        lines.add("说明: " + suggestion.get("comment"));
                    }
                    // if (suggestion.containsKey("location")) {
                    //     lines.add("位置: " + suggestion.get("location"));
                    // }
                    lines.add("");
                }
            } else {
                lines.add("文档分析完成，未发现需要修改的内容。");
            }

            // 写入文件
            Files.write(filePath, lines, StandardCharsets.UTF_8);

            logger.info("报告生成成功: {}", reportFileName);
            return reportFileName;
        } catch (Exception e) {
            logger.error("生成报告时发生错误", e);
            throw new RuntimeException("生成报告失败: " + e.getMessage(), e);
        }
    }

    @Override
    public Resource loadFileAsResource(String fileName) {
        try {
            Path filePath = Paths.get(uploadDir).resolve(fileName).normalize();
            Resource resource = new UrlResource(filePath.toUri());

            if (resource.exists()) {
                return resource;
            } else {
                logger.error("文件不存在: {}", fileName);
                return null;
            }
        } catch (MalformedURLException e) {
            logger.error("加载文件时发生错误: {}", fileName, e);
            return null;
        }
    }

    @Override
    public boolean deleteFile(String fileName) {
        try {
            Path filePath = Paths.get(uploadDir).resolve(fileName).normalize();
            File file = filePath.toFile();

            if (file.exists()) {
                return file.delete();
            } else {
                logger.error("文件不存在: {}", fileName);
                return false;
            }
        } catch (Exception e) {
            logger.error("删除文件时发生错误: {}", fileName, e);
            return false;
        }
    }

    @Override
    public List<Map<String, Object>> listReports() {
        try {
            Path reportPath = Paths.get(uploadDir);
            if (!Files.exists(reportPath)) {
                return new ArrayList<>();
            }

            // 创建日期时间格式化器
            DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

            return Files.list(reportPath)
                .filter(path -> path.toString().endsWith(".txt"))
                .map(path -> {
                    Map<String, Object> reportInfo = new HashMap<>();
                    try {
                        reportInfo.put("fileName", path.getFileName().toString());
                        // 将UTC时间转换为本地时间
                        Instant instant = Files.getLastModifiedTime(path).toInstant();
                        LocalDateTime localDateTime = LocalDateTime.ofInstant(instant, ZoneId.systemDefault());
                        reportInfo.put("creationTime", localDateTime.format(formatter));
                        reportInfo.put("size", Files.size(path));
                    } catch (IOException e) {
                        logger.error("获取文件信息时发生错误: {}", path, e);
                    }
                    return reportInfo;
                })
                .collect(Collectors.toList());
        } catch (IOException e) {
            logger.error("列出报告文件时发生错误", e);
            throw new RuntimeException("获取报告列表失败: " + e.getMessage(), e);
        }
    }
}