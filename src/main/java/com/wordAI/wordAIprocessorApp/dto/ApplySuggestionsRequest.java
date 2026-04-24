package com.wordAI.wordAIprocessorApp.dto;

import java.util.List;
import java.util.Map;

public class ApplySuggestionsRequest {
    private String fileId;
    private List<Map<String, String>> selectedSuggestions;

    public String getFileId() {
        return fileId;
    }
    public void setFileId(String fileId) {
        this.fileId = fileId;
    }
    public List<Map<String, String>> getSelectedSuggestions() {
        return selectedSuggestions;
    }
    public void setSelectedSuggestions(List<Map<String, String>> selectedSuggestions) {
        this.selectedSuggestions = selectedSuggestions;
    }
} 