package com.jobbot.config;

import com.jobbot.bot.SlashCommandListener;
import net.dv8tion.jda.api.JDA;
import net.dv8tion.jda.api.JDABuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class DiscordConfig {

    @Bean(destroyMethod = "shutdown")
    public JDA jda(@Value("${discord.token}") String token, SlashCommandListener listener)
            throws InterruptedException {
        if (token == null || token.isBlank()) {
            throw new IllegalStateException("DISCORD_TOKEN 환경변수가 없습니다.");
        }
        return JDABuilder.createDefault(token)
                .addEventListeners(listener)
                .build()
                .awaitReady();
    }
}
