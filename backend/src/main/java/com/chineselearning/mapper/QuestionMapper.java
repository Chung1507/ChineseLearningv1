package com.chineselearning.mapper;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

import com.chineselearning.dto.response.QuestionResponse;
import com.chineselearning.entity.QuestionType;
import com.chineselearning.entity.QuestionVersion;
import com.chineselearning.exception.InvalidQuestionDataException;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Component
public class QuestionMapper {
    private final ObjectMapper json;

    private com.chineselearning.repository.StimulusRepository stimuli;

    public QuestionMapper(ObjectMapper json) { this.json = json; }

    @org.springframework.beans.factory.annotation.Autowired
    void setStimuli(com.chineselearning.repository.StimulusRepository stimuli) { this.stimuli = stimuli; }

    public QuestionResponse toResponse(QuestionVersion version) {
        requireSupportedSchema(version);
        JsonNode prompt = readObject(version.getPrompt(), "prompt");
        var type = version.getType();
        var stimulus = stimuli == null ? null : stimuli.find(version.getStimulusVersionId()).orElse(null);
        return new QuestionResponse(version.getQuestionId(), version.getId(), version.getVersionNo(),
            type, version.getSkill(), requiredText(prompt, "text"),
            type == QuestionType.SINGLE_CHOICE || type == QuestionType.MULTIPLE_CHOICE ? readOptions(prompt.path("options"), 2) : List.of(),
            type == QuestionType.WORD_ORDER ? readOptions(prompt.path("tokens"), 2) : List.of(),
            type == QuestionType.FILL_IN_BLANK ? readOptions(prompt.path("blanks"), 1) : List.of(),
            type == QuestionType.MATCHING ? readOptions(prompt.path("left"), 1) : List.of(),
            type == QuestionType.MATCHING ? readOptions(prompt.path("right"), 1) : List.of(),
            type == QuestionType.HANDWRITING ? requiredText(prompt, "target") : null,
            stimulus == null ? null : stimulus.id(),
            stimulus != null && "READING".equals(version.getSkill()) && "READING".equals(stimulus.kind())
                ? stimulus.textContent() : null);
    }

    public void requireSupportedSchema(QuestionVersion version) {
        if (version.getSchemaVersion() != 1) {
            throw new InvalidQuestionDataException("Unsupported schema for question version " + version.getId());
        }
    }

    public JsonNode readObject(String payload, String field) {
        if (payload != null) {
            try {
                JsonNode node = json.readTree(payload);
                if (node != null && node.isObject()) {
                    return node;
                }
            } catch (JacksonException ignored) {
                // Keep the stored payload out of the exception.
            }
        }
        throw new InvalidQuestionDataException("Invalid question " + field);
    }

    private static List<QuestionResponse.Option> readOptions(JsonNode nodes, int minimum) {
        if (!nodes.isArray() || nodes.size() < minimum) {
            throw new InvalidQuestionDataException("Invalid question option list");
        }

        var options = new ArrayList<QuestionResponse.Option>();
        var ids = new HashSet<String>();
        for (JsonNode node : nodes) {
            String id = requiredText(node, "id");
            if (!ids.add(id)) {
                throw new InvalidQuestionDataException("Duplicate question option ID");
            }
            options.add(new QuestionResponse.Option(id, requiredText(node, "text")));
        }
        return List.copyOf(options);
    }

    private static String requiredText(JsonNode node, String field) {
        JsonNode value = node.path(field);
        if (!value.isString() || value.asString().isBlank()) {
            throw new InvalidQuestionDataException("Invalid question prompt field: " + field);
        }
        return value.asString();
    }
}
