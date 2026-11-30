package com.jobbot.service;

import com.jobbot.Regions;
import com.jobbot.bot.NotificationService;
import com.jobbot.collector.JobSource;
import com.jobbot.domain.JobPosting;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;

@Service
public class JobCollectService {

    private static final Logger log = LoggerFactory.getLogger(JobCollectService.class);
    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    private final List<JobSource> sources;
    private final JobPostingService jobPostingService;
    private final NotificationService notificationService;
    private final int quietStartHour;
    private final int quietEndHour;

    public JobCollectService(List<JobSource> sources,
                             JobPostingService jobPostingService,
                             NotificationService notificationService,
                             @Value("${alert.quiet-start-hour:23}") int quietStartHour,
                             @Value("${alert.quiet-end-hour:8}") int quietEndHour) {
        this.sources = sources;
        this.jobPostingService = jobPostingService;
        this.notificationService = notificationService;
        this.quietStartHour = quietStartHour;
        this.quietEndHour = quietEndHour;
    }

    /** 모든 소스에서 공고를 수집·저장하고, 조용한 시간이 아니면 대기 중인 새 공고를 알린다. */
    @Scheduled(fixedDelayString = "${collect.interval-ms:3600000}", initialDelay = 10000)
    public void collect() {
        for (JobSource source : sources) {
            try {
                collectFrom(source);
            } catch (Exception e) {
                // 한 소스가 실패해도 다른 소스와 다음 주기는 계속한다
                log.error("공고 수집 중 오류 (출처 {})", source.sourceName(), e);
            }
        }
        flushPending();
    }

    /** 조용한 시간이 끝나는 시각에 모아 둔 새 공고를 한꺼번에 보낸다. */
    @Scheduled(cron = "0 0 ${alert.quiet-end-hour:8} * * *", zone = "Asia/Seoul")
    public void releaseQuietHours() {
        flushPending();
    }

    private void collectFrom(JobSource source) {
        // 이 출처의 첫 수집은 기존 공고가 한꺼번에 쏟아지므로 저장만 하고 알리지 않는다
        boolean firstRun = !jobPostingService.hasAny(source.sourceName());

        List<JobPosting> fetched = source.fetch("", Regions.ALL_REGIONS);
        List<JobPosting> fresh = jobPostingService.filterNew(fetched);
        source.fillDetails(fresh); // 새 공고만 링크 등을 채운다
        List<JobPosting> added = jobPostingService.saveNew(fresh);
        log.info("공고 수집 [{}]: 가져온 {}건, 신규 {}건", source.sourceName(), fetched.size(), added.size());

        if (firstRun) {
            log.info("[{}] 첫 수집이라 알림은 보내지 않았습니다.", source.sourceName());
            jobPostingService.markNotified(added); // 알림 대기열에 들어가지 않게 한다
        }
    }

    /** 알림 대기 중인 공고를 보낸다. 조용한 시간이면 다음 기회로 미룬다. */
    private void flushPending() {
        try {
            if (isQuietHours(LocalTime.now(SEOUL))) {
                log.info("조용한 시간이라 새 공고 알림을 미룹니다.");
                return;
            }
            List<JobPosting> pending = jobPostingService.findPending();
            if (pending.isEmpty()) {
                return;
            }
            log.info("새 공고 {}건 알림", pending.size());
            notificationService.notifyNew(pending);
            jobPostingService.markNotified(pending);
        } catch (Exception e) {
            log.error("새 공고 알림 중 오류", e);
        }
    }

    /** 시작·종료 시각이 같으면 조용한 시간을 쓰지 않는다. 23~8처럼 자정을 넘기는 구간도 처리한다. */
    boolean isQuietHours(LocalTime now) {
        if (quietStartHour == quietEndHour) {
            return false;
        }
        int hour = now.getHour();
        if (quietStartHour < quietEndHour) {
            return hour >= quietStartHour && hour < quietEndHour;
        }
        return hour >= quietStartHour || hour < quietEndHour;
    }
}
