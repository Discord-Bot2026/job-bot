package com.jobbot.collector;

import com.jobbot.domain.JobPosting;

import java.util.List;

/** 공고를 가져오는 소스의 공통 인터페이스. 사람인, 공공데이터 등이 이를 구현한다. */
public interface JobSource {

    /** 저장소에서 출처를 구분하는 이름 (예: DUMMY, PUBLIC_JOB, SARAMIN) */
    String sourceName();

    /**
     * @param keyword 검색 키워드. 비어 있으면 키워드 조건 없이 가져온다.
     * @param region  시·도 이름, 전국이면 "전국"
     */
    List<JobPosting> fetch(String keyword, String region);

    /** 새로 저장될 공고의 부족한 정보(예: 원문 링크)를 채운다. 필요 없는 소스는 그대로 둔다. */
    default void fillDetails(List<JobPosting> postings) {
    }
}
