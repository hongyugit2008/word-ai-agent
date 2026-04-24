package com.wordAI.wordAIprocessorApp.service;

import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

public interface DocumentProcessingService {

    /**
     * 处理文档
     * @param file 上传的文件
     * @return 处理结果
     */
    CompletableFuture<Map<String, Object>> processDocument(MultipartFile file);

    /**
     * 导入错误示例
     * @param file 上传的文件
     * @return 导入结果
     */
    Map<String, Object> importErrorExamples(MultipartFile file);

    /**
     * 分析文档，返回AI建议列表
     */
    Map<String, Object> analyzeDocument(MultipartFile file) throws IOException;

    /**
     * 只应用用户选择的建议到文档对象
     */
    void applySelectedSuggestions(org.apache.poi.xwpf.usermodel.XWPFDocument document, java.util.List<java.util.Map<String, String>> selectedSuggestions);
}