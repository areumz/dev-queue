package com.areumz.devqueue.controller.api;

import jakarta.validation.constraints.NotBlank;

public record TokenRequest(@NotBlank String token) {
}
