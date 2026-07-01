package com.intern.agent.entity;

import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDate;

@Data
@Entity
@Table(name = "work_records")
public class WorkRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private LocalDate date;

    private String summary;

    @Column(columnDefinition = "TEXT")
    private String tasks;       // JSON 数组字符串，如 ["任务1","任务2"]

    @Column(columnDefinition = "TEXT")
    private String problems;

    @Column(columnDefinition = "TEXT")
    private String solutions;

    @Column(columnDefinition = "TEXT")
    private String keywords;

    @Column(name = "raw_input", columnDefinition = "TEXT")
    private String rawInput;
}
