package com.areumz.devqueue.controller.api;

import com.areumz.devqueue.auth.LoginUser;
import com.areumz.devqueue.service.VocabularyService;
import com.areumz.devqueue.service.VocabularySort;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class VocabularyApiController {

    private final VocabularyService vocabularyService;

    public VocabularyApiController(VocabularyService vocabularyService) {
        this.vocabularyService = vocabularyService;
    }

    @GetMapping("/vocabularies")
    List<VocabularyListItemDto> listAll(@RequestParam(required = false) Boolean memorized,
                                        @RequestParam(required = false) String q,
                                        @RequestParam(defaultValue = "NEWEST") VocabularySort sort,
                                        @AuthenticationPrincipal LoginUser user) {
        return vocabularyService.findMyVocabularies(user.getId(), memorized, q, sort).stream()
                .map(VocabularyListItemDto::from).toList();
    }

    @GetMapping("/articles/{id}/vocabularies")
    List<VocabularyDto> list(@PathVariable Long id, @AuthenticationPrincipal LoginUser user) {
        return vocabularyService.findByArticleId(id, user.getId()).stream().map(VocabularyDto::from).toList();
    }

    @PostMapping("/articles/{id}/vocabularies")
    @ResponseStatus(HttpStatus.CREATED)
    VocabularyDto create(@PathVariable Long id, @Valid @RequestBody VocabularyRequest request,
                         @AuthenticationPrincipal LoginUser user) {
        return VocabularyDto.from(
                vocabularyService.addVocabulary(id, user.getId(), request.word(), request.meaning(),
                        request.contextSentence()));
    }

    @PutMapping("/vocabularies/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void update(@PathVariable Long id, @Valid @RequestBody VocabularyRequest request,
                @AuthenticationPrincipal LoginUser user) {
        vocabularyService.updateVocabulary(id, user.getId(), request.word(), request.meaning(),
                request.contextSentence());
    }

    @PostMapping("/vocabularies/{id}/toggle")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void toggle(@PathVariable Long id, @AuthenticationPrincipal LoginUser user) {
        vocabularyService.toggleMemorized(id, user.getId());
    }

    @DeleteMapping("/vocabularies/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable Long id, @AuthenticationPrincipal LoginUser user) {
        vocabularyService.deleteVocabulary(id, user.getId());
    }
}
