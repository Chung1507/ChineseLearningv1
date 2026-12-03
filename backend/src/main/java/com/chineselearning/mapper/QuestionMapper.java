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

    public QuestionMapper(ObjectMapper json) {
        this.json = json;
    }

    public QuestionResponse toResponse(QuestionVersion version) {
        requireSupportedSchema(version);
        JsonNode prompt = readObject(version.getPrompt(), "prompt");
        List<QuestionResponse.Option> options = version.getType() == QuestionType.SINGLE_CHOICE
            ? readOptions(prompt.path("options")) : List.of();

        return new QuestionResponse(version.getQuestionId(), version.getId(), version.getVersionNo(),
            version.getType(), version.getSkill(), requiredText(prompt, "text"), options);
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

    private static List<QuestionResponse.Option> readOptions(JsonNode nodes) {
        if (!nodes.isArray() || nodes.size() < 2) {
            throw new InvalidQuestionDataException("Single choice requires at least two options");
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
