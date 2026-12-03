package com.chineselearning;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.chineselearning.dto.request.PracticeConfiguration;
import com.chineselearning.dto.response.QuestionResponse;
import com.chineselearning.entity.QuestionType;
import com.chineselearning.repository.HskLevelRepository;
import com.chineselearning.repository.KnowledgeItemRepository;
import com.chineselearning.repository.LessonRepository;
import com.chineselearning.service.QuestionBankService;
import com.chineselearning.service.impl.TestGenerationServiceImpl;
import org.junit.jupiter.api.Test;
import org.springframework.web.ErrorResponseException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class TestGenerationTests {
    private final KnowledgeItemRepository items = mock(KnowledgeItemRepository.class);
    private final QuestionBankService bank = mock(QuestionBankService.class);
    private final TestGenerationServiceImpl service = new TestGenerationServiceImpl(
        mock(HskLevelRepository.class), mock(LessonRepository.class), items, bank);

    private final UUID itemId = UUID.randomUUID();
    private final PracticeConfiguration.Scope scope = new PracticeConfiguration.Scope(Set.of(), Set.of(), Set.of(itemId));

    @Test
    void previewAndGenerationShareCandidatesAndRespectRequestedCount() {
        var first = question();
        var second = question();
        var third = question();
        allowItem(List.of(first, second, third));

        var configuration = config(2);
        assertThat(service.preview(configuration).availableCount()).isEqualTo(3);
        assertThat(service.generate(configuration)).hasSize(2).doesNotHaveDuplicates()
            .allMatch(List.of(first, second, third)::contains);
    }

    @Test
    void generationRejectsShortageAndOutOfScopeItems() {
        allowItem(List.of(question()));
        assertThat(service.preview(config(2)).sufficient()).isFalse();
        assertThatExceptionOfType(ErrorResponseException.class).isThrownBy(() -> service.generate(config(2)))
            .satisfies(error -> {
                assertThat(error.getStatusCode().value()).isEqualTo(422);
                assertThat(error.getBody().getProperties()).containsEntry("availableCount", 1);
            });

        UUID invalidItem = UUID.randomUUID();
        var invalid = new PracticeConfiguration("PRACTICE",
            new PracticeConfiguration.Scope(Set.of(), Set.of(), Set.of(invalidItem)), Set.of("VOCABULARY"), 1);
        assertThatExceptionOfType(ErrorResponseException.class).isThrownBy(() -> service.preview(invalid))
            .satisfies(error -> assertThat(error.getBody().getProperties()).containsEntry("code", "INVALID_SCOPE"));
    }

    private void allowItem(List<QuestionResponse> questions) {
        when(items.countPracticeItems(new UUID[]{itemId}, new UUID[0], new UUID[0])).thenReturn(1L);
        when(bank.findPublishedVocabulary(scope.levelIds(), scope.lessonIds(), scope.itemIds())).thenReturn(questions);
    }

    private PracticeConfiguration config(int count) {
        return new PracticeConfiguration("PRACTICE", scope, Set.of("VOCABULARY"), count);
    }

    private static QuestionResponse question() {
        return new QuestionResponse(UUID.randomUUID(), UUID.randomUUID(), 1, QuestionType.HANZI_INPUT,
            "VOCABULARY", "Prompt", List.of());
    }
}
