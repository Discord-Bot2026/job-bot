package com.jobbot.collector;

import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/** 공공데이터 areacode(법정동코드, 쉼표로 여러 개 가능)를 시·도 이름으로 바꾼다. */
final class AreaCodes {

    private static final String NATIONWIDE_CODE = "00000";

    // 법정동코드 앞 두 자리. 강원(42→51), 전북(45→52)은 옛 코드와 새 코드를 모두 처리한다.
    private static final Map<String, String> PREFIX = Map.ofEntries(
            Map.entry("11", "서울"), Map.entry("26", "부산"), Map.entry("27", "대구"),
            Map.entry("28", "인천"), Map.entry("29", "광주"), Map.entry("30", "대전"),
            Map.entry("31", "울산"), Map.entry("36", "세종"), Map.entry("41", "경기"),
            Map.entry("42", "강원"), Map.entry("51", "강원"), Map.entry("43", "충북"),
            Map.entry("44", "충남"), Map.entry("45", "전북"), Map.entry("52", "전북"),
            Map.entry("46", "전남"), Map.entry("47", "경북"), Map.entry("48", "경남"),
            Map.entry("50", "제주")
    );

    private AreaCodes() {
    }

    /** 알 수 없는 코드는 건너뛴다. 변환 결과가 하나도 없으면 null. 예: "52190,11000" → "전북,서울" */
    static String toRegions(String areaCode) {
        if (areaCode == null || areaCode.isBlank()) {
            return null;
        }
        Set<String> regions = new LinkedHashSet<>();
        for (String code : areaCode.split(",")) {
            String trimmed = code.trim();
            if (NATIONWIDE_CODE.equals(trimmed)) {
                regions.add("전국");
            } else if (trimmed.length() >= 2 && PREFIX.containsKey(trimmed.substring(0, 2))) {
                regions.add(PREFIX.get(trimmed.substring(0, 2)));
            }
        }
        return regions.isEmpty() ? null : String.join(",", regions);
    }
}
