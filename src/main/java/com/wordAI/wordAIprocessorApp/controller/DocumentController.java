package com.wordAI.wordAIprocessorApp.controller;

import com.wordAI.wordAIprocessorApp.service.DocumentProcessingService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.ui.Model;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import com.wordAI.wordAIprocessorApp.dto.ApplySuggestionsRequest;
import org.springframework.core.io.Resource;

@Controller
@RequestMapping("/document")
public class DocumentController {

    private static final Logger logger = LoggerFactory.getLogger(DocumentController.class);

    @Autowired
    private DocumentProcessingService documentProcessingService;
    
    @Autowired
    private com.wordAI.wordAIprocessorApp.service.ReportService reportService;

    @GetMapping("/upload")
    public String showUploadForm() {
        return "document/upload";
    }

    @PostMapping("/process")
    @ResponseBody
    public Map<String, Object> processDocument(@RequestParam("file") MultipartFile file) {
        Map<String, Object> result = new HashMap<>();
        java.time.LocalDateTime detectStartTime = java.time.LocalDateTime.now();
        try {
            // 1. 保存原始文档到临时目录，生成fileId
            String fileId = UUID.randomUUID().toString();
            Path tempFile = Files.createTempFile(fileId, ".docx");
            file.transferTo(tempFile);

            // 2. 分析文档，获取建议列表并生成报告
            Map<String, Object> aiResult = documentProcessingService.analyzeDocument(file);
            List<Map<String, String>> suggestions = (List<Map<String, String>>) aiResult.getOrDefault("suggestions", new ArrayList<>());
            
            // 3. 过滤掉"无错误"的建议
            List<Map<String, String>> filteredSuggestions = suggestions.stream()
                .filter(s -> !"无错误".equals(s.get("comment")))
                .collect(Collectors.toList());
            
            // 4. 生成报告（只包含有问题的建议）
            String reportFileName = null;
            String reportDocxFileName = null;
            java.time.LocalDateTime detectEndTime = java.time.LocalDateTime.now();
            if (!filteredSuggestions.isEmpty()) {
                reportFileName = reportService.generateReport(file.getOriginalFilename(), filteredSuggestions);
                // 生成 docx 格式报告
                if (reportService instanceof com.wordAI.wordAIprocessorApp.service.impl.ReportServiceImpl) {
                    reportDocxFileName = ((com.wordAI.wordAIprocessorApp.service.impl.ReportServiceImpl)reportService)
                        .generateDocxReport(file.getOriginalFilename(), filteredSuggestions, detectStartTime, detectEndTime);
                }
            }
            
            // 5. 为每条建议分配唯一ID
            for (int i = 0; i < suggestions.size(); i++) {
                suggestions.get(i).put("id", String.valueOf(i + 1));
            }
            // 6. 建议列表和fileId返回前端
            result.put("success", true);
            result.put("fileId", fileId);
            result.put("suggestions", suggestions);
            result.put("reportFileName", reportFileName);
            result.put("reportDocxFileName", reportDocxFileName);
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", "文档分析失败: " + e.getMessage());
        }
        return result;
    }

    @PostMapping("/apply-suggestions")
    @ResponseBody
    public Map<String, Object> applySuggestions(@RequestBody ApplySuggestionsRequest request) {
        Map<String, Object> result = new HashMap<>();
        try {
            // 1. 读取原始文档
            Path tempFile = Files.list(Paths.get(System.getProperty("java.io.tmpdir")))
                .filter(p -> p.getFileName().toString().startsWith(request.getFileId()) && p.getFileName().toString().endsWith(".docx"))
                .findFirst().orElseThrow(() -> new RuntimeException("未找到原始文档"));
            XWPFDocument document = new XWPFDocument(Files.newInputStream(tempFile));

            // 2. 应用用户选择的建议
            documentProcessingService.applySelectedSuggestions(document, request.getSelectedSuggestions());

            // 3. 生成新文档，返回下载链接
            String newFileName = "report_" + request.getFileId() + ".docx";
            Path newFile = Paths.get(System.getProperty("java.io.tmpdir"), newFileName);
            try (java.io.OutputStream os = Files.newOutputStream(newFile)) {
                document.write(os);
            }
            result.put("success", true);
            result.put("downloadUrl", "/document/download?fileName=" + newFileName);
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", "应用建议失败: " + e.getMessage());
        }
        return result;
    }

    @PostMapping("/import-error-examples")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> importErrorExamples(@RequestParam("file") MultipartFile file) {
        try {
            logger.info("收到错误示例导入请求: {}", file.getOriginalFilename());
            Map<String, Object> result = documentProcessingService.importErrorExamples(file);
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            logger.error("导入错误示例时发生错误", e);
            Map<String, Object> errorResponse = new HashMap<>();
            errorResponse.put("success", false);
            errorResponse.put("message", "导入错误示例失败: " + e.getMessage());
            return ResponseEntity.internalServerError().body(errorResponse);
        }
    }

    @PostMapping("/download")
    @PreAuthorize("hasAnyRole('USER', 'ADMIN')")
    public ResponseEntity<byte[]> downloadProcessedDocument(@RequestParam("fileName") String fileName,
                                                          @RequestParam("processedDocument") String processedDocument) {
        try {
            // 将Base64编码的文档数据解码为字节数组
            byte[] documentBytes = java.util.Base64.getDecoder().decode(processedDocument);
            
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.wordprocessingml.document"));
            headers.setContentDispositionFormData("attachment", fileName);
            headers.setContentLength(documentBytes.length);
            
            return new ResponseEntity<>(documentBytes, headers, HttpStatus.OK);
        } catch (IllegalArgumentException e) {
            logger.error("Invalid Base64 encoding: {}", e.getMessage());
            return new ResponseEntity<>(HttpStatus.BAD_REQUEST);
        } catch (Exception e) {
            logger.error("Error during document download: {}", e.getMessage());
            return new ResponseEntity<>(HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @GetMapping("/download")
    @PreAuthorize("hasAnyRole('USER', 'ADMIN')")
    public ResponseEntity<Resource> downloadReportDocx(@RequestParam("fileName") String fileName) {
        try {
            Resource resource = reportService.loadFileAsResource(fileName);
            if (resource == null) {
                return new ResponseEntity<>(HttpStatus.NOT_FOUND);
            }
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.wordprocessingml.document"));
            headers.setContentDispositionFormData("attachment", fileName);
            headers.setContentLength(resource.contentLength());
            return new ResponseEntity<>(resource, headers, HttpStatus.OK);
        } catch (Exception e) {
            logger.error("下载DOCX报告时发生错误: {}", e.getMessage());
            return new ResponseEntity<>(HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @GetMapping("/download-pdf")
    @PreAuthorize("hasAnyRole('USER', 'ADMIN')")
    public ResponseEntity<Resource> downloadPdfReport(@RequestParam("fileName") String fileName) {
        try {
            Resource resource = reportService.loadFileAsResource(fileName);
            if (resource == null) {
                return new ResponseEntity<>(HttpStatus.NOT_FOUND);
            }
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_PDF);
            headers.setContentDispositionFormData("attachment", fileName);
            headers.setContentLength(resource.contentLength());
            return new ResponseEntity<>(resource, headers, HttpStatus.OK);
        } catch (Exception e) {
            logger.error("下载PDF报告时发生错误: {}", e.getMessage());
            return new ResponseEntity<>(HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @GetMapping("/import-examples")
    @PreAuthorize("hasRole('ADMIN')")
    public String showImportExamplesForm(Model model) {
        return "document/import-examples";
    }

    @PostMapping("/import-examples")
    @PreAuthorize("hasRole('ADMIN')")
    public String importErrorExamples(@RequestParam("file") MultipartFile file, Model model) {
        try {
            if (file.isEmpty()) {
                model.addAttribute("error", "请选择一个文件");
                return "document/import-examples";
            }

            Map<String, Object> result = documentProcessingService.importErrorExamples(file);
            model.addAttribute("result", result);
            return "document/import-result";
        } catch (Exception e) {
            model.addAttribute("error", "发生错误: " + e.getMessage());
            return "document/import-examples";
        }
    }
}