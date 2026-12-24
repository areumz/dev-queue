package com.areumz.devqueue.controller.api;

import com.areumz.devqueue.auth.LoginUser;
import com.areumz.devqueue.domain.Category;
import com.areumz.devqueue.service.ArticleService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Objects;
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
@RequestMapping("/api/articles")
public class ArticleApiController {

    private final ArticleService articleService;

    public ArticleApiController(ArticleService articleService) {
        this.articleService = articleService;
    }

    @GetMapping
    List<ArticleDto> list(@RequestParam(required = false) Category category,
                          @AuthenticationPrincipal LoginUser user) {
        return articleService.findMyArticlesRecentFirst(user.getId(), category).stream().map(ArticleDto::from).toList();
    }

    @GetMapping("/lookup")
    LookupDto lookup(@RequestParam String url, @AuthenticationPrincipal LoginUser user) {
        return articleService.findMyByUrl(user.getId(), url)
                .map(article -> new LookupDto(true, article.getId()))
                .orElseGet(() -> new LookupDto(false, null));
    }

    @GetMapping("/{id}")
    ArticleDto detail(@PathVariable Long id, @AuthenticationPrincipal LoginUser user) {
        return ArticleDto.from(articleService.viewArticle(id, user.getId()));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    ArticleDto create(@Valid @RequestBody ArticleRequest request, @AuthenticationPrincipal LoginUser user) {
        return ArticleDto.from(articleService.create(user.getId(), request.title(), request.url(),
                request.category(), Objects.requireNonNullElse(request.memo(), "")));
    }

    @PutMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void update(@PathVariable Long id, @Valid @RequestBody ArticleRequest request,
                @AuthenticationPrincipal LoginUser user) {
        articleService.updateArticle(id, user.getId(), request.title(), request.url(), request.category());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable Long id, @AuthenticationPrincipal LoginUser user) {
        articleService.deleteArticle(id, user.getId());
    }

    @PutMapping("/{id}/memo")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void updateMemo(@PathVariable Long id, @Valid @RequestBody MemoRequest request,
                    @AuthenticationPrincipal LoginUser user) {
        articleService.updateMemo(id, user.getId(), request.memo());
    }

    @PutMapping("/{id}/status")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void updateStatus(@PathVariable Long id, @Valid @RequestBody StatusRequest request,
                      @AuthenticationPrincipal LoginUser user) {
        articleService.changeStatus(id, user.getId(), request.status());
    }
}
