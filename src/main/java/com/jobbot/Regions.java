package com.jobbot;

import java.util.List;

/** 슬래시 명령어의 지역 선택지 (시·도 17개). Discord 선택지 한도는 25개. */
public final class Regions {

    public static final String ALL_REGIONS = "전국";

    public static final List<String> LIST = List.of(
            "서울", "경기", "인천", "부산", "대구", "광주", "대전", "울산", "세종",
            "강원", "충북", "충남", "전북", "전남", "경북", "경남", "제주"
    );

    private Regions() {
    }
}
