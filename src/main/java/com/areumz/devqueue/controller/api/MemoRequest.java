package com.areumz.devqueue.controller.api;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record MemoRequest(@NotNull @Size(max = 255) String memo) {
}
