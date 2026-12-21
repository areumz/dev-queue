package com.areumz.devqueue.controller.api;

import com.areumz.devqueue.validation.ValidPassword;
import jakarta.validation.constraints.NotBlank;

public record PasswordChangeRequest(@NotBlank String currentPassword, @ValidPassword @NotBlank String newPassword) {
}
