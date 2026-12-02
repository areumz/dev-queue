package com.areumz.devqueue.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.areumz.devqueue.auth.PendingGoogleLink;
import com.areumz.devqueue.service.GoogleAccountService.Link;
import com.areumz.devqueue.domain.Role;
import com.areumz.devqueue.domain.User;
import com.areumz.devqueue.repository.UserRepository;
import com.areumz.devqueue.service.AccountLinkService;
import com.areumz.devqueue.support.IntegrationTest;
import com.areumz.devqueue.support.TestAuth;
import jakarta.persistence.EntityManager;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

@IntegrationTest
@Transactional
class OAuthLinkTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    UserRepository userRepository;

    @Autowired
    AccountLinkService linkService;

    @Autowired
    PasswordEncoder passwordEncoder;

    @Autowired
    Clock clock;

    @Autowired
    EntityManager em;

    User alice;
    MockHttpSession session;

    @BeforeEach
    void setUp() {
        User user = new User("alice", passwordEncoder.encode("password123"), "앨리스", Role.BACKEND, null, "a@x.com");
        user.verifyEmail();
        alice = userRepository.save(user);
        session = sessionWith(clock.instant());
    }

    private MockHttpSession sessionWith(Instant createdAt) {
        MockHttpSession s = new MockHttpSession();
        s.setAttribute(PendingGoogleLink.SESSION_KEY,
                new PendingGoogleLink(new Link(alice.getId(), "sub-1", "a@x.com"), createdAt));
        return s;
    }

    private ResultActions link(String password) throws Exception {
        return mockMvc.perform(post("/oauth/link").session(session).with(csrf()).param("password", password));
    }

    private String linkedSub() {
        em.flush();
        em.clear();
        return userRepository.findById(alice.getId()).orElseThrow().getGoogleSub();
    }

    @Test
    void pageShowsTheAccountAndTheWaysOut() throws Exception {
        mockMvc.perform(get("/oauth/link").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("alice")))
                .andExpect(content().string(containsString("/forgot-password")))
                .andExpect(content().string(containsString("연결하지 않고 아이디로 로그인")));
    }

    @Test
    void openingThePageDoesNotLogIn() throws Exception {
        mockMvc.perform(get("/oauth/link").session(session)).andExpect(status().isOk());

        mockMvc.perform(get("/mypage").session(session)).andExpect(redirectedUrl("/login"));
    }

    @Test
    void correctPasswordLinksLogsInAndChangesTheSessionId() throws Exception {
        String before = session.getId();

        link("password123").andExpect(redirectedUrl("/articles"));

        assertThat(linkedSub()).isEqualTo("sub-1");
        assertThat(session.getId()).isNotEqualTo(before);
        assertThat(session.getAttribute(PendingGoogleLink.SESSION_KEY)).isNull();
        mockMvc.perform(get("/mypage").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Google 계정이 연결돼 있어요")));
    }

    @Test
    void linkingDropsTheCsrfTokenIssuedBeforeLogin() throws Exception {
        HttpSessionCsrfTokenRepository csrfTokens = new HttpSessionCsrfTokenRepository();
        MockHttpServletRequest holder = new MockHttpServletRequest();
        holder.setSession(session);
        csrfTokens.saveToken(csrfTokens.generateToken(holder), holder, new MockHttpServletResponse());

        link("password123").andExpect(redirectedUrl("/articles"));

        assertThat(csrfTokens.loadToken(holder)).isNull();
    }

    @Test
    void wrongPasswordDoesNotLink() throws Exception {
        link("wrong-password").andExpect(status().isOk())
                .andExpect(content().string(containsString("남은 횟수 4번")));

        assertThat(linkedSub()).isNull();
        mockMvc.perform(get("/mypage").session(session)).andExpect(redirectedUrl("/login"));
    }

    @Test
    void fifthWrongPasswordDropsThePendingLink() throws Exception {
        for (int i = 0; i < 4; i++) {
            link("wrong-password").andExpect(status().isOk());
        }

        link("wrong-password").andExpect(redirectedUrl("/login?google=too-many"));
        link("password123").andExpect(redirectedUrl("/login"));
        assertThat(linkedSub()).isNull();
    }

    /** 동시에 보낸 요청: 대기가 아직 세션에 있어도 6번째 시도는 맞는 비밀번호라도 거절한다. */
    @Test
    void attemptsBeyondTheLimitAreRejectedEvenWithTheCorrectPassword() throws Exception {
        PendingGoogleLink pending = (PendingGoogleLink) session.getAttribute(PendingGoogleLink.SESSION_KEY);
        for (int i = 0; i < PendingGoogleLink.MAX_ATTEMPTS; i++) {
            pending.nextAttempt();
        }

        link("password123").andExpect(redirectedUrl("/login?google=too-many"));

        assertThat(linkedSub()).isNull();
    }

    @Test
    void pendingLinkExpiresAfterTenMinutes() throws Exception {
        session = sessionWith(clock.instant().minus(Duration.ofMinutes(10)));

        link("password123").andExpect(redirectedUrl("/login?google=expired"));

        assertThat(linkedSub()).isNull();
    }

    @Test
    void openingThePageWithAnExpiredPendingLinkDropsIt() throws Exception {
        session = sessionWith(clock.instant().minus(Duration.ofMinutes(10)));

        mockMvc.perform(get("/oauth/link").session(session))
                .andExpect(redirectedUrl("/login?google=expired"));

        assertThat(session.getAttribute(PendingGoogleLink.SESSION_KEY)).isNull();
    }

    @Test
    void openingThePageForAnAccountThatCanNoLongerLinkDropsIt() throws Exception {
        alice.updateProfile("앨리스", Role.BACKEND, null, "new@x.com");

        mockMvc.perform(get("/oauth/link").session(session))
                .andExpect(redirectedUrl("/login?google=cannot-link"));

        assertThat(session.getAttribute(PendingGoogleLink.SESSION_KEY)).isNull();
    }

    @Test
    void withoutAPendingLinkGoesToLogin() throws Exception {
        mockMvc.perform(get("/oauth/link")).andExpect(redirectedUrl("/login"));
        mockMvc.perform(post("/oauth/link").with(csrf()).param("password", "password123"))
                .andExpect(redirectedUrl("/login"));
    }

    @Test
    void cancelDropsThePendingLinkAndLeavesTheAccount() throws Exception {
        mockMvc.perform(post("/oauth/link").session(session).with(csrf()).param("cancel", ""))
                .andExpect(redirectedUrl("/login"));

        assertThat(session.getAttribute(PendingGoogleLink.SESSION_KEY)).isNull();
        assertThat(linkedSub()).isNull();
    }

    @Test
    void conditionsAreCheckedAgainBeforeSaving() throws Exception {
        alice.updateProfile("앨리스", Role.BACKEND, null, "new@x.com");

        link("password123").andExpect(redirectedUrl("/login?google=cannot-link"));

        assertThat(linkedSub()).isNull();
    }

    @Test
    void aGoogleAlreadyUsedByAnotherAccountIsAConflict() {
        userRepository.saveAndFlush(User.fromGoogle("google_abc", "구글이", "g@x.com", "sub-1"));

        var outcome = linkService.link(
                new PendingGoogleLink(new Link(alice.getId(), "sub-1", "a@x.com"), clock.instant()), "password123");

        assertThat(outcome.result()).isEqualTo(AccountLinkService.Result.CONFLICT);
    }

    @Test
    void postWithoutCsrfIsForbidden() throws Exception {
        mockMvc.perform(post("/oauth/link").session(session).param("password", "password123"))
                .andExpect(status().isForbidden());
    }

    @Test
    void privacyPageIsPublicAndOtherPagesAreNot() throws Exception {
        mockMvc.perform(get("/privacy")).andExpect(status().isOk())
                .andExpect(content().string(containsString("ksah1016@gmail.com")));
        mockMvc.perform(get("/login")).andExpect(content().string(containsString("/privacy")));
        mockMvc.perform(get("/mypage")).andExpect(redirectedUrl("/login"));
    }

    @Test
    void mypageDoesNotClaimGoogleForAnUnlinkedAccount() throws Exception {
        mockMvc.perform(get("/mypage").with(TestAuth.loginAs(alice)))
                .andExpect(status().isOk())
                .andExpect(content().string(
                        org.hamcrest.Matchers.not(containsString("Google 계정이 연결돼 있어요"))));
    }
}
