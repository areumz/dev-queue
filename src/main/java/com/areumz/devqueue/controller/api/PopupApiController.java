package com.areumz.devqueue.controller.api;

import com.areumz.devqueue.auth.LoginUser;
import com.areumz.devqueue.service.VocabularyService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/popup")
public class PopupApiController {

    private final VocabularyService vocabularyService;

    public PopupApiController(VocabularyService vocabularyService) {
        this.vocabularyService = vocabularyService;
    }

    @GetMapping
    List<PopupWordDto> today(@AuthenticationPrincipal LoginUser user) {
        return vocabularyService.todayPopup(user.getId()).stream().map(PopupWordDto::from).toList();
    }

    @PostMapping("/confirm")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void confirm(@Valid @RequestBody ConfirmRequest request, @AuthenticationPrincipal LoginUser user) {
        vocabularyService.memorize(request.ids(), user.getId());
    }
}
