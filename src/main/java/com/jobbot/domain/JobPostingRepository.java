package com.jobbot.domain;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.time.LocalDate;
import java.util.List;

public interface JobPostingRepository
        extends JpaRepository<JobPosting, Long>, JpaSpecificationExecutor<JobPosting> {

    boolean existsBySourceAndExternalId(String source, String externalId);

    boolean existsBySource(String source);

    List<JobPosting> findByDeadlineOrderByIdDesc(LocalDate deadline);

    /** 아직 알림을 보내지 않은(대기 중인) 공고. 오래된 것부터. */
    List<JobPosting> findByNotifiedFalseOrderByIdAsc();
}
