package com.jobbot.collector;

import com.jobbot.JobTypes;
import com.jobbot.Regions;
import com.jobbot.domain.JobPosting;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 위비티(wevity.com) 공모전 목록 수집기.
 * robots.txt와 이용약관에 자동 수집 금지가 없는 것을 확인했고, 예의를 지켜 가져온다:
 * 하루 몇 번만, 목록 몇 페이지만, 요청 사이에 간격을 두고, 제목·링크·마감일만 저장한다.
 */
@Component
public class ContestSource implements JobSource {

    private static final Logger log = LoggerFactory.getLogger(ContestSource.class);
    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final String BASE = "https://www.wevity.com/";
    private static final String LIST_URL = BASE + "?c=find&s=1&gub=1&gp=";
    private static final String USER_AGENT =
            "job-bot/0.1 (personal portfolio Discord bot; +https://github.com/Discord-Bot2026/job-bot)";
    private static final Pattern IX = Pattern.compile("[?&]ix=(\\d+)");
    private static final Pattern DDAY = Pattern.compile("D-(\\d+)");
    private static final int MAX_TITLE = 300;

    private final int pages;
    private final long requestDelayMs;
    private final Duration minInterval;
    private Instant lastFetch; // 서버 재시작 전까지만 기억한다

    public ContestSource(@Value("${contest.pages:2}") int pages,
                         @Value("${contest.request-delay-ms:1500}") long requestDelayMs,
                         @Value("${contest.min-interval-hours:12}") long minIntervalHours) {
        this.pages = Math.max(1, Math.min(pages, 5));
        this.requestDelayMs = Math.max(1000, requestDelayMs); // 1초 미만으로는 내리지 않는다
        this.minInterval = Duration.ofHours(Math.max(1, minIntervalHours));
    }

    @Override
    public String sourceName() {
        return "WEVITY";
    }

    @Override
    public synchronized List<JobPosting> fetch(String keyword, String region) {
        Instant now = Instant.now();
        if (lastFetch != null && Duration.between(lastFetch, now).compareTo(minInterval) < 0) {
            return List.of(); // 수집 주기는 매시간이지만 위비티에는 하루 1~2번만 접속한다
        }
        lastFetch = now;

        List<JobPosting> result = new ArrayList<>();
        for (int page = 1; page <= pages; page++) {
            if (page > 1) {
                sleep(requestDelayMs);
            }
            try {
                Document doc = Jsoup.connect(LIST_URL + page)
                        .userAgent(USER_AGENT)
                        .timeout(10_000)
                        .get();
                result.addAll(parse(doc));
            } catch (Exception e) {
                log.warn("위비티 목록 {}페이지를 가져오지 못했습니다: {}", page, e.toString());
                break; // 실패하면 더 두드리지 않는다
            }
        }
        return result;
    }

    /** 목록 페이지(HTML)에서 공모전을 뽑는다. 마감된 것과 알아볼 수 없는 항목은 건너뛴다. */
    List<JobPosting> parse(Document doc) {
        LocalDate today = LocalDate.now(SEOUL);
        List<JobPosting> postings = new ArrayList<>();
        for (Element li : doc.select("div.ms-list ul.list > li")) {
            if (li.hasClass("top")) {
                continue; // 표 머리글
            }
            Element link = li.selectFirst("div.tit > a");
            if (link == null) {
                continue;
            }
            Matcher ix = IX.matcher(link.attr("href"));
            if (!ix.find()) {
                continue;
            }
            String status = text(li.selectFirst("div.day span.dday"));
            if (status.contains("마감") && !status.contains("임박")) {
                continue; // 이미 마감
            }
            String title = link.ownText().trim(); // SPECIAL/IDEA 같은 뱃지는 제외
            if (title.isEmpty()) {
                continue;
            }
            if (title.length() > MAX_TITLE) {
                title = title.substring(0, MAX_TITLE);
            }

            // 접수 예정인 공모전의 D-숫자는 마감까지인지 시작까지인지 알 수 없어 마감일을 비워 둔다
            LocalDate deadline = null;
            if (!status.contains("예정")) {
                Matcher d = DDAY.matcher(text(li.selectFirst("div.day")));
                if (d.find()) {
                    deadline = today.plusDays(Long.parseLong(d.group(1)));
                }
            }

            postings.add(new JobPosting(
                    sourceName(), ix.group(1), title,
                    text(li.selectFirst("div.organ")),
                    JobTypes.CONTEST, fields(text(li.selectFirst("div.sub-tit"))),
                    Regions.ALL_REGIONS, deadline,
                    BASE + link.attr("href")));
        }
        return postings;
    }

    /** "분야 : 광고/마케팅, 논문/리포트" → "광고/마케팅, 논문/리포트" (분야 필터는 이 문자열에서 찾는다) */
    private static String fields(String subTitle) {
        String s = subTitle.replaceFirst("^분야\\s*:\\s*", "").trim();
        if (s.isEmpty()) {
            return "기타";
        }
        return s.length() > 250 ? s.substring(0, 250) : s;
    }

    private static String text(Element e) {
        return e == null ? "" : e.text().trim();
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
        }
    }
}
