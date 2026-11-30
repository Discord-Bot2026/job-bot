package com.jobbot.bot;

import com.jobbot.ContestFields;
import com.jobbot.JobCategories;
import com.jobbot.JobTypes;
import com.jobbot.Regions;
import com.jobbot.domain.JobPosting;
import com.jobbot.service.JobPostingService;
import net.dv8tion.jda.api.entities.MessageEmbed;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import net.dv8tion.jda.api.events.session.ReadyEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.interactions.commands.OptionMapping;
import net.dv8tion.jda.api.interactions.commands.OptionType;
import net.dv8tion.jda.api.interactions.commands.build.Commands;
import net.dv8tion.jda.api.interactions.commands.build.OptionData;
import net.dv8tion.jda.api.interactions.components.ActionRow;
import net.dv8tion.jda.api.interactions.components.buttons.Button;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class SlashCommandListener extends ListenerAdapter {

    private static final String CMD_INTERN = "인턴";
    private static final String CMD_JOB = "공고";
    private static final String CMD_CONTEST = "공모전";
    private static final String OPTION_TYPE = "종류";
    private static final String OPTION_REGION = "지역";
    private static final String OPTION_CATEGORY = "직무";
    private static final String OPTION_FIELD = "분야";
    private static final int PAGE_SIZE = 5; // 한 페이지에 보여 줄 건수
    private static final String BTN_PREFIX = "pg";
    private static final String KIND_INTERN = "intern";
    private static final String KIND_JOB = "job";
    private static final String KIND_CONTEST = "contest";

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

    /** 공모전 분야 선택 옵션 (선택 사항, 생략하면 전체) */
    private static OptionData fieldOption() {
        OptionData option = new OptionData(OptionType.STRING, OPTION_FIELD, "분야를 선택하세요 (생략하면 전체)", false);
        for (String field : ContestFields.LIST) {
            option.addChoice(field, field);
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
                                .addOptions(typeOption(), regionOption(), categoryOption()),
                        Commands.slash(CMD_CONTEST, "최신 공모전·대외활동 보기")
                                .addOptions(fieldOption())
                )
                .queue();
    }

    @Override
    public void onSlashCommandInteraction(SlashCommandInteractionEvent event) {
        switch (event.getName()) {
            case CMD_INTERN -> reply(event, KIND_INTERN, new String[]{
                    region(event), category(event)});
            case CMD_JOB -> reply(event, KIND_JOB, new String[]{
                    event.getOption(OPTION_TYPE, JobTypes.ALL_TYPES, OptionMapping::getAsString),
                    region(event), category(event)});
            case CMD_CONTEST -> reply(event, KIND_CONTEST, new String[]{
                    event.getOption(OPTION_FIELD, ContestFields.ALL_FIELDS, OptionMapping::getAsString)});
            default -> {
            }
        }
    }

    private static String region(SlashCommandInteractionEvent event) {
        return event.getOption(OPTION_REGION, Regions.ALL_REGIONS, OptionMapping::getAsString);
    }

    private static String category(SlashCommandInteractionEvent event) {
        return event.getOption(OPTION_CATEGORY, JobCategories.ALL_CATEGORIES, OptionMapping::getAsString);
    }

    /** 명령어에 대한 첫 페이지 응답 */
    private void reply(SlashCommandInteractionEvent event, String kind, String[] args) {
        Result r = build(kind, args, 0);
        if (r.empty) {
            event.reply(r.content).queue();
            return;
        }
        var action = event.reply(r.content).addEmbeds(r.embeds);
        if (!r.buttons.isEmpty()) {
            action = action.setComponents(ActionRow.of(r.buttons));
        }
        action.queue();
    }

    /** 이전/다음 버튼을 누르면 같은 메시지를 해당 페이지로 바꾼다. */
    @Override
    public void onButtonInteraction(ButtonInteractionEvent event) {
        String[] parts = event.getComponentId().split("\\|", -1);
        if (parts.length < 4 || !BTN_PREFIX.equals(parts[0])) {
            return;
        }
        int pageIndex;
        try {
            pageIndex = Integer.parseInt(parts[2]);
        } catch (NumberFormatException e) {
            return;
        }
        String[] args = java.util.Arrays.copyOfRange(parts, 3, parts.length);
        Result r = build(parts[1], args, pageIndex);
        if (r.empty) {
            event.editMessage(r.content).setEmbeds(List.of()).setComponents(List.of()).queue();
            return;
        }
        event.editMessage(r.content)
                .setEmbeds(r.embeds)
                .setComponents(r.buttons.isEmpty() ? List.of() : List.of(ActionRow.of(r.buttons)))
                .queue();
    }

    private record Result(boolean empty, String content, List<MessageEmbed> embeds, List<Button> buttons) {
    }

    private Result build(String kind, String[] args, int pageIndex) {
        String condition;
        String noun;
        switch (kind) {
            case KIND_INTERN -> {
                condition = "[" + args[0] + " · " + args[1] + "]";
                noun = "인턴 공고";
            }
            case KIND_CONTEST -> {
                condition = "[" + args[0] + "]";
                noun = "공모전";
            }
            default -> {
                condition = "[" + args[0] + " · " + args[1] + " · " + args[2] + "]";
                noun = JobTypes.ALL_TYPES.equals(args[0]) ? "채용 공고" : args[0] + " 공고";
            }
        }

        Page<JobPosting> page = load(kind, args, pageIndex);
        if (page.getTotalPages() > 0 && pageIndex >= page.getTotalPages()) {
            pageIndex = page.getTotalPages() - 1; // 그 사이 공고가 줄었으면 마지막 페이지로
            page = load(kind, args, pageIndex);
        }
        if (page.getTotalElements() == 0) {
            return new Result(true, condition + " 조건에 맞는 " + noun + "가 없습니다.", List.of(), List.of());
        }

        String content = condition + " " + noun + " 총 " + page.getTotalElements() + "건"
                + (page.getTotalPages() > 1 ? " (" + (pageIndex + 1) + "/" + page.getTotalPages() + "페이지)" : "");
        List<MessageEmbed> embeds = page.getContent().stream().map(PostingEmbeds::toEmbed).toList();
        List<Button> buttons = List.of();
        if (page.getTotalPages() > 1) {
            buttons = List.of(
                    Button.secondary(buttonId(kind, pageIndex - 1, args), "◀ 이전").withDisabled(pageIndex == 0),
                    Button.primary(buttonId(kind, pageIndex + 1, args), "다음 ▶").withDisabled(!page.hasNext()));
        }
        return new Result(false, content, embeds, buttons);
    }

    private Page<JobPosting> load(String kind, String[] args, int pageIndex) {
        return switch (kind) {
            case KIND_INTERN -> jobPostingService.findRecent(JobTypes.INTERN, args[0], args[1], pageIndex, PAGE_SIZE);
            case KIND_CONTEST -> jobPostingService.findRecentContests(args[0], pageIndex, PAGE_SIZE);
            default -> jobPostingService.findRecent(args[0], args[1], args[2], pageIndex, PAGE_SIZE);
        };
    }

    /** 버튼 ID에 종류·페이지·조건을 담아, 서버가 따로 상태를 기억하지 않아도 되게 한다. (최대 100자) */
    private static String buttonId(String kind, int pageIndex, String[] args) {
        return BTN_PREFIX + "|" + kind + "|" + pageIndex + "|" + String.join("|", args);
    }
}
