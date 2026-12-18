package com.areumz.devqueue.controller.api;

import jakarta.validation.constraints.Size;
import java.util.List;

public record ConfirmRequest(@Size(max = 3) List<Long> ids) {
    // id가 null이면 빈 리스트로 변환. (리스트 내부에 null이 있으면 객체 생성 실패, 400 반환)
    public ConfirmRequest {
        ids = ids == null ? List.of() : List.copyOf(ids);
    }
}
