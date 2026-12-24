package com.areumz.devqueue.controller.api;

import com.areumz.devqueue.service.VocabularyService.VocabularyEntry;
import java.time.LocalDateTime;

public record VocabularyListItemDto(Long id, String word, String meaning, String contextSentence,
                                    boolean memorized, LocalDateTime createdAt, Long articleId,
                                    String articleTitle) {

    public static VocabularyListItemDto from(VocabularyEntry entry) {
        var v = entry.vocabulary();
        return new VocabularyListItemDto(v.getId(), v.getWord(), v.getMeaning(), v.getContextSentence(),
                v.isMemorized(), v.getCreatedAt(), v.getArticleId(), entry.article().getTitle());
    }
}
