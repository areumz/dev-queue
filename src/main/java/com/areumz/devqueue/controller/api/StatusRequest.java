package com.areumz.devqueue.controller.api;

import com.areumz.devqueue.domain.ReadStatus;
import jakarta.validation.constraints.NotNull;

public record StatusRequest(@NotNull ReadStatus status) {
}
