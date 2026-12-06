package com.areumz.devqueue.controller;

import com.areumz.devqueue.domain.Role;
import com.areumz.devqueue.domain.User;
import com.areumz.devqueue.exception.DuplicateUsernameException;
import com.areumz.devqueue.service.EmailVerificationService;
import com.areumz.devqueue.service.EmailVerificationService.SendResult;
import com.areumz.devqueue.service.UserService;
import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class UserController {
    /** /login?google=코드 를 사용자 문구로 바꾼다. 모르는 코드는 아무것도 보여주지 않는다. */
    private static final Map<String, String> GOOGLE_ERRORS = Map.of(
            "email-unverified", "Google에서 이메일이 확인되지 않은 계정은 사용할 수 없어요.",
            "cannot-link", "이 이메일의 계정에는 Google을 연결할 수 없어요. 아이디로 로그인해 주세요.",
            "retry", "다시 시도해 주세요.",
            "failed", "Google 로그인에 실패했어요. 다시 시도해 주세요.",
            "expired", "연결 시간이 지났어요. Google 로그인을 다시 해 주세요.",
            "too-many", "비밀번호를 여러 번 틀려 연결이 취소됐어요. Google 로그인을 다시 해 주세요.");

    private final UserService userService;
    private final EmailVerificationService emailVerificationService;

    public UserController(UserService userService, EmailVerificationService emailVerificationService) {
        this.userService = userService;
        this.emailVerificationService = emailVerificationService;
    }

    @ModelAttribute("roles")
    public Role[] roles() {
        return Role.values();
    }

    @GetMapping("/signup")
    public String signupForm(Model model) {
        model.addAttribute("signupForm", new SignupForm());
        return "signup";
    }

    @PostMapping("/signup")
    public String signup(@Valid @ModelAttribute("signupForm") SignupForm form,
                         BindingResult bindingResult, RedirectAttributes redirectAttributes) {
        if(bindingResult.hasErrors()) {
            return "signup";
        }

        User saved;
        try {
            saved = userService.signup(form.getUsername(), form.getPassword(), form.getNickname(),
                    form.getRole(), form.getRoleDetail(), form.getEmail());
        } catch (DuplicateUsernameException e) {
            bindingResult.rejectValue("username", "duplicate", e.getMessage());
            return "signup";
        }
        // 메일이 실패해도 가입은 이미 성공. 결과를 안내 문구에 덧붙인다.
        SendResult sent = emailVerificationService.sendVerification(saved.getId());
        String message = "회원가입이 완료되었습니다.";
        if (sent != SendResult.SKIPPED) {
            message += " " + VerificationMessages.of(sent);
        }
        redirectAttributes.addFlashAttribute("message", message + " 로그인해주세요!");
        return "redirect:/login";
    }

    @GetMapping("/login")
    public String loginForm(@RequestParam(required = false) String google, Model model) {
        if (google != null && GOOGLE_ERRORS.containsKey(google)) {
            model.addAttribute("googleError", GOOGLE_ERRORS.get(google));
        }
        return "login";
    }
}
