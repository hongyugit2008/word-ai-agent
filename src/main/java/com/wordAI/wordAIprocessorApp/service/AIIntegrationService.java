package com.wordAI.wordAIprocessorApp.service;

import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Map;

public interface AIIntegrationService {

    /**
     * 分析Word文档并返回修改建议
     * @param file Word文档文件
     * @param analysisType 分析类型（样式检查、内容检查、翻译等）
     * @return 包含AI分析结果的Map
     * @throws IOException 文件处理异常
     */
    Map<String, Object> analyzeDocument(MultipartFile file, String analysisType) throws IOException;

    /**
     * 分析字符串内容并返回修改建议
     * @param content 待分析的字符串内容
     * @param analysisType 分析类型（样式检查、内容检查、翻译等）
     * @return 包含AI分析结果的Map
     * @throws IOException 文件处理异常
     */
    Map<String, Object> analyzeDocument(String content, String analysisType) throws IOException;

    /**
     * 学习错误示例
     * @param originalText 原始文本
     * @param correctedText 修正后的文本
     * @param errorType 错误类型
     * @param explanation 解释说明
     * @return 学习结果
     */
    Map<String, Object> learnErrorExample(String originalText, String correctedText, String errorType, String explanation);
}