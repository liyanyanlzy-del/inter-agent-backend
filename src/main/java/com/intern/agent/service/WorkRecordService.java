package com.intern.agent.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.intern.agent.dto.ExtractedRecord;
import com.intern.agent.dto.ReportRequest;
import com.intern.agent.entity.WorkRecord;
import com.intern.agent.repository.WorkRecordRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class WorkRecordService {

    private final WorkRecordRepository repository;
    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Value("${ai.service.url:http://localhost:8000}")
    private String aiServiceUrl;

    public WorkRecord extractAndSave(String rawInput) {
        Map<String, String> request = new HashMap<>();
        request.put("raw_input", rawInput);

        ExtractedRecord extracted = restTemplate.postForObject(
            aiServiceUrl + "/extract",
            request,
            ExtractedRecord.class
        );

        WorkRecord record = new WorkRecord();
        record.setDate(LocalDate.parse(extracted.getDate()));
        record.setSummary(extracted.getSummary());
        record.setTasks(toJson(extracted.getTasks()));
        record.setProblems(toJson(extracted.getProblems()));
        record.setSolutions(toJson(extracted.getSolutions()));
        record.setKeywords(toJson(extracted.getKeywords()));
        record.setRawInput(rawInput);

        return repository.save(record);
    }

    public List<WorkRecord> getAllRecords() {
        return repository.findAllByOrderByDateDesc();
    }

    public List<WorkRecord> getRecordsByDateRange(LocalDate start, LocalDate end) {
        return repository.findByDateBetweenOrderByDateDesc(start, end);
    }

    public void deleteRecord(Long id) {
        repository.deleteById(id);
    }

    public String generateReport(ReportRequest reportRequest) {
        LocalDate start = LocalDate.parse(reportRequest.getStartDate());
        LocalDate end = LocalDate.parse(reportRequest.getEndDate());
        List<WorkRecord> records = repository.findByDateBetweenOrderByDateDesc(start, end);

        Map<String, Object> request = new HashMap<>();
        request.put("records", records);
        request.put("start_date", reportRequest.getStartDate());
        request.put("end_date", reportRequest.getEndDate());
        request.put("report_type", reportRequest.getReportType());

        Map response = restTemplate.postForObject(
            aiServiceUrl + "/generate-report",
            request,
            Map.class
        );

        return (String) response.get("report");
    }

    private String toJson(List<String> list) {
        try {
            return objectMapper.writeValueAsString(list != null ? list : List.of());
        } catch (Exception e) {
            return "[]";
        }
    }
}
