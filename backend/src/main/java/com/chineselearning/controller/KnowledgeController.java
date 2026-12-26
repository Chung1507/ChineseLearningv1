package com.chineselearning.controller;

import java.util.List;
import java.util.UUID;

import com.chineselearning.dto.response.HskLevelResponse;
import com.chineselearning.dto.response.KnowledgeItemResponse;
import com.chineselearning.dto.response.LessonResponse;
import com.chineselearning.service.KnowledgeService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class KnowledgeController {
    private final KnowledgeService knowledge;

    public KnowledgeController(KnowledgeService knowledge) {
        this.knowledge = knowledge;
    }

    @GetMapping("/levels")
    public List<HskLevelResponse> listLevels() {
        return knowledge.listLevels();
    }

    @GetMapping("/levels/{id}/lessons")
    public List<LessonResponse> listLessons(@PathVariable UUID id) {
        return knowledge.listLessons(id);
    }

    @GetMapping("/lessons/{id}")
    public LessonResponse getLesson(@PathVariable UUID id) {
        return knowledge.getLesson(id);
    }

    @GetMapping("/lessons/{id}/items")
    public List<KnowledgeItemResponse> listItems(@PathVariable UUID id, @RequestParam(defaultValue = "") String q,
                                                 @RequestParam(defaultValue = "VOCABULARY") String kind) {
        return knowledge.listItems(id, q, kind);
    }
}
