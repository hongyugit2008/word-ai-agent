package com.wordAI.wordAIprocessorApp.controller;

import com.wordAI.wordAIprocessorApp.service.DocumentProcessingService;
import com.wordAI.wordAIprocessorApp.service.ReportService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.util.UriUtils;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

@Controller
@RequestMapping("/report")
public class ReportController {
    private static final Logger logger = LoggerFactory.getLogger(ReportController.class);

    @Autowired
    private DocumentProcessingService documentProcessingService;

    @Autowired
    private ReportService reportService;

    @PostMapping("/upload")
    @ResponseBody
    public CompletableFuture<Map<String, Object>> handleFileUpload(@RequestParam("file") MultipartFile file,
                                                                  RedirectAttributes redirectAttributes) {
        logger.info("收到文件上传请求: {}", file.getOriginalFilename());
        return documentProcessingService.processDocument(file);
    }

    @GetMapping("/list")
    public String listReports(Model model) {
        try {
            List<Map<String, Object>> reports = reportService.listReports();
            model.addAttribute("reports", reports);
            return "report/list";
        } catch (Exception e) {
            logger.error("获取报告列表时发生错误", e);
            model.addAttribute("errorMessage", "获取报告列表失败: " + e.getMessage());
            return "report/list";
        }
    }

    @GetMapping("/view/{fileName:.+}")
    public ResponseEntity<Resource> viewFile(@PathVariable String fileName) {
        try {
            // URL解码文件名
            String decodedFileName = UriUtils.decode(fileName, StandardCharsets.UTF_8);
            logger.info("开始查看报告文件: {}", decodedFileName);
            
            Resource resource = reportService.loadFileAsResource(decodedFileName);
            if (resource == null) {
                logger.error("文件不存在: {}", decodedFileName);
                return ResponseEntity.notFound().build();
            }

            String contentType = "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
            String headerValue = "inline; filename=\"" + 
                UriUtils.encode(decodedFileName, StandardCharsets.UTF_8) + "\"";

            logger.info("文件查看成功: {}", decodedFileName);
            return ResponseEntity.ok()
                    .contentType(MediaType.parseMediaType(contentType))
                    .header(HttpHeaders.CONTENT_DISPOSITION, headerValue)
                    .body(resource);
        } catch (Exception e) {
            logger.error("查看文件时发生错误: {}", fileName, e);
            return ResponseEntity.internalServerError().build();
        }
    }

    @GetMapping("/download/{fileName:.+}")
    public ResponseEntity<Resource> downloadFile(@PathVariable String fileName) {
        try {
            // URL解码文件名
            String decodedFileName = UriUtils.decode(fileName, StandardCharsets.UTF_8);
            logger.info("开始下载报告文件: {}", decodedFileName);
            
            Resource resource = reportService.loadFileAsResource(decodedFileName);
            if (resource == null) {
                logger.error("文件不存在: {}", decodedFileName);
                return ResponseEntity.notFound().build();
            }

            String contentType = "application/octet-stream";
            String headerValue = "attachment; filename=\"" + 
                UriUtils.encode(decodedFileName, StandardCharsets.UTF_8) + "\"";

            logger.info("文件下载成功: {}", decodedFileName);
            return ResponseEntity.ok()
                    .contentType(MediaType.parseMediaType(contentType))
                    .header(HttpHeaders.CONTENT_DISPOSITION, headerValue)
                    .body(resource);
        } catch (Exception e) {
            logger.error("下载文件时发生错误: {}", fileName, e);
            return ResponseEntity.internalServerError().build();
        }
    }

    @PostMapping("/delete/{fileName:.+}")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> deleteFile(@PathVariable String fileName) {
        try {
            // URL解码文件名
            String decodedFileName = UriUtils.decode(fileName, StandardCharsets.UTF_8);
            logger.info("开始删除报告文件: {}", decodedFileName);
            
            boolean deleted = reportService.deleteFile(decodedFileName);
            Map<String, Object> response = new HashMap<>();
            
            if (deleted) {
                logger.info("文件删除成功: {}", decodedFileName);
                response.put("success", true);
                response.put("message", "文件删除成功");
                return ResponseEntity.ok(response);
            } else {
                logger.error("文件不存在: {}", decodedFileName);
                response.put("success", false);
                response.put("message", "文件不存在");
                return ResponseEntity.ok(response);
            }
        } catch (Exception e) {
            logger.error("删除文件时发生错误: {}", fileName, e);
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "删除文件时发生错误: " + e.getMessage());
            return ResponseEntity.ok(response);
        }
    }
} 