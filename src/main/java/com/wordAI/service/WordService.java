package com.wordai.service;

import org.apache.poi.xwpf.usermodel.*;
import org.springframework.stereotype.Service;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.*;
import java.util.List;

@Service
public class WordService {
    private static final Logger logger = LoggerFactory.getLogger(WordService.class);

    public String extractContent(InputStream inputStream) throws IOException {
        try (XWPFDocument document = new XWPFDocument(inputStream)) {
            StringBuilder content = new StringBuilder();
            for (XWPFParagraph paragraph : document.getParagraphs()) {
                content.append(paragraph.getText()).append("\n\n");
            }
            return content.toString();
        }
    }

    public byte[] updateDocument(InputStream inputStream, String newContent) throws IOException {
        try (XWPFDocument document = new XWPFDocument(inputStream)) {
            // 清空现有内容
            for (XWPFParagraph paragraph : document.getParagraphs()) {
                List<XWPFRun> runs = paragraph.getRuns();
                for (XWPFRun run : runs) {
                    run.setText("", 0);
                }
            }

            // 添加新内容
            String[] paragraphs = newContent.split("\n\n");
            for (String paragraphText : paragraphs) {
                if (!paragraphText.trim().isEmpty()) {
                    XWPFParagraph paragraph = document.createParagraph();
                    XWPFRun run = paragraph.createRun();
                    run.setText(paragraphText);
                }
            }

            // 将文档转换为字节数组
            ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
            document.write(outputStream);
            return outputStream.toByteArray();
        }
    }
}    