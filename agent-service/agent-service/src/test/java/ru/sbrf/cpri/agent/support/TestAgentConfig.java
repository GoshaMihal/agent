package ru.sbrf.cpri.agent.support;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import ru.sbrf.cpri.agent.service.client.FileAnalysisClientService;
import ru.sbrf.cpri.agent.service.client.SpeechClientService;

/** Подменяет модель и основной сервис: реальные Feign-клиенты в тестах не вызываются. */
@TestConfiguration
public class TestAgentConfig {

    @Bean
    @Primary
    public FakeLlm fakeLlm() {
        return new FakeLlm();
    }

    @Bean
    @Primary
    public FakeInspections fakeInspections() {
        return new FakeInspections();
    }

    @Bean
    @Primary
    public FakeProjects fakeProjects() {
        return new FakeProjects();
    }

    /** «Сегодня» в тестах — воскресенье, 1 ноября 2026: от него модель считает относительные даты. */
    @Bean
    @Primary
    public Clock fixedClock() {
        return Clock.fixed(Instant.parse("2026-11-01T09:00:00Z"), ZoneId.of("Europe/Moscow"));
    }

    @Bean
    @Primary
    public SpeechClientService fakeSpeech() {
        return audio -> "расшифровка " + audio.getOriginalFilename();
    }

    @Bean
    @Primary
    public FileAnalysisClientService fakeFileAnalysis() {
        return (file, prompt) -> "анализ " + file.getOriginalFilename() + ": " + prompt;
    }
}
