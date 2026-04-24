package com.wordAI.wordAIprocessorApp.service;

import org.springframework.core.io.Resource;
import java.util.List;
import java.util.Map;

public interface ReportService {
    /**
     * 生成报告文件
     * @param fileName 原始文件名
     * @param suggestions 建议列表
     * @return 生成的报告文件名
     */
    String generateReport(String fileName, List<Map<String, String>> suggestions);

    /**
     * 加载文件作为资源
     * @param fileName 文件名
     * @return 文件资源
     */
    Resource loadFileAsResource(String fileName);

    /**
     * 删除文件
     * @param fileName 文件名
     * @return 是否删除成功
     */
    boolean deleteFile(String fileName);

    List<Map<String, Object>> listReports();
} 