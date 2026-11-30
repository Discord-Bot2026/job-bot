package com.jobbot;

import java.util.List;

/** /공고 명령어의 종류 선택지. 인턴은 /인턴이 따로 맡으므로 넣지 않는다. 공공 수집기가 붙이는 종류 이름과 같아야 한다. */
public final class JobTypes {

    public static final String ALL_TYPES = "전체";
    /** 공모전·대외활동 수집기가 붙이는 종류. /공모전이 따로 맡으므로 /공고 선택지에는 넣지 않는다. */
    public static final String CONTEST = "공모전";
    public static final String INTERN = "인턴";

    public static final List<String> LIST = List.of(
            "공개경쟁채용", "경력경쟁채용", "계약직", "행정지원인력", "공모직위"
    );

    private JobTypes() {
    }
}
