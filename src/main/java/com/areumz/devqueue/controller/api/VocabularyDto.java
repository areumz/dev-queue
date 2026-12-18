package com.areumz.devqueue.controller.api;

import com.areumz.devqueue.domain.Vocabulary;

public record VocabularyDto(Long id, String word, String meaning, boolean memorized, Long articleId) {

    public static VocabularyDto from(Vocabulary vocabulary) {
        return new VocabularyDto(vocabulary.getId(), vocabulary.getWord(), vocabulary.getMeaning(),
                vocabulary.isMemorized(), vocabulary.getArticleId());
    }
}
