package com.jobbot.collector;

import java.util.LinkedHashMap;
import java.util.Map;

/** 공고 제목의 단어로 직무 분류를 추정한다. 정확하지 않은 추정이며, 앞에 있는 규칙이 우선한다. */
final class CategoryClassifier {

    private static final Map<String, String[]> RULES = new LinkedHashMap<>();

    static {
        RULES.put("IT 전산·인프라", new String[]{"전산", "정보화", "정보시스템", "정보보호", "정보통신", "네트워크", "방송통신"});
        RULES.put("개발", new String[]{"개발자", "소프트웨어", "프로그래", "웹 개발", "앱 개발", "서버 개발"});
        RULES.put("데이터·AI", new String[]{"데이터", "통계", "인공지능", "빅데이터"});
        RULES.put("디자인", new String[]{"디자인"});
        RULES.put("마케팅", new String[]{"홍보", "마케팅", "광고"});
        RULES.put("연구·R&D", new String[]{"연구"});
        RULES.put("기획·PM", new String[]{"기획"});
        RULES.put("경영·사무", new String[]{"행정", "사무", "회계", "재무", "총무", "경영"});
    }

    private CategoryClassifier() {
    }

    static String classify(String title) {
        if (title == null) {
            return "기타";
        }
        for (Map.Entry<String, String[]> rule : RULES.entrySet()) {
            for (String word : rule.getValue()) {
                if (title.contains(word)) {
                    return rule.getKey();
                }
            }
        }
        return "기타";
    }
}
