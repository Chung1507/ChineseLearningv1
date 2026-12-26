package com.chineselearning.dto.response;

import java.util.UUID;

public record KnowledgeItemResponse(UUID id, String hanzi, String pinyin, String meaningVi, String grammarPattern) {
}
