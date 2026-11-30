package com.jobbot.bot;

import com.jobbot.domain.JobPosting;
import net.dv8tion.jda.api.JDA;
import net.dv8tion.jda.api.entities.MessageEmbed;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/** 공고 알림을 채널에 게시한다. 새 공고는 인턴/채용 채널로 나누고, 마감 임박은 별도 채널로 보낸다. */
@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);
    private static final int EMBEDS_PER_MESSAGE = 10; // 디스코드 한도
    private static final int MAX_DEADLINE_ALERT = 30; // 마감 임박 알림 한 번에 보여 줄 최대 건수
    private static final String INTERN = "인턴";
    private static final String CONTEST = "공모전";

    private final JDA jda;
    private final String newInternChannelId;
    private final String newJobChannelId;
    private final String deadlineChannelId;
    private final String contestChannelId;

    public NotificationService(JDA jda,
                               @Value("${discord.channels.new-intern:}") String newInternChannelId,
                               @Value("${discord.channels.new-job:}") String newJobChannelId,
                               @Value("${discord.channels.deadline:}") String deadlineChannelId,
                               @Value("${discord.channels.contest:}") String contestChannelId) {
        this.jda = jda;
        this.newInternChannelId = newInternChannelId;
        this.newJobChannelId = newJobChannelId;
        this.deadlineChannelId = deadlineChannelId;
        this.contestChannelId = contestChannelId;
    }

    public void notifyNew(List<JobPosting> postings) {
        List<JobPosting> interns = postings.stream().filter(p -> INTERN.equals(p.getJobType())).toList();
        List<JobPosting> contests = postings.stream().filter(p -> CONTEST.equals(p.getJobType())).toList();
        List<JobPosting> others = postings.stream()
                .filter(p -> !INTERN.equals(p.getJobType()) && !CONTEST.equals(p.getJobType())).toList();
        send(newInternChannelId, "CHANNEL_NEW_INTERN", "새 인턴 공고 " + interns.size() + "건", interns);
        send(contestChannelId, "CHANNEL_CONTEST", "새 공모전 " + contests.size() + "건", contests);
        send(newJobChannelId, "CHANNEL_NEW_JOB", "새 채용 공고 " + others.size() + "건", others);
    }

    /** 마감까지 daysLeft일 남은 공고를 알린다. 너무 많으면 최신 일부만 보여 준다. */
    public void notifyDeadline(int daysLeft, List<JobPosting> postings) {
        if (postings.isEmpty()) {
            return;
        }
        String when = daysLeft == 1 ? "마감 하루 전(D-1)" : "마감 " + daysLeft + "일 전(D-" + daysLeft + ")";
        List<JobPosting> shown = postings.size() > MAX_DEADLINE_ALERT
                ? postings.subList(0, MAX_DEADLINE_ALERT)
                : postings;
        String header = when + " 공고 " + postings.size() + "건"
                + (shown.size() < postings.size() ? " (최신 " + shown.size() + "건만 표시)" : "");
        send(deadlineChannelId, "CHANNEL_DEADLINE", header, shown);
    }

    private void send(String channelId, String envName, String header, List<JobPosting> postings) {
        if (postings.isEmpty()) {
            return;
        }
        if (channelId.isBlank()) {
            log.warn("{}이(가) 비어 있어 알림을 보내지 않았습니다: {}", envName, header);
            return;
        }
        TextChannel channel = jda.getTextChannelById(channelId);
        if (channel == null) {
            log.warn("알림 채널을 찾을 수 없습니다. 채널 ID와 봇 권한을 확인하세요: {}", channelId);
            return;
        }

        List<MessageEmbed> embeds = postings.stream().map(PostingEmbeds::toEmbed).toList();
        for (int i = 0; i < embeds.size(); i += EMBEDS_PER_MESSAGE) {
            List<MessageEmbed> chunk = new ArrayList<>(
                    embeds.subList(i, Math.min(i + EMBEDS_PER_MESSAGE, embeds.size())));
            channel.sendMessage(i == 0 ? header : "(이어서)").addEmbeds(chunk).queue();
        }
    }
}
