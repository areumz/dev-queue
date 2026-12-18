package com.areumz.devqueue.controller.api;

import com.areumz.devqueue.domain.Category;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

// 255는 DB 컬럼 길이. 여기서 막지 않으면 500이 된다
public record ArticleRequest(
        @NotBlank @Size(max = 255) String title,
        @NotBlank @Size(max = 255) String url,
        @NotNull Category category,
        @Size(max = 255) String memo) {
}
