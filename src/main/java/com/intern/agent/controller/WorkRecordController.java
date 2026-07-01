package com.intern.agent.controller;

import com.intern.agent.dto.RawInputRequest;
import com.intern.agent.dto.ReportRequest;
import com.intern.agent.entity.WorkRecord;
import com.intern.agent.service.WorkRecordService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
@CrossOrigin(origins = "*")
@RequiredArgsConstructor
public class WorkRecordController {

    private final WorkRecordService service;

    // 提取并保存工作记录
    @PostMapping("/records/extract")
    public WorkRecord extractAndSave(@RequestBody RawInputRequest request) {
        return service.extractAndSave(request.getRawInput());
    }

    // 查询所有记录
    @GetMapping("/records")
    public List<WorkRecord> getAllRecords() {
        return service.getAllRecords();
    }

    // 按日期范围查询
    @GetMapping("/records/range")
    public List<WorkRecord> getRecordsByRange(
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate start,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate end
    ) {
        return service.getRecordsByDateRange(start, end);
    }

    // 删除记录
    @DeleteMapping("/records/{id}")
    public void deleteRecord(@PathVariable Long id) {
        service.deleteRecord(id);
    }

    // 生成报告
    @PostMapping("/reports/generate")
    public Map<String, String> generateReport(@RequestBody ReportRequest request) {
        String report = service.generateReport(request);
        return Map.of("report", report);
    }
}
