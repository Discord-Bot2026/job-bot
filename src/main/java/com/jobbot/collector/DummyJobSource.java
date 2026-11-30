package com.jobbot.collector;

import com.jobbot.Regions;
import com.jobbot.domain.JobPosting;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/** 사람인 승인 전 개발용 가짜 데이터. 실제 공고가 아니다. */
@Component
public class DummyJobSource implements JobSource {

    private final boolean emitNew;

    public DummyJobSource(@Value("${dummy.emit-new:false}") boolean emitNew) {
        this.emitNew = emitNew;
    }

    @Override
    public String sourceName() {
        return "DUMMY";
    }

    @Override
    public List<JobPosting> fetch(String keyword, String region) {
        LocalDate today = LocalDate.now();
        List<JobPosting> all = new ArrayList<>(List.of(
                sample("1", "백엔드 개발 인턴", "샘플기업 A", "개발", "서울", today.plusDays(3)),
                sample("2", "웹 개발 인턴 (Java/Spring)", "샘플기업 B", "개발", "경기", today.plusDays(7)),
                sample("3", "데이터 분석 인턴", "샘플기업 C", "데이터·AI", "충북", today.plusDays(10)),
                sample("4", "서버 개발 체험형 인턴", "샘플기업 D", "개발", "부산", today.plusDays(5)),
                sample("5", "IT 전산 인턴", "샘플기업 E", "IT 전산·인프라", "충북", today.plusDays(14)),
                sample("6", "프론트엔드 인턴", "샘플기업 F", "개발", "서울", today.plusDays(1)),
                sample("7", "UI 디자인 인턴", "샘플기업 G", "디자인", "서울", today.plusDays(6)),
                sample("8", "콘텐츠 마케팅 인턴", "샘플기업 H", "마케팅", "부산", today.plusDays(9))
        ));
        if (emitNew) {
            // 알림 테스트용: 수집할 때마다 ID가 다른 공고가 하나씩 새로 생긴다
            LocalDateTime now = LocalDateTime.now();
            String id = "live-" + now.format(DateTimeFormatter.ofPattern("yyyyMMddHHmm"));
            all.add(sample(id, "[테스트] 신규 인턴 공고 " + now.format(DateTimeFormatter.ofPattern("HH:mm")),
                    "샘플기업 T", "개발", "서울", today.plusDays(2)));
        }
        if (Regions.ALL_REGIONS.equals(region)) {
            return all;
        }
        return all.stream().filter(p -> p.getRegion().equals(region)).toList();
    }

    private JobPosting sample(String id, String title, String company, String category,
                              String region, LocalDate deadline) {
        return new JobPosting("DUMMY", id, title, company, "인턴", category, region, deadline,
                "https://example.com/jobs/" + id);
    }
}
