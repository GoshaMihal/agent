package ru.sbrf.cpri.agent.task.declarative;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import ru.sbrf.cpri.agent.task.spi.ActionDefinition;
import ru.sbrf.cpri.agent.task.spi.ActionRequest;
import ru.sbrf.cpri.agent.task.spi.FieldDefinition;
import ru.sbrf.cpri.agent.task.spi.QuestionSpec;
import ru.sbrf.cpri.agent.task.spi.StageSpec;
import ru.sbrf.cpri.agent.task.spi.TaskSpec;
import ru.sbrf.cpri.agent.util.Templates;

/** Проверяет описание задачи при создании: ошибка в нём не должна дожить до диалога с пользователем. */
public final class TaskSpecValidator {

    private TaskSpecValidator() {
    }

    public static void validate(TaskSpec spec) {
        requireText(spec.getId(), "У задачи нет идентификатора");
        requireText(spec.getTitle(), "У задачи " + spec.getId() + " нет названия");
        requireText(spec.getServiceId(), "У задачи " + spec.getId() + " нет serviceId");
        if (spec.getStages().isEmpty()) {
            throw invalid(spec, "нет этапов");
        }
        Map<String, Integer> stageOfField = new LinkedHashMap<>();
        Map<String, FieldDefinition> fields = new HashMap<>();
        Set<String> stageIds = new HashSet<>();
        for (int i = 0; i < spec.getStages().size(); i++) {
            StageSpec stage = spec.getStages().get(i);
            requireText(stage.getId(), "У этапа задачи " + spec.getId() + " нет идентификатора");
            if (!stageIds.add(stage.getId())) {
                throw invalid(spec, "этап " + stage.getId() + " описан дважды");
            }
            for (FieldDefinition field : stage.getFields()) {
                if (stageOfField.put(field.getName(), i) != null) {
                    throw invalid(spec, "поле " + field.getName() + " описано дважды");
                }
                fields.put(field.getName(), field);
            }
        }
        for (int i = 0; i < spec.getStages().size(); i++) {
            StageSpec stage = spec.getStages().get(i);
            for (FieldDefinition field : stage.getFields()) {
                checkField(spec, field, i, stageOfField, fields);
            }
            checkTemplates(spec, stage, fields.keySet());
        }
        checkQuestions(spec);
    }

    private static void checkField(TaskSpec spec, FieldDefinition field, int stageIndex, Map<String, Integer> stageOfField,
            Map<String, FieldDefinition> fields) {
        if (field.isAcceptEarly() && stageIndex == 0) {
            throw invalid(spec, "поле " + field.getName() + " первого этапа помечено acceptEarly: раньше первого этапа вводить нечего");
        }
        for (String dependency : field.getDependsOn()) {
            Integer dependencyStage = stageOfField.get(dependency);
            if (dependencyStage == null) {
                throw invalid(spec, "поле " + field.getName() + " зависит от неизвестного поля " + dependency);
            }
            if (dependencyStage > stageIndex) {
                throw invalid(spec, "поле " + field.getName() + " зависит от поля " + dependency + " более позднего этапа");
            }
            if (field.isRequired() && !fields.get(dependency).isRequired()) {
                throw invalid(spec, "обязательное поле " + field.getName() + " зависит от необязательного " + dependency);
            }
        }
        if (reaches(field.getName(), field.getName(), fields, new HashSet<>())) {
            throw invalid(spec, "циклическая зависимость полей через " + field.getName());
        }
    }

    private static boolean reaches(String from, String target, Map<String, FieldDefinition> fields, Set<String> seen) {
        for (String dependency : fields.get(from).getDependsOn()) {
            if (dependency.equals(target)) {
                return true;
            }
            if (fields.containsKey(dependency) && seen.add(dependency) && reaches(dependency, target, fields, seen)) {
                return true;
            }
        }
        return false;
    }

    private static void checkTemplates(TaskSpec spec, StageSpec stage, Set<String> fieldNames) {
        for (String name : Templates.placeholders(stage.getConfirmationTemplate())) {
            if (!fieldNames.contains(name)) {
                throw invalid(spec, "в шаблоне подтверждения этапа " + stage.getId() + " неизвестная подстановка {" + name + "}");
            }
        }
        ActionDefinition action = stage.getAction();
        if (action == null) {
            return;
        }
        Set<String> requestNames = new HashSet<>();
        for (ActionRequest request : action.getRequests()) {
            requireText(request.getName(), "У запроса этапа " + stage.getId() + " нет имени");
            if (!requestNames.add(request.getName())) {
                throw invalid(spec, "запрос " + request.getName() + " описан дважды");
            }
        }
        for (String name : Templates.placeholders(action.getResultTemplate())) {
            int dot = name.indexOf('.');
            boolean known = dot < 0 ? fieldNames.contains(name) : requestNames.contains(name.substring(0, dot));
            if (!known) {
                throw invalid(spec, "в шаблоне результата этапа " + stage.getId() + " неизвестная подстановка {" + name + "}");
            }
        }
    }

    private static void checkQuestions(TaskSpec spec) {
        Set<String> names = new HashSet<>();
        for (QuestionSpec question : spec.getQuestions()) {
            requireText(question.getName(), "У вопроса задачи " + spec.getId() + " нет имени");
            if (!names.add(question.getName())) {
                throw invalid(spec, "вопрос " + question.getName() + " описан дважды");
            }
        }
    }

    private static void requireText(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new IllegalStateException(message);
        }
    }

    private static IllegalStateException invalid(TaskSpec spec, String problem) {
        return new IllegalStateException("Задача " + spec.getId() + ": " + problem);
    }
}
