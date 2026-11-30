package com.jobbot.service;

import com.jobbot.bot.NotificationService;
import com.jobbot.domain.JobPosting;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

/** 매일 정해진 시각에 마감이 3일, 1일 남은 공고를 알린다. */
@Service
public class DeadlineAlertService {

    private static final Logger log = LoggerFactory.getLogger(DeadlineAlertService.class);
    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final int[] DAYS_BEFORE = {3, 1};

    private final JobPostingService jobPostingService;
    private final NotificationService notificationService;

    public DeadlineAlertService(JobPostingService jobPostingService, NotificationService notificationService) {
        this.jobPostingService = jobPostingService;
        this.notificationService = notificationService;
    }

    @Scheduled(cron = "${alert.deadline-cron:0 0 9 * * *}", zone = "Asia/Seoul")
    public void alertDeadlines() {
        try {
            LocalDate today = LocalDate.now(SEOUL);
            for (int days : DAYS_BEFORE) {
                List<JobPosting> postings = jobPostingService.findByDeadline(today.plusDays(days));
                log.info("마감 D-{} 공고 {}건", days, postings.size());
                notificationService.notifyDeadline(days, postings);
            }
        } catch (Exception e) {
            // 실패해도 다음 날 다시 시도한다
            log.error("마감 임박 알림 중 오류", e);
        }
    }
}
