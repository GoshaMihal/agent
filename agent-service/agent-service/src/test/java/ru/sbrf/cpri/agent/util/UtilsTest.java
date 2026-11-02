package ru.sbrf.cpri.agent.util;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.core.type.TypeReference;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

@SuppressWarnings("unchecked")
class UtilsTest {

    @Test
    void numbersAreParsedToCanonicalForm() {
        assertThat(Numbers.parse("12,50")).contains("12.5");
        assertThat(Numbers.parse(" 40 ")).contains("40");
        assertThat(Numbers.parse(1.50)).contains("1.5");
        assertThat(Numbers.parse("пять")).isEmpty();
        assertThat(Numbers.parse(null)).isEmpty();
    }

    @Test
    void plainTextIsWordsWithoutJsonDebris() {
        Map<String, Object> args = Map.of("words", " состояние кровли ", "debris", "spreading\n  }\n ]\n}", "comment", "трещина\nна ступенях", "punct", ", ");

        assertThat(Args.plain(args, "words")).isEqualTo("состояние кровли");
        assertThat(Args.plain(args, "comment")).as("перевод строки сам по себе не мусор").isEqualTo("трещина\nна ступенях");
        assertThat(Args.plain(args, "debris")).as("обрывок JSON вместо слов").isNull();
        assertThat(Args.plain(args, "punct")).isNull();
        assertThat(Args.plain(args, "missing")).isNull();
    }

    @Test
    void aliasMapGivesShortNumbersAndResolvesThemBack() {
        AliasMap<String> aliases = new AliasMap<>("S", List.of("первый", "второй"));

        assertThat(aliases.aliases()).containsExactly("S1", "S2");
        assertThat(aliases.resolve(" S2 ")).isEqualTo("второй");
        assertThat(aliases.resolve("S9")).isNull();
        assertThat(aliases.resolve(null)).isNull();
        assertThat(aliases.alias("первый")).isEqualTo("S1");
        assertThat(aliases.render(s -> "шаг " + s)).isEqualTo("- S1 / шаг первый\n- S2 / шаг второй\n");
        assertThat(aliases.isEmpty()).isFalse();
        assertThat(new AliasMap<String>("S", List.of()).isEmpty()).isTrue();
    }

    @Test
    void idempotencyKeyIsStablePerMessageStepAndItem() {
        UUID id = UUID.fromString("00000000-0000-0000-0000-000000000001");

        assertThat(IdempotencyKeys.of(id, 2, -1)).isEqualTo("00000000-0000-0000-0000-000000000001:2:-1");
        assertThat(IdempotencyKeys.of(id, 2, 3)).isNotEqualTo(IdempotencyKeys.of(id, 2, 4));
    }

    @Test
    void argsReadModelAnswersLeniently() {
        Map<String, Object> args = Map.of("text", "  привет ", "blank", " ", "punct", "—", "flag", true, "list", List.of("a", "b"),
                "objects", List.of(Map.of("k", "v"), "не объект"));

        assertThat(Args.text(args, "text")).isEqualTo("привет");
        assertThat(Args.text(args, "blank")).isNull();
        assertThat(Args.text(args, "punct")).as("заглушки без букв и цифр считаются пустыми").isNull();
        assertThat(Args.text(args, "missing")).isNull();
        assertThat(Args.flag(args, "flag")).isTrue();
        assertThat(Args.flag(args, "missing")).isFalse();
        assertThat((List<Object>) Args.list(args, "list")).containsExactly("a", "b");
        assertThat(Args.list(args, "text")).isEmpty();
        assertThat(Args.objects(args, "objects")).containsExactly(Map.of("k", "v"));
    }

    @Test
    void schemasDescribeForcedFunctions() {
        var function = Schemas.function("pick", "выбор", Map.of("x", Schemas.oneOf(List.of("a", "unclear"), "значение")), "x");

        assertThat(function.getName()).isEqualTo("pick");
        assertThat(function.getParameters()).containsEntry("type", "object").containsEntry("required", List.of("x"));
        assertThat(Schemas.string("d")).containsEntry("type", "string");
        assertThat(Schemas.number("d")).containsEntry("type", "number");
        assertThat(Schemas.bool("d")).containsEntry("type", "boolean");
        assertThat(Schemas.array(Map.of("type", "string"), "d")).containsEntry("type", "array");
    }

    @Test
    void jsonRoundTripAndTolerantReading() {
        Map<String, Object> map = new HashMap<>();
        map.put("a", 1);
        map.put("b", null);

        String json = JsonUtils.toJson(map);

        assertThat(JsonUtils.toMap(json)).containsEntry("a", 1).containsEntry("b", null);
        assertThat(JsonUtils.toMap(null)).isEmpty();
        assertThat(JsonUtils.toJson(null)).isNull();
        assertThat(JsonUtils.fromJson("", Map.class)).isNull();
        assertThat(JsonUtils.fromJson("[\"x\"]", new TypeReference<List<String>>() {
        })).containsExactly("x");
        assertThat(JsonUtils.convert(Map.of("n", 1), new TypeReference<Map<String, Integer>>() {
        })).containsEntry("n", 1);
        assertThat(JsonUtils.convert(null, Map.class)).isNull();
        assertThatThrownBy(() -> JsonUtils.fromJson("{не json", Map.class)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void mapCopyKeepsNullValuesUnlikeMapCopyOf() {
        Map<String, Object> source = new HashMap<>();
        source.put("a", null);

        Map<String, Object> copy = Maps.copy(source);

        assertThat(copy).containsEntry("a", null);
        assertThatThrownBy(() -> copy.put("b", 1)).isInstanceOf(UnsupportedOperationException.class);
        assertThat(Maps.copy(null)).isEmpty();
    }

    @Test
    void currentUserIsThreadLocalAndClearable() {
        CurrentUser.set("42");
        assertThat(CurrentUser.get()).isEqualTo("42");
        CurrentUser.clear();
        assertThat(CurrentUser.get()).isNull();
    }

    @Test
    void traceContextPutsAndRemovesMdcKeys() throws Exception {
        UUID session = UUID.randomUUID();
        try (AutoCloseable ignored = TraceContext.with(session, UUID.randomUUID(), 3)) {
            assertThat(org.slf4j.MDC.get("sessionId")).isEqualTo(session.toString());
            assertThat(org.slf4j.MDC.get("stepIndex")).isEqualTo("3");
        }
        assertThat(org.slf4j.MDC.get("sessionId")).isNull();
    }
}
