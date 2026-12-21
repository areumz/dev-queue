package com.areumz.devqueue.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.areumz.devqueue.domain.Role;
import com.areumz.devqueue.domain.User;
import com.areumz.devqueue.exception.GoogleLinkNotAllowedException;
import com.areumz.devqueue.repository.UserRepository;
import com.areumz.devqueue.service.GoogleAccountService.Decision;
import com.areumz.devqueue.service.GoogleAccountService.Link;
import com.areumz.devqueue.service.GoogleAccountService.LinkResult;
import com.areumz.devqueue.service.GoogleAccountService.Linked;
import com.areumz.devqueue.service.GoogleAccountService.Login;
import com.areumz.devqueue.service.GoogleAccountService.Reject;
import com.areumz.devqueue.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

@IntegrationTest
@Transactional
class GoogleAccountServiceTest {

    @Autowired
    GoogleAccountService service;

    @Autowired
    UserRepository userRepository;

    private User save(String username, String password, String email, boolean verified) {
        User user = new User(username, password, username, Role.BACKEND, null, email);
        if (verified) {
            user.verifyEmail();
        }
        return userRepository.save(user);
    }

    private Decision decide(String sub, String email, boolean verified) {
        return service.decide(sub, email, verified, "구글 이름");
    }

    @Test
    void linkedSubLogsInEvenIfTheEmailChanged() {
        User user = save("alice", null, "a@x.com", true);
        user.linkGoogle("sub-1");

        Decision decision = decide("sub-1", "other@x.com", false);

        assertThat(decision).isEqualTo(new Login(user));
    }

    @Test
    void unverifiedGoogleEmailIsRejected() {
        assertThat(decide("sub-1", "a@x.com", false)).isEqualTo(new Reject(Reject.EMAIL_UNVERIFIED));
        assertThat(decide("sub-1", null, true)).isEqualTo(new Reject(Reject.EMAIL_UNVERIFIED));
        assertThat(userRepository.findAll()).isEmpty();
    }

    @Test
    void verifiedAccountWithPasswordNeedsLinking() {
        User alice = save("alice", "hashed", "a@x.com", true);

        Decision decision = decide("sub-1", " A@X.com ", true);

        assertThat(decision).isEqualTo(new Link(alice.getId(), "sub-1", "a@x.com"));
        assertThat(alice.getGoogleSub()).isNull();
    }

    @Test
    void verifiedAccountWithoutPasswordCannotBeLinked() {
        save("alice", null, "a@x.com", true);

        assertThat(decide("sub-1", "a@x.com", true)).isEqualTo(new Reject(Reject.CANNOT_LINK));
    }

    @Test
    void verifiedAccountLinkedToAnotherGoogleCannotBeLinked() {
        save("alice", "hashed", "a@x.com", true).linkGoogle("sub-other");

        assertThat(decide("sub-1", "a@x.com", true)).isEqualTo(new Reject(Reject.CANNOT_LINK));
    }

    @Test
    void onlyAnUnverifiedAccountMeansANewAccountAndTheOldOneIsUntouched() {
        User old = save("alice", "hashed", "a@x.com", false);

        Decision decision = decide("sub-1", "a@x.com", true);

        User created = ((Login) decision).user();
        assertThat(created.getId()).isNotEqualTo(old.getId());
        assertThat(old.getGoogleSub()).isNull();
        assertThat(old.isEmailVerified()).isFalse();
    }

    @Test
    void newAccountHasGeneratedUsernameNoPasswordAndVerifiedEmail() {
        User created = ((Login) decide("sub-1", "New@X.com", true)).user();

        assertThat(created.getUsername()).matches("google_[0-9a-f]{12}");
        assertThat(created.getNickname()).isEqualTo("구글 이름");
        assertThat(created.hasPassword()).isFalse();
        assertThat(created.getRole()).isNull();
        assertThat(created.getEmail()).isEqualTo("new@x.com");
        assertThat(created.getVerifiedEmail()).isEqualTo("new@x.com");
        assertThat(created.getGoogleSub()).isEqualTo("sub-1");
    }

    @Test
    void nicknameFallsBackAndIsCutAt255() {
        User noName = ((Login) service.decide("sub-1", "a@x.com", true, "  ")).user();
        User longName = ((Login) service.decide("sub-2", "b@x.com", true, "가".repeat(300))).user();

        assertThat(noName.getNickname()).isEqualTo("사용자");
        assertThat(longName.getNickname()).hasSize(255);
    }

    // ---- 로그인한 사용자가 마이페이지에서 연결(설계 a-2 5장) ----

    @Test
    void linkToExistingLinksWhenEmailMatchesVerifiedEmailIgnoringCase() {
        User alice = save("alice", "hashed", "a@x.com", true);

        LinkResult result = service.linkToExisting(alice.getId(), "sub-1", " A@X.com ", true);

        assertThat(result).isEqualTo(new Linked(alice));
        assertThat(userRepository.findById(alice.getId()).orElseThrow().getGoogleSub()).isEqualTo("sub-1");
    }

    @Test
    void linkToExistingRejections() {
        User alice = save("alice", "hashed", "a@x.com", true);
        User unverified = save("bob", "hashed", "b@x.com", false);
        save("carol", "hashed", "c@x.com", true).linkGoogle("sub-carol");

        assertThat(service.linkToExisting(alice.getId(), "sub-1", "a@x.com", false))
                .isEqualTo(new Reject(Reject.EMAIL_UNVERIFIED));
        assertThat(service.linkToExisting(alice.getId(), "sub-1", "other@x.com", true))
                .isEqualTo(new Reject(Reject.EMAIL_MISMATCH));
        assertThat(service.linkToExisting(unverified.getId(), "sub-1", "b@x.com", true))
                .isEqualTo(new Reject(Reject.EMAIL_MISMATCH));
        assertThat(service.linkToExisting(alice.getId(), "sub-carol", "a@x.com", true))
                .isEqualTo(new Reject(Reject.ALREADY_LINKED));
        assertThat(alice.getGoogleSub()).isNull();
        alice.linkGoogle("sub-old");
        assertThat(service.linkToExisting(alice.getId(), "sub-1", "a@x.com", true))
                .isEqualTo(new Reject(Reject.ALREADY_LINKED));
    }

    @Test
    void checkLinkable() {
        User unverified = save("bob", "hashed", "b@x.com", false);
        User linked = save("carol", "hashed", "c@x.com", true);
        linked.linkGoogle("sub-carol");

        service.checkLinkable(save("alice", "hashed", "a@x.com", true).getId());
        assertThatThrownBy(() -> service.checkLinkable(unverified.getId()))
                .isInstanceOfSatisfying(GoogleLinkNotAllowedException.class,
                        e -> assertThat(e.getCode()).isEqualTo("EMAIL_NOT_VERIFIED"));
        assertThatThrownBy(() -> service.checkLinkable(linked.getId()))
                .isInstanceOfSatisfying(GoogleLinkNotAllowedException.class,
                        e -> assertThat(e.getCode()).isEqualTo("ALREADY_LINKED"));
    }
}
