package com.areumz.devqueue.controller.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// 255는 DB 컬럼 길이. 여기서 막지 않으면 500이 된다
public record VocabularyRequest(
        @NotBlank @Size(max = 255) String word,
        @NotBlank @Size(max = 255) String meaning,
        @Size(max = 500) String contextSentence) {
}
