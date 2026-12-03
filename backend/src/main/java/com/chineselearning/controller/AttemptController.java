package com.chineselearning.controller;

import com.chineselearning.dto.request.PracticeConfiguration;
import com.chineselearning.dto.response.AttemptResponse;
import com.chineselearning.dto.response.AttemptResponse.Availability;
import com.chineselearning.service.AttemptService;
import com.chineselearning.service.TestGenerationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/attempts")
public class AttemptController {
    private final TestGenerationService generation;
    private final AttemptService attempts;

    public AttemptController(TestGenerationService generation, AttemptService attempts) {
        this.generation = generation;
        this.attempts = attempts;
    }

    @PostMapping("/preview")
    public Availability preview(@Valid @RequestBody PracticeConfiguration config) {
        return generation.preview(config);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AttemptResponse create(
        @CookieValue(name = GuestSessionController.COOKIE_NAME, required = false) String token,
        @Valid @RequestBody PracticeConfiguration config
    ) {
        return attempts.create(token, config);
    }
}
