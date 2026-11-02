package ru.sbrf.cpri.agent.task.spi;

import java.util.List;
import java.util.Map;
import ru.sbrf.cpri.agent.domain.model.OptionView;

/** Что делает ветвь негативного исхода. */
public sealed interface BranchResult permits ClarifyBranchResult, ReplyBranchResult {

    static ClarifyBranchResult clarify(String kind, String text, List<OptionView> options, Map<String, Object> context) {
        return new ClarifyBranchResult(kind, text, options, context, Map.of());
    }

    static ClarifyBranchResult clarify(String kind, String text, List<OptionView> options, Map<String, Object> context, Map<String, Object> payload) {
        return new ClarifyBranchResult(kind, text, options, context, payload);
    }

    static ReplyBranchResult reply(String text) {
        return new ReplyBranchResult(text, List.of(), Map.of());
    }

    static ReplyBranchResult reply(String text, List<OptionView> options) {
        return new ReplyBranchResult(text, options, Map.of());
    }

    static ReplyBranchResult reply(String text, List<OptionView> options, Map<String, Object> payload) {
        return new ReplyBranchResult(text, options, payload);
    }
}
