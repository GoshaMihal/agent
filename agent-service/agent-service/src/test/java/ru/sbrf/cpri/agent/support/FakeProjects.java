package ru.sbrf.cpri.agent.support;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import lombok.Value;
import ru.sbrf.cpri.agent.client.dto.AggregationGosbDto;
import ru.sbrf.cpri.agent.client.dto.AggregationTbDto;
import ru.sbrf.cpri.agent.client.dto.ProjectInfoDto;
import ru.sbrf.cpri.agent.client.dto.ProjectInfoKeyDto;
import ru.sbrf.cpri.agent.client.dto.ProjectKeyDto;
import ru.sbrf.cpri.agent.client.dto.ProjectKeyValueDto;
import ru.sbrf.cpri.agent.client.dto.StatusCountsDto;
import ru.sbrf.cpri.agent.exceptions.StepFailedException;
import ru.sbrf.cpri.agent.service.client.ProjectsClientService;

/**
 * project-service в памяти: три ключа (ТБ со справочником, город и улица — текстовые) и пять проектов в двух городах для {@code info},
 * готовая сводка для {@code aggregationStatuses} (какие id и дату ей передали, видно в {@link #calls()}).
 */
public class FakeProjects implements ProjectsClientService {

    public static final String ZTB = "ZTB";
    public static final String CITY = "Component_city";
    public static final String STREET = "Component_street";

    private static final Map<String, String> LABELS = Map.of(ZTB, "ТБ", CITY, "Город", STREET, "Улица");

    private final AtomicInteger failures = new AtomicInteger();
    private final List<String> calls = new ArrayList<>();
    private volatile List<ProjectKeyDto> keys = defaultKeys();
    private volatile List<FakeProject> projects = defaultProjects();
    private volatile List<AggregationTbDto> aggregation = defaultAggregation();

    public static List<ProjectKeyDto> defaultKeys() {
        return List.of(
                new ProjectKeyDto("k-ztb", ZTB, "ТБ", List.of(new ProjectKeyValueDto("54", "Поволжский банк"),
                        new ProjectKeyValueDto("13", "Центрально-Чернозёмный банк"), new ProjectKeyValueDto("40", "Северо-Западный банк"))),
                new ProjectKeyDto("k-city", CITY, "Город", List.of()),
                new ProjectKeyDto("k-street", STREET, "Улица", List.of()));
    }

    /** p1 и p2 — Самара, p3 — Казань, p4 и p5 — Санкт-Петербург. */
    public static List<FakeProject> defaultProjects() {
        return List.of(
                project("p1", "Поволжский банк", "Самара", "Ленина"),
                project("p2", "Поволжский банк", "Самара", "Садовая"),
                project("p3", "Поволжский банк", "Казань", "Ленина"),
                project("p4", "Северо-Западный банк", "Санкт-Петербург", "Невский проспект"),
                project("p5", "Северо-Западный банк", "Санкт-Петербург", "Садовая"));
    }

    public static FakeProject project(String id, String ztb, String city, String street) {
        Map<String, String> values = new LinkedHashMap<>();
        values.put(ZTB, ztb);
        values.put(CITY, city);
        values.put(STREET, street);
        return new FakeProject(id, values);
    }

    /** ТБ 54 с двумя ГОСБ и ТБ 13 без ГОСБ: ответ ручки, в котором есть что показать в таблице. */
    public static List<AggregationTbDto> defaultAggregation() {
        AggregationGosbDto samara = new AggregationGosbDto("8592", "Самарское", 3, 2, counts(1, 0, 50), counts(1, 0, null), counts(1, 0, 50));
        AggregationGosbDto tolyatti = new AggregationGosbDto("8634", "Тольяттинское", 1, 1, counts(0, 1, 100), counts(0, 0, null), counts(0, 1, 100));
        return List.of(
                new AggregationTbDto("54", "Поволжский банк", 4, 3, counts(1, 1, 67), counts(1, 0, null), counts(1, 1, 100), List.of(samara, tolyatti)),
                new AggregationTbDto("13", "Центрально-Чернозёмный банк", 2, 2, counts(1, 0, 50), counts(0, 1, null), counts(1, 0, 50), List.of()));
    }

    private static StatusCountsDto counts(Integer onTime, Integer overdue, Integer percent) {
        return new StatusCountsDto(onTime, overdue, percent);
    }

    public synchronized void reset() {
        failures.set(0);
        calls.clear();
        keys = defaultKeys();
        projects = defaultProjects();
        aggregation = defaultAggregation();
    }

    public void setKeys(List<ProjectKeyDto> keys) {
        this.keys = keys;
    }

    public void setProjects(List<FakeProject> projects) {
        this.projects = projects;
    }

    public void setAggregation(List<AggregationTbDto> aggregation) {
        this.aggregation = aggregation;
    }

    /** Первые {@code count} запросов падают, как при недоступном сервисе. */
    public void failNext(int count) {
        failures.set(count);
    }

    public synchronized List<String> calls() {
        return List.copyOf(calls);
    }

    @Override
    public List<ProjectKeyDto> keys() {
        record("keys");
        return keys;
    }

    @Override
    public List<ProjectInfoDto> info(List<String> keyNames) {
        record("info " + String.join(",", keyNames));
        return projects.stream().map(p -> new ProjectInfoDto(p.getId(), keyNames.stream().filter(p.getValues()::containsKey)
                .map(name -> new ProjectInfoKeyDto(LABELS.get(name), name, List.of(p.getValues().get(name)))).toList())).toList();
    }

    @Override
    public List<AggregationTbDto> aggregationStatuses(List<String> projectIds, long reportDateMillis, String type) {
        record("aggregation ids=" + (projectIds.isEmpty() ? "*" : String.join(",", projectIds)) + " date=" + reportDateMillis + " type=" + type);
        return aggregation;
    }

    private synchronized void record(String call) {
        calls.add(call);
        if (failures.getAndUpdate(n -> Math.max(0, n - 1)) > 0) {
            throw new StepFailedException("project-service недоступен", new IllegalStateException("fake"));
        }
    }

    /** Проект для {@code info}: значения его ключей. */
    @Value
    public static class FakeProject {
        String id;
        Map<String, String> values;
    }
}
