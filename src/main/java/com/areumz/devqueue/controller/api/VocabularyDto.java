package com.areumz.devqueue.controller.api;

import com.areumz.devqueue.domain.Vocabulary;
import java.time.LocalDateTime;

public record VocabularyDto(Long id, String word, String meaning, String contextSentence, boolean memorized,
                            Long articleId, LocalDateTime createdAt) {

    public static VocabularyDto from(Vocabulary vocabulary) {
        return new VocabularyDto(vocabulary.getId(), vocabulary.getWord(), vocabulary.getMeaning(),
                vocabulary.getContextSentence(), vocabulary.isMemorized(), vocabulary.getArticleId(),
                vocabulary.getCreatedAt());
    }
}
