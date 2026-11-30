package com.jobbot;

import java.util.List;

/** /공모전 명령어의 분야 선택지. 위비티의 분야 이름과 같아야 한다. */
public final class ContestFields {

    public static final String ALL_FIELDS = "전체";

    public static final List<String> LIST = List.of(
            "기획/아이디어", "광고/마케팅", "논문/리포트", "영상/UCC/사진", "디자인/캐릭터/웹툰",
            "웹/모바일/IT", "게임/소프트웨어", "과학/공학", "문학/글/시나리오", "건축/건설/인테리어",
            "네이밍/슬로건", "예체능/미술/음악", "대외활동/서포터즈", "봉사활동", "취업/창업", "해외", "기타"
    );

    private ContestFields() {
    }
}
