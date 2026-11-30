package com.jobbot.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** 모든 수집기가 공통으로 변환해 내보내는 공고. source + externalId가 중복 판단 기준이다. */
@Entity
@Table(name = "job_posting",
        uniqueConstraints = @UniqueConstraint(columnNames = {"source", "external_id"}))
public class JobPosting {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String source;       // 출처 (DUMMY, SARAMIN, PUBLIC_DATA ...)

    @Column(name = "external_id", nullable = false)
    private String externalId;   // 원본 공고 ID

    @Column(nullable = false, length = 300)
    private String title;

    private String company;
    private String jobType;      // 인턴 / 정규직 / 공모전 등
    private String category;     // 직무 분류 (개발, 디자인 ... JobCategories 기준)
    private String region;       // 시·도
    private LocalDate deadline;  // 상시 채용이면 null

    @Column(length = 1000)
    private String url;

    private LocalDateTime firstSeenAt;

    // 새 공고 알림을 보냈는지. false면 알림 대기 중. 이 컬럼이 생기기 전의 옛 공고는 null(대기 아님).
    private Boolean notified;

    protected JobPosting() {
    }

    public JobPosting(String source, String externalId, String title, String company,
                      String jobType, String category, String region, LocalDate deadline, String url) {
        this.source = source;
        this.externalId = externalId;
        this.title = title;
        this.company = company;
        this.jobType = jobType;
        this.category = category;
        this.region = region;
        this.deadline = deadline;
        this.url = url;
        this.firstSeenAt = LocalDateTime.now();
        this.notified = false;
    }

    public void markNotified() {
        this.notified = true;
    }

    /** 상세조회로 알아낸 원문 링크를 저장 전에 채울 때 쓴다. */
    public void updateUrl(String url) {
        this.url = url;
    }

    public Long getId() { return id; }
    public String getSource() { return source; }
    public String getExternalId() { return externalId; }
    public String getTitle() { return title; }
    public String getCompany() { return company; }
    public String getJobType() { return jobType; }
    public String getCategory() { return category; }
    public String getRegion() { return region; }
    public LocalDate getDeadline() { return deadline; }
    public String getUrl() { return url; }
    public LocalDateTime getFirstSeenAt() { return firstSeenAt; }
}
