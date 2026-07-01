package com.intern.agent.dto;

import lombok.Data;

// 生成报告的请求参数
@Data
public class ReportRequest {
    private String startDate;
    private String endDate;
    private String reportType; // "daily" or "weekly"
}
