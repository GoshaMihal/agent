package ru.sbrf.cpri.agent.service.client;

import java.util.List;
import ru.sbrf.cpri.agent.client.dto.AggregationTbDto;
import ru.sbrf.cpri.agent.client.dto.ProjectInfoDto;
import ru.sbrf.cpri.agent.client.dto.ProjectKeyDto;

/** Обёртка над клиентом project-service: единый перевод сбоев в StepFailedException. Все запросы только читают, повтор безопасен. */
public interface ProjectsClientService {

    /** Уникальные ключи проектов со справочниками значений. */
    List<ProjectKeyDto> keys();

    /** Все проекты, у каждого только ключи с указанными именами. */
    List<ProjectInfoDto> info(List<String> keyNames);

    /**
     * Сводка по ТБ и ГОСБ проектов группы «Исполнение» на дату отчёта (миллисекунды, project-service читает их как UTC-дату) для типа
     * {@code type}. Пустой список id — по всем подходящим проектам.
     */
    List<AggregationTbDto> aggregationStatuses(List<String> projectIds, long reportDateMillis, String type);
}
