package com.areumz.devqueue.controller;

import com.areumz.devqueue.auth.LoginUser;
import com.areumz.devqueue.exception.DuplicateEmailException;
import com.areumz.devqueue.exception.InvalidTokenException;
import com.areumz.devqueue.service.EmailVerificationService;
import com.areumz.devqueue.service.EmailVerificationService.SendResult;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class EmailVerificationController {

    private final EmailVerificationService verificationService;

    public EmailVerificationController(EmailVerificationService verificationService) {
        this.verificationService = verificationService;
    }

    /** 로그인 없이 열린다. 상태를 바꾸지 않고 확인 화면만 보여준다(메일 도구가 링크를 미리 열어도 인증되지 않게). */
    @GetMapping("/verify-email")
    public String confirm(@RequestParam(defaultValue = "") String token, Model model) {
        try {
            model.addAttribute("account", verificationService.accountLabel(token));
        } catch (InvalidTokenException e) {
            return result(model, "링크를 확인해 주세요", e.getMessage());
        }
        model.addAttribute("token", token);
        return "verifyEmail";
    }

    @PostMapping("/verify-email")
    public String verify(@RequestParam(defaultValue = "") String token, Model model) {
        try {
            verificationService.verify(token);
        } catch (InvalidTokenException e) {
            return result(model, "링크를 확인해 주세요", e.getMessage());
        } catch (DuplicateEmailException e) {
            return result(model, "인증할 수 없어요", e.getMessage());
        }
        return result(model, "이메일 인증이 완료되었어요", "이제 이 이메일로 비밀번호를 되찾을 수 있어요.");
    }

    private String result(Model model, String title, String message) {
        model.addAttribute("title", title);
        model.addAttribute("message", message);
        return "tokenResult";
    }

    @PostMapping("/mypage/verify-email")
    public String resend(@AuthenticationPrincipal LoginUser loginUser, RedirectAttributes redirectAttributes) {
        SendResult result = verificationService.sendVerification(loginUser.getId());
        redirectAttributes.addFlashAttribute("message", VerificationMessages.of(result));
        return "redirect:/mypage";
    }
}
