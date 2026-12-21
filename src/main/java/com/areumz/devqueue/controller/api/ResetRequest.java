package com.areumz.devqueue.controller.api;

import com.areumz.devqueue.validation.ValidPassword;
import jakarta.validation.constraints.NotBlank;

public record ResetRequest(@NotBlank String token, @ValidPassword @NotBlank String newPassword) {
}
