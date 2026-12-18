package com.areumz.devqueue.controller.api;

import jakarta.validation.constraints.Size;
import java.util.List;

public record ConfirmRequest(@Size(max = 3) List<Long> ids) {
    // copyOf는 null 원소를 거부한다. 역직렬화 실패가 되어 400으로 나간다
    public ConfirmRequest {
        ids = ids == null ? List.of() : List.copyOf(ids);
    }
}
