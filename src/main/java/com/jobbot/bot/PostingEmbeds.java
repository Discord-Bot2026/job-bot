package com.jobbot.bot;

import com.jobbot.domain.JobPosting;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.entities.MessageEmbed;

/** 공고를 디스코드 임베드로 바꾸는 공용 변환기. 명령어 응답과 자동 알림이 함께 쓴다. */
public final class PostingEmbeds {

    private static final int MAX_TITLE = 250; // 임베드 제목 한도는 256자

    private PostingEmbeds() {
    }

    public static MessageEmbed toEmbed(JobPosting p) {
        String noDeadline = "공모전".equals(p.getJobType()) ? "원문 확인" : "상시";
        String deadline = p.getDeadline() == null ? noDeadline : p.getDeadline().toString();
        String category = p.getCategory() == null ? "기타" : p.getCategory();
        String region = p.getRegion() == null ? "지역 미상" : p.getRegion();
        String jobType = p.getJobType() == null ? "-" : p.getJobType();
        String company = p.getCompany() == null ? "기관 미상" : p.getCompany();
        String title = p.getTitle().length() > MAX_TITLE
                ? p.getTitle().substring(0, MAX_TITLE) + "…"
                : p.getTitle();
        return new EmbedBuilder()
                .setTitle(title, p.getUrl()) // 링크가 없으면 null이어도 된다
                .setDescription(company + " · " + region + " · " + category)
                .addField("종류", jobType, true)
                .addField("마감", deadline, true)
                .setFooter("출처: " + p.getSource())
                .build();
    }
}
