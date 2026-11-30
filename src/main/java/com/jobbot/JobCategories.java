package com.jobbot;

import java.util.List;

/** 슬래시 명령어의 직무 선택지. 수집기는 원본 직무를 이 분류로 변환해 저장한다. */
public final class JobCategories {

    public static final String ALL_CATEGORIES = "전체";

    public static final List<String> LIST = List.of(
            "개발", "데이터·AI", "IT 전산·인프라", "디자인", "기획·PM", "마케팅",
            "영업", "경영·사무", "생산·제조", "연구·R&D", "기타"
    );

    private JobCategories() {
    }
}
