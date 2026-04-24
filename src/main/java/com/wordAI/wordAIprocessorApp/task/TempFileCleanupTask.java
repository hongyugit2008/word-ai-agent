package com.wordAI.wordAIprocessorApp.task;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.io.File;
import java.time.Instant;

@Component
public class TempFileCleanupTask {
    // 每天凌晨2点执行一次
    @Scheduled(cron = "0 0 2 * * ?")
    public void cleanTempFiles() {
        File tempDir = new File(System.getProperty("java.io.tmpdir"));
        long now = Instant.now().toEpochMilli();
        for (File file : tempDir.listFiles()) {
            // 只清理本系统生成的docx文件，且超过1天未修改
            if (file.getName().endsWith(".docx") && file.getName().startsWith("report_")) {
                if (now - file.lastModified() > 24 * 60 * 60 * 1000) {
                    file.delete();
                }
            }
        }
    }
} 