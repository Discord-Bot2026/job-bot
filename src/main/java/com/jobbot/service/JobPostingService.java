package com.jobbot.service;

import com.jobbot.ContestFields;
import com.jobbot.JobCategories;
import com.jobbot.JobTypes;
import com.jobbot.Regions;
import com.jobbot.domain.JobPosting;
import com.jobbot.domain.JobPostingRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class JobPostingService {

    private final JobPostingRepository repository;

    public JobPostingService(JobPostingRepository repository) {
        this.repository = repository;
    }

    /** 이 출처의 공고가 하나라도 저장되어 있는지 (첫 수집 판단용) */
    @Transactional(readOnly = true)
    public boolean hasAny(String source) {
        return repository.existsBySource(source);
    }

    /** 알림 대기 중인 공고 */
    @Transactional(readOnly = true)
    public List<JobPosting> findPending() {
        return repository.findByNotifiedFalseOrderByIdAsc();
    }

    /** 알림을 보낸 것으로 표시한다. */
    @Transactional
    public void markNotified(List<JobPosting> postings) {
        List<Long> ids = postings.stream().map(JobPosting::getId).toList();
        repository.findAllById(ids).forEach(JobPosting::markNotified);
    }

    /** 마감일이 정확히 이 날짜인 공고 (마감 임박 알림용) */
    @Transactional(readOnly = true)
    public List<JobPosting> findByDeadline(LocalDate deadline) {
        return repository.findByDeadlineOrderByIdDesc(deadline);
    }

    /** 아직 저장되지 않은 공고만 추린다. 같은 목록 안의 중복도 하나만 남긴다. */
    @Transactional(readOnly = true)
    public List<JobPosting> filterNew(List<JobPosting> fetched) {
        Set<String> seen = new HashSet<>();
        List<JobPosting> fresh = new ArrayList<>();
        for (JobPosting posting : fetched) {
            String key = posting.getSource() + "|" + posting.getExternalId();
            if (seen.add(key)
                    && !repository.existsBySourceAndExternalId(posting.getSource(), posting.getExternalId())) {
                fresh.add(posting);
            }
        }
        return fresh;
    }

    /** 이미 저장된 공고(source + externalId)는 건너뛰고, 새로 저장된 공고만 돌려준다. */
    @Transactional
    public List<JobPosting> saveNew(List<JobPosting> fetched) {
        List<JobPosting> added = new ArrayList<>();
        for (JobPosting posting : fetched) {
            if (!repository.existsBySourceAndExternalId(posting.getSource(), posting.getExternalId())) {
                added.add(repository.save(posting));
            }
        }
        return added;
    }

    /** 마감되지 않은 공모전을 최신순으로 한 페이지씩 돌려준다. 분야는 공모전이 가진 여러 분야 중 하나만 맞아도 된다. */
    @Transactional(readOnly = true)
    public Page<JobPosting> findRecentContests(String field, int pageIndex, int size) {
        LocalDate today = LocalDate.now();
        Specification<JobPosting> spec = (root, query, cb) -> cb.equal(root.get("jobType"), JobTypes.CONTEST);
        spec = spec.and((root, query, cb) -> cb.or(
                cb.isNull(root.get("deadline")),
                cb.greaterThanOrEqualTo(root.<LocalDate>get("deadline"), today)));
        if (!ContestFields.ALL_FIELDS.equals(field)) {
            spec = spec.and((root, query, cb) -> cb.like(root.<String>get("category"), "%" + field + "%"));
        }
        Pageable page = PageRequest.of(Math.max(0, pageIndex), size, Sort.by(Sort.Direction.DESC, "id"));
        return repository.findAll(spec, page);
    }

    /**
     * 마감되지 않은 공고를 최신순으로 한 페이지(size건)씩 돌려준다.
     * 지역·직무는 "전국"·"전체"이면 조건에서 제외하고, 지역은 여러 시·도가 쉼표로 저장된 경우와
     * 전국 공고도 함께 찾는다.
     */
    @Transactional(readOnly = true)
    public Page<JobPosting> findRecent(String jobType, String region, String category, int pageIndex, int size) {
        LocalDate today = LocalDate.now();
        Specification<JobPosting> spec = (root, query, cb) -> cb.conjunction();
        if (JobTypes.ALL_TYPES.equals(jobType)) {
            // 종류를 고르지 않으면 인턴과 공모전은 뺀다. 각각 /인턴, /공모전으로 본다.
            spec = spec.and((root, query, cb) -> cb.or(
                    cb.isNull(root.get("jobType")),
                    cb.not(root.get("jobType").in(JobTypes.INTERN, JobTypes.CONTEST))));
        } else {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("jobType"), jobType));
        }
        spec = spec.and((root, query, cb) -> cb.or(
                cb.isNull(root.get("deadline")),
                cb.greaterThanOrEqualTo(root.<LocalDate>get("deadline"), today)));
        if (!Regions.ALL_REGIONS.equals(region)) {
            spec = spec.and((root, query, cb) -> cb.or(
                    cb.like(root.<String>get("region"), "%" + region + "%"),
                    cb.like(root.<String>get("region"), "%" + Regions.ALL_REGIONS + "%")));
        }
        if (!JobCategories.ALL_CATEGORIES.equals(category)) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("category"), category));
        }
        Pageable page = PageRequest.of(Math.max(0, pageIndex), size, Sort.by(Sort.Direction.DESC, "id"));
        return repository.findAll(spec, page);
    }
}
