package com.intern.agent.dto;

import lombok.Data;
import java.util.List;

// AI 服务返回的结构化记录
@Data
public class ExtractedRecord {
    private String date;
    private String summary;
    private List<String> tasks;
    private List<String> problems;
    private List<String> solutions;
    private List<String> keywords;
}
