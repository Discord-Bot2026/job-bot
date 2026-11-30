package com.jobbot.bot;

import com.jobbot.JobCategories;
import com.jobbot.JobTypes;
import com.jobbot.Regions;
import com.jobbot.domain.JobPosting;
import com.jobbot.service.JobPostingService;
import net.dv8tion.jda.api.entities.MessageEmbed;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.events.session.ReadyEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.interactions.commands.OptionMapping;
import net.dv8tion.jda.api.interactions.commands.OptionType;
import net.dv8tion.jda.api.interactions.commands.build.Commands;
import net.dv8tion.jda.api.interactions.commands.build.OptionData;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class SlashCommandListener extends ListenerAdapter {

    private static final String CMD_INTERN = "인턴";
    private static final String CMD_JOB = "공고";
    private static final String OPTION_TYPE = "종류";
    private static final String OPTION_REGION = "지역";
    private static final String OPTION_CATEGORY = "직무";
    private static final int MAX_RESULTS = 5;

    private final JobPostingService jobPostingService;
    private final String testGuildId;

    public SlashCommandListener(JobPostingService jobPostingService,
                                @Value("${discord.test-guild-id:}") String testGuildId) {
        this.jobPostingService = jobPostingService;
        this.testGuildId = testGuildId;
    }

    /** 종류 선택 옵션 (선택 사항, 생략하면 전체) */
    private static OptionData typeOption() {
        OptionData option = new OptionData(OptionType.STRING, OPTION_TYPE, "공고 종류를 선택하세요 (생략하면 전체)", false);
        for (String type : JobTypes.LIST) {
            option.addChoice(type, type);
        }
        return option;
    }

    /** 지역 선택 옵션 (선택 사항, 생략하면 전국) */
    private static OptionData regionOption() {
        OptionData option = new OptionData(OptionType.STRING, OPTION_REGION, "지역을 선택하세요 (생략하면 전국)", false);
        for (String region : Regions.LIST) {
            option.addChoice(region, region);
        }
        return option;
    }

    /** 직무 선택 옵션 (선택 사항, 생략하면 전체) */
    private static OptionData categoryOption() {
        OptionData option = new OptionData(OptionType.STRING, OPTION_CATEGORY, "직무를 선택하세요 (생략하면 전체)", false);
        for (String category : JobCategories.LIST) {
            option.addChoice(category, category);
        }
        return option;
    }

    @Override
    public void onReady(ReadyEvent event) {
        if (testGuildId.isBlank()) {
            System.out.println("TEST_GUILD_ID가 없어 명령어를 등록하지 않았습니다.");
            return;
        }
        var guild = event.getJDA().getGuildById(testGuildId);
        if (guild == null) {
            System.out.println("테스트 서버를 찾을 수 없습니다. ID와 봇 초대 상태를 확인하세요.");
            return;
        }
        guild.updateCommands()
                .addCommands(
                        Commands.slash(CMD_INTERN, "최신 인턴 공고 보기")
                                .addOptions(regionOption(), categoryOption()),
                        Commands.slash(CMD_JOB, "최신 채용 공고 보기 (인턴은 /인턴)")
                                .addOptions(typeOption(), regionOption(), categoryOption())
                )
                .queue();
    }

    @Override
    public void onSlashCommandInteraction(SlashCommandInteractionEvent event) {
        switch (event.getName()) {
            case CMD_INTERN -> handle(event, "인턴", false);
            case CMD_JOB -> handle(event,
                    event.getOption(OPTION_TYPE, JobTypes.ALL_TYPES, OptionMapping::getAsString), true);
            default -> {
            }
        }
    }

    private void handle(SlashCommandInteractionEvent event, String jobType, boolean showType) {
        String region = event.getOption(OPTION_REGION, Regions.ALL_REGIONS, OptionMapping::getAsString);
        String category = event.getOption(OPTION_CATEGORY, JobCategories.ALL_CATEGORIES, OptionMapping::getAsString);

        String condition = "[" + (showType ? jobType + " · " : "") + region + " · " + category + "]";
        String noun = JobTypes.ALL_TYPES.equals(jobType) ? "채용 공고" : jobType + " 공고";

        List<JobPosting> postings = jobPostingService.findRecent(jobType, region, category, MAX_RESULTS);
        if (postings.isEmpty()) {
            event.reply(condition + " 조건에 맞는 " + noun + "가 없습니다.").queue();
            return;
        }
        List<MessageEmbed> embeds = postings.stream().map(PostingEmbeds::toEmbed).toList();
        event.reply(condition + " " + noun + " " + embeds.size() + "건")
                .addEmbeds(embeds)
                .queue();
    }
}
