package com.jobbot;

import net.dv8tion.jda.api.JDABuilder;
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.events.session.ReadyEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.interactions.commands.build.Commands;

public class JobBotApplication extends ListenerAdapter {

    // 테스트 서버 ID (서버 우클릭 → ID 복사, 개발자 모드 필요)
    private static final String TEST_GUILD_ID = System.getenv().getOrDefault("TEST_GUILD_ID", "");

    public static void main(String[] args) throws Exception {
        String token = System.getenv("DISCORD_TOKEN");
        if (token == null || token.isBlank()) {
            throw new IllegalStateException("DISCORD_TOKEN 환경변수가 없습니다.");
        }
        JDABuilder.createDefault(token)
                .addEventListeners(new JobBotApplication())
                .build()
                .awaitReady();
    }

    @Override
    public void onReady(ReadyEvent event) {
        if (TEST_GUILD_ID.isBlank()) {
            System.out.println("TEST_GUILD_ID가 없어 명령어를 등록하지 않았습니다.");
            return;
        }
        var guild = event.getJDA().getGuildById(TEST_GUILD_ID);
        if (guild == null) {
            System.out.println("테스트 서버를 찾을 수 없습니다. ID와 봇 초대 상태를 확인하세요.");
            return;
        }
        guild.updateCommands()
                .addCommands(Commands.slash("인턴", "최신 인턴 공고 보기"))
                .queue();
    }

    @Override
    public void onSlashCommandInteraction(SlashCommandInteractionEvent event) {
        if (event.getName().equals("인턴")) {
            event.reply("인턴 공고를 조회하는 중입니다.").queue();
        }
    }
}
