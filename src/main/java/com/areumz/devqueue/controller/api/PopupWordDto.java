package com.areumz.devqueue.controller.api;

import com.areumz.devqueue.exception.InvalidUrlException;
import com.areumz.devqueue.service.VocabularyService.PopupWord;
import com.areumz.devqueue.url.UrlNormalizer;

public record PopupWordDto(Long id, String word, String meaning, String contextSentence,
                           Long articleId, String articleTitle, String articleHost) {

    public static PopupWordDto from(PopupWord popupWord) {
        return new PopupWordDto(popupWord.vocabulary().getId(), popupWord.vocabulary().getWord(),
                popupWord.vocabulary().getMeaning(), popupWord.vocabulary().getContextSentence(),
                popupWord.article().getId(), popupWord.article().getTitle(), hostOrNull(popupWord.article().getUrl()));
    }

    // 예전에 저장된 URL은 정규화가 안 될 수 있다. 표시용 값 때문에 500을 내지 않는다
    private static String hostOrNull(String url) {
        try {
            return UrlNormalizer.host(url);
        } catch (InvalidUrlException e) {
            return null;
        }
    }
}
