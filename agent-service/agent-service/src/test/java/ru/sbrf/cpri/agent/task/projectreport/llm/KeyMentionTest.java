package ru.sbrf.cpri.agent.task.projectreport.llm;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class KeyMentionTest {

    @Test
    void labelWordsAreFoundInAnyFormButNotInOtherWordsThatMerelyStartTheSame() {
        assertThat(KeyMention.isNamed("Город", "в городе Самара")).isTrue();
        assertThat(KeyMention.isNamed("Улица", "на улицу Ленина")).isTrue();
        assertThat(KeyMention.isNamed("Дом", "дом 12")).isTrue();
        assertThat(KeyMention.isNamed("Дом", "Домодедово")).as("слово длиннее подписи больше чем на окончание").isFalse();
        assertThat(KeyMention.isNamed("Город", "Самара")).isFalse();
        assertThat(KeyMention.isNamed(null, "город")).isFalse();
        assertThat(KeyMention.isNamed("Город", null)).isFalse();
    }

    @Test
    void yoAndCaseDoNotMatter() {
        assertThat(KeyMention.isNamed("Центрально-Чернозёмный банк", "ЦЕНТРАЛЬНО черноземный")).isTrue();
    }

    @Test
    void keyNameAtTheStartOfAValueIsCutOffTogetherWithItsSeparators() {
        assertThat(KeyMention.withoutLeadingKeyName("ТБ", "ТБ 54")).isEqualTo("54");
        assertThat(KeyMention.withoutLeadingKeyName("ТБ", "ТБ: 54")).isEqualTo("54");
        assertThat(KeyMention.withoutLeadingKeyName("Город", "город — Самара")).isEqualTo("Самара");
        assertThat(KeyMention.withoutLeadingKeyName("Улица", "улицу Карла Маркса")).isEqualTo("Карла Маркса");
    }

    @Test
    void valueIsLeftAloneWhenNothingWouldRemainOrTheKeyNameIsNotAtTheStart() {
        assertThat(KeyMention.withoutLeadingKeyName("Город", "Город")).isEqualTo("Город");
        assertThat(KeyMention.withoutLeadingKeyName("Город", "Самара город")).isEqualTo("Самара город");
        assertThat(KeyMention.withoutLeadingKeyName("ТБ", "Поволжский банк")).isEqualTo("Поволжский банк");
        assertThat(KeyMention.withoutLeadingKeyName(null, "ТБ 54")).isEqualTo("ТБ 54");
    }
}
