package com.areumz.devqueue.domain;

/** 사용자 행동 로그의 종류. DB에는 이름 문자열로 저장한다. */
public enum UserEventType {
    ARTICLE_SAVED,
    ARTICLE_VIEWED,
    ARTICLE_MARKED_READ,
    ARTICLE_MARKED_UNREAD,
    ARTICLE_MARKED_IN_PROGRESS,
    ARTICLE_EDITED,
    MEMO_UPDATED,
    ARTICLE_DELETED,
    WORD_ADDED,
    WORD_MEMORIZED,
    WORD_UNMEMORIZED,
    WORD_DELETED,
    WORD_EDITED
}
